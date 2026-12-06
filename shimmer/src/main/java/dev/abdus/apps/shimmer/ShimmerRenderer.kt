package dev.abdus.apps.shimmer

import android.graphics.Bitmap
import android.opengl.GLES30
import android.os.SystemClock
import android.util.Log
import dev.abdus.apps.shimmer.gl.GLBlur
import dev.abdus.apps.shimmer.gl.GLWallpaperService
import dev.abdus.apps.shimmer.gl.QuadMesh
import dev.abdus.apps.shimmer.gl.ShimmerProgram
import java.util.concurrent.atomic.AtomicReference

class ShimmerRenderer(private val callbacks: Callbacks) : GLWallpaperService.Renderer {

    interface Callbacks {
        fun requestRender()
        fun onRendererReady()
        fun onReadyForNextImage()
        fun onSurfaceDimensionsChanged(width: Int, height: Int)
    }

    companion object {
        private const val TAG = "ShimmerRenderer"

        // uTime is a float (~7 significant digits); wrap hourly so noise animation stays smooth.
        private const val TIME_WRAP_MILLIS = 3_600_000L
    }

    private var currentImage = ImageRenderer()
    private var previousImage = ImageRenderer()
    private var pendingBitmap: Bitmap? = null
    private var pendingBlurAmount = 0f
    private var imageGeneration = 0
    private val pendingParallaxOffset = AtomicReference<Float?>(null)
    private val touchLock = Any()
    private val pendingTouches = TouchBatch()
    private val activeTouches = TouchBatch()
    private var hasPendingTouches = false

    private val viewportManager = ViewportManager()

    private val animationController = AnimationController().apply {
        onImageAnimationComplete = {
            viewportManager.setImageTransitionState(null)
            callbacks.onReadyForNextImage()
        }
    }
    private val touchAnimator = TouchAnimationController()

    private var surfaceCreated = false
    private var surfaceDimensions = SurfaceDimensions(0, 0)

    private val quad = QuadMesh()
    private var program: ShimmerProgram? = null
    private var blur: GLBlur? = null

    override fun onSurfaceCreated() {
        surfaceCreated = true
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glClearColor(0f, 0f, 0f, 1f)

        try {
            program?.release()
            blur?.release()
            program = ShimmerProgram()
            blur = GLBlur()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize shaders", e)
            return
        }

        val activeProgram = program!!
        quad.init(activeProgram.attribPosition, activeProgram.attribTexCoords)

        pendingBitmap?.let { bmp ->
            pendingBitmap = null
            setImage(bmp, pendingBlurAmount)
        }
        callbacks.onRendererReady()
    }

    override fun onSurfaceChanged(width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        surfaceDimensions = SurfaceDimensions(width, height)
        viewportManager.setSurfaceDimensions(surfaceDimensions)
        callbacks.onSurfaceDimensionsChanged(width, height)
    }

    override fun onDrawFrame() {
        val activeProgram = program ?: return
        if (!surfaceCreated) return

        pendingParallaxOffset.getAndSet(null)?.let { viewportManager.setParallaxTarget(it) }
        val applyTouches = synchronized(touchLock) {
            if (hasPendingTouches) {
                activeTouches.copyFrom(pendingTouches)
                hasPendingTouches = false
                true
            } else {
                false
            }
        }
        if (applyTouches) {
            touchAnimator.setActiveTouches(activeTouches)
        }

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)

        val isAnimating = animationController.tick()
        val viewportAnimating = viewportManager.tick()
        val touchAnimating = touchAnimator.tick()
        val target = animationController.targetRenderState
        val imageAlpha = animationController.imageTransitionAnimator.currentValue

        val viewportTransform = viewportManager.currentTransform()

        val blurPercent = animationController.currentBlurPercent.coerceIn(0f, 1f)
        val duotoneOpacity = animationController.currentDuotoneOpacity.let {
            if (target.duotoneAlwaysOn) it else it * blurPercent
        }
        val dimAmount = animationController.currentDimAmount * blurPercent

        val grain = target.grain
        var grainCountX = 0f
        var grainCountY = 0f
        if (grain.enabled) {
            val grainSizePx = GrainSettings.GRAIN_SIZE_MIN_IMAGE_PX +
                (GrainSettings.GRAIN_SIZE_MAX_IMAGE_PX - GrainSettings.GRAIN_SIZE_MIN_IMAGE_PX) * grain.scale
            grainCountX = target.imageWidth.toFloat() / grainSizePx
            grainCountY = target.imageHeight.toFloat() / grainSizePx
        }
        val grainAmount = if (grain.enabled) grain.amount else 0f

        touchAnimator.updateTouchPointArrays()
        val uniforms = activeProgram.uniforms
        GLES30.glUseProgram(activeProgram.program)
        uniforms.setDuotoneColors(
            animationController.currentDuotoneLightColor,
            animationController.currentDuotoneDarkColor,
        )
        uniforms.setDuotoneOpacity(duotoneOpacity)
        uniforms.setDuotoneBlendMode(target.duotone.blendMode.value)
        uniforms.setDimAmount(dimAmount)
        uniforms.setGrain(grainAmount, grainCountX, grainCountY)
        uniforms.setTouchPoints(touchAnimator.touchPointsArray, touchAnimator.touchPointCount)
        if (touchAnimator.touchPointCount > 0) {
            val timeSeconds = (SystemClock.elapsedRealtime() % TIME_WRAP_MILLIS) / 1000f
            uniforms.setTime(timeSeconds)
        }

        if (imageAlpha < 1f) {
            viewportManager.previousTransform()?.let { prevTransform ->
                previousImage.draw(uniforms, quad, prevTransform, blurPercent, 1f)
            }
            GLES30.glEnable(GLES30.GL_BLEND)
            currentImage.draw(uniforms, quad, viewportTransform, blurPercent, imageAlpha)
            GLES30.glDisable(GLES30.GL_BLEND)
        } else {
            currentImage.draw(uniforms, quad, viewportTransform, blurPercent, 1f)
        }

        if (!animationController.imageTransitionAnimator.isRunning && imageAlpha >= 1f) {
            previousImage.release()
        }

        if (isAnimating || viewportAnimating || touchAnimating) {
            callbacks.requestRender()
        }
    }

    fun updateSettings(
        dimAmount: Float, duotone: DuotoneSettings, grain: GrainSettings,
        chromatic: ChromaticAberrationSettings, transitionDuration: Long,
    ) {
        setEffectTransitionDuration(transitionDuration.toInt())
        setUserDimAmount(dimAmount)
        setDuotoneSettings(
            alwaysOn = duotone.alwaysOn,
            duotone = Duotone(
                duotone.lightColor,
                duotone.darkColor,
                if (duotone.enabled) 1f else 0f,
                duotone.blendMode,
            ),
        )
        setGrainSettings(grain.enabled, grain.amount, grain.scale)
        setChromaticAberrationSettings(
            chromatic.enabled,
            chromatic.intensity,
            chromatic.fadeDurationMillis.toInt(),
        )
    }

    /**
     * Uploads [bitmap] and generates blur keyframes on the GPU, then recycles [bitmap]
     * so no full-resolution bitmap is retained in heap RAM.
     */
    fun setImage(bitmap: Bitmap, blurAmount: Float) {
        if (bitmap.isRecycled) return
        val glBlur = blur
        if (!surfaceCreated || glBlur == null) {
            pendingBitmap?.let { if (!it.isRecycled) it.recycle() }
            pendingBitmap = bitmap
            pendingBlurAmount = blurAmount
            return
        }

        val previousAspect = currentImage.aspectRatio

        if (animationController.imageTransitionAnimator.isRunning) {
            previousImage.release()
        }
        previousImage = currentImage
        currentImage = ImageRenderer().apply {
            load(
                bitmap = bitmap,
                blurAmount = blurAmount,
                blur = glBlur,
                quad = quad,
                surfaceWidth = surfaceDimensions.width,
                surfaceHeight = surfaceDimensions.height,
            )
        }
        val imageWidth = bitmap.width
        val imageHeight = bitmap.height
        val aspectRatio = if (imageHeight == 0) 1f else imageWidth.toFloat() / imageHeight
        bitmap.recycle()

        viewportManager.setCurrentImageAspectRatio(aspectRatio)
        viewportManager.setImageTransitionState(previousAspect)

        imageGeneration++
        animationController.updateTargetState(
            animationController.targetRenderState.copy(
                imageWidth = imageWidth,
                imageHeight = imageHeight,
                imageGeneration = imageGeneration,
            ),
        )
        callbacks.requestRender()
    }

    /**
     * Regenerates blur keyframes directly on the GPU from the currently uploaded sharp texture.
     */
    fun updateBlurAmount(blurAmount: Float) {
        val glBlur = blur ?: return
        if (!surfaceCreated || currentImage.isEmpty) return

        currentImage.reBlur(
            blurAmount = blurAmount,
            blur = glBlur,
            quad = quad,
            surfaceWidth = surfaceDimensions.width,
            surfaceHeight = surfaceDimensions.height,
        )
        callbacks.requestRender()
    }

    fun setEffectTransitionDuration(ms: Int) = animationController.setDuration(ms)

    fun setUserDimAmount(amount: Float) {
        animationController.updateTargetState(
            animationController.targetRenderState.copy(dimAmount = amount),
        )
    }

    fun setDuotoneSettings(alwaysOn: Boolean, duotone: Duotone) {
        animationController.updateTargetState(
            animationController.targetRenderState.copy(duotone = duotone, duotoneAlwaysOn = alwaysOn),
        )
    }

    fun setGrainSettings(enabled: Boolean, amount: Float, scale: Float) {
        animationController.updateTargetState(
            animationController.targetRenderState.copy(grain = GrainSettings(enabled, amount, scale)),
        )
    }

    fun setChromaticAberrationSettings(enabled: Boolean, intensity: Float, fadeMs: Int) {
        val newSettings = ChromaticAberrationSettings(
            enabled = enabled,
            intensity = intensity.coerceIn(0f, 1f),
            fadeDurationMillis = fadeMs.toLong(),
        )
        animationController.updateTargetState(
            animationController.targetRenderState.copy(chromaticAberration = newSettings),
        )
        touchAnimator.setSettings(newSettings)
        callbacks.requestRender()
    }

    fun setTouchPoints(batch: TouchBatch) {
        synchronized(touchLock) {
            pendingTouches.copyFrom(batch)
            hasPendingTouches = true
        }
        callbacks.requestRender()
    }

    fun enableBlur(enabled: Boolean, immediate: Boolean) {
        val target = if (enabled) 1f else 0f
        val newState = animationController.targetRenderState.copy(blurPercent = target)
        if (immediate) {
            animationController.setRenderStateImmediately(newState)
            animationController.blurAmountAnimator.reset()
        } else {
            animationController.updateTargetState(newState)
        }
        callbacks.requestRender()
    }

    fun setParallaxOffset(offset: Float) {
        pendingParallaxOffset.set(offset)
        callbacks.requestRender()
    }

    override fun onSurfaceDestroyed() {
        quad.release()
        program?.release()
        program = null
        blur?.release()
        blur = null
        previousImage.release()
        currentImage.release()
        pendingBitmap?.let { if (!it.isRecycled) it.recycle() }
        pendingBitmap = null
        surfaceCreated = false
    }

    fun isAnimating() = animationController.blurAmountAnimator.isRunning ||
        animationController.imageTransitionAnimator.isRunning
}
