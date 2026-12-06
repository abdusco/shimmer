package dev.abdus.apps.shimmer

import kotlin.math.max

/**
 * Computes the 2D crop-and-parallax transform `(scaleX, scaleY, offsetX)` that maps
 * fullscreen quad coordinates `[-1, 1]` to NDC without a 4x4 matrix multiply.
 */
class ViewportManager {
    private var surfaceAspectRatio = 1f
    private var currentImageAspectRatio = 1f
    private var previousImageAspectRatio: Float? = null

    private val currentTransform = floatArrayOf(1f, 1f, 0f)
    private val previousTransform = floatArrayOf(1f, 1f, 0f)
    private var currentDirty = true
    private var previousDirty = true

    val parallaxAnimator = SmoothingFloatAnimator().apply { reset(0.5f) }

    fun setSurfaceDimensions(dimensions: SurfaceDimensions) {
        surfaceAspectRatio = dimensions.aspectRatio.coerceAtLeast(0.01f)
        currentDirty = true
        previousDirty = true
    }

    fun setCurrentImageAspectRatio(aspectRatio: Float) {
        currentImageAspectRatio = aspectRatio
        currentDirty = true
    }

    fun setImageTransitionState(previousAspectRatio: Float?) {
        previousImageAspectRatio = previousAspectRatio
        previousDirty = true
    }

    fun setParallaxTarget(offset: Float) {
        parallaxAnimator.setTarget(offset)
    }

    fun tick(): Boolean {
        val changed = parallaxAnimator.tick()
        if (changed) {
            currentDirty = true
            previousDirty = true
        }
        return changed
    }

    fun currentTransform(): FloatArray {
        if (currentDirty && currentImageAspectRatio > 0f) {
            computeTransform(currentTransform, currentImageAspectRatio)
            currentDirty = false
        }
        return currentTransform
    }

    /** Null unless an image transition is in progress. */
    fun previousTransform(): FloatArray? {
        val prevAspect = previousImageAspectRatio ?: return null
        if (prevAspect <= 0f) return null
        if (previousDirty) {
            computeTransform(previousTransform, prevAspect)
            previousDirty = false
        }
        return previousTransform
    }

    private fun computeTransform(target: FloatArray, imageAspectRatio: Float) {
        if (surfaceAspectRatio <= 0f || imageAspectRatio <= 0f) return

        val ratio = surfaceAspectRatio / imageAspectRatio
        if (!ratio.isFinite()) return

        val zoom = max(1f, ratio)
        val scaledAspect = zoom / ratio
        if (!scaledAspect.isFinite()) return

        val offsetX = (1f - 2f * parallaxAnimator.currentValue) * (scaledAspect - 1f)
        if (!offsetX.isFinite()) return

        target[0] = scaledAspect
        target[1] = zoom
        target[2] = offsetX
    }
}
