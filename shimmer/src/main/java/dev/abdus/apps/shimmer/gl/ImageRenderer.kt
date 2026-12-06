package dev.abdus.apps.shimmer

import android.graphics.Bitmap
import android.opengl.GLES30
import dev.abdus.apps.shimmer.gl.GLBlur
import dev.abdus.apps.shimmer.gl.QuadMesh
import dev.abdus.apps.shimmer.gl.TextureArray
import dev.abdus.apps.shimmer.gl.TextureLoader
import dev.abdus.apps.shimmer.gl.UniformCache
import kotlin.math.ceil
import kotlin.math.floor

class ImageRenderer {
    private val textures = TextureArray()
    var width = 0
        private set
    var height = 0
        private set

    val aspectRatio: Float get() = textures.aspectRatio
    val isEmpty: Boolean get() = textures.isEmpty

    fun load(
        bitmap: Bitmap,
        blurAmount: Float,
        blur: GLBlur,
        quad: QuadMesh,
        surfaceWidth: Int,
        surfaceHeight: Int,
    ) {
        if (bitmap.isRecycled) return

        val origTex = TextureLoader.load(bitmap)
        val blurred = blur.generateLevels(
            sourceTex = origTex,
            srcWidth = bitmap.width,
            srcHeight = bitmap.height,
            blurAmount = blurAmount,
            quad = quad,
            restoreWidth = surfaceWidth,
            restoreHeight = surfaceHeight,
        )

        val allHandles = IntArray(1 + blurred.size)
        allHandles[0] = origTex
        blurred.copyInto(allHandles, destinationOffset = 1)

        width = bitmap.width
        height = bitmap.height
        val aspect = if (height == 0) 1f else width.toFloat() / height
        textures.set(allHandles, aspect)
    }

    fun reBlur(
        blurAmount: Float,
        blur: GLBlur,
        quad: QuadMesh,
        surfaceWidth: Int,
        surfaceHeight: Int,
    ) {
        val sourceTex = textures.sourceHandle
        if (sourceTex == 0 || width <= 0 || height <= 0) return

        val blurred = blur.generateLevels(
            sourceTex = sourceTex,
            srcWidth = width,
            srcHeight = height,
            blurAmount = blurAmount,
            quad = quad,
            restoreWidth = surfaceWidth,
            restoreHeight = surfaceHeight,
        )
        textures.replaceBlurred(blurred)
    }

    fun draw(
        uniforms: UniformCache,
        quad: QuadMesh,
        mvpMatrix: FloatArray,
        blurPercent: Float,
        alpha: Float,
        duotoneLightColor: Int,
        duotoneDarkColor: Int,
        duotoneOpacity: Float,
        duotoneBlendMode: Int,
        dimAmount: Float,
        grainAmount: Float,
        grainCountX: Float,
        grainCountY: Float,
        touchPoints: FloatArray,
        touchIntensities: FloatArray,
        touchPointCount: Int,
        aspectRatio: Float,
        timeSeconds: Float,
    ) {
        if (textures.isEmpty || alpha <= 0f) return

        val keyframes = (textures.size - 1).coerceAtLeast(0)
        val progress = blurPercent * keyframes
        val lo = floor(progress).toInt().coerceIn(0, keyframes)
        val hi = ceil(progress).toInt().coerceIn(0, keyframes)
        val mix = progress - lo

        GLES30.glUseProgram(uniforms.handles.program)
        uniforms.setMvpMatrix(mvpMatrix)
        uniforms.setDuotoneColors(duotoneLightColor, duotoneDarkColor)
        uniforms.setDuotoneOpacity(duotoneOpacity)
        uniforms.setDuotoneBlendMode(duotoneBlendMode)
        uniforms.setDimAmount(dimAmount)
        uniforms.setGrain(grainAmount, grainCountX, grainCountY)
        uniforms.setTouchPoints(touchPoints, touchIntensities, touchPointCount)
        uniforms.setAspectRatio(aspectRatio)
        uniforms.setTime(timeSeconds)
        uniforms.setBlurMix(mix)
        uniforms.setAlpha(alpha)

        textures.bind(lo, 0)
        textures.bind(hi, 1)

        quad.draw()
    }

    fun release() {
        textures.release()
        width = 0
        height = 0
    }
}
