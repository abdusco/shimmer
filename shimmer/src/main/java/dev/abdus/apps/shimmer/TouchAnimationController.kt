package dev.abdus.apps.shimmer

import android.view.animation.AccelerateDecelerateInterpolator

class TouchAnimationController {
    private val activeTouches = mutableListOf<TouchPoint>()
    private var chromaticSettings = ChromaticAberrationSettings(
        enabled = false,
        intensity = 0f,
        fadeDurationMillis = 0L,
    )

    companion object {
        private const val MAX_DISTORTION_OFFSET = 0.02f
    }

    /** Packed (x, y, radius, strength) vec4s; only the first [touchPointCount] entries are valid. */
    val touchPointsArray = FloatArray(TouchBatch.MAX_TOUCH_POINTS * 4)
    var touchPointCount = 0
        private set

    fun setSettings(settings: ChromaticAberrationSettings) {
        chromaticSettings = settings
        if (!settings.enabled || settings.intensity <= 0f) {
            activeTouches.clear()
            return
        }
        val fadeMs = settings.fadeDurationMillis.toInt()
        for (touch in activeTouches) {
            touch.fadeAnimator.durationMillis = fadeMs
        }
    }

    fun setActiveTouches(batch: TouchBatch) {
        if (!chromaticSettings.enabled || chromaticSettings.intensity <= 0f) return
        val n = batch.count
        if (n == 0) {
            releaseAllActiveTouches()
            return
        }

        var hasActivePointers = false
        for (i in 0 until n) {
            if (!batch.isUp[i]) {
                hasActivePointers = true
                break
            }
        }
        if (!hasActivePointers) {
            releaseAllActiveTouches()
            return
        }

        // Release any touch that no longer appears in the batch.
        for (touchPoint in activeTouches) {
            if (!touchPoint.isReleased && !containsId(batch.ids, n, touchPoint.id)) {
                releaseTouch(touchPoint)
            }
        }

        for (i in 0 until n) {
            val id = batch.ids[i]
            if (batch.isUp[i]) {
                findActiveTouch(id)?.let { releaseTouch(it) }
            } else {
                val existing = findActiveTouch(id)
                if (existing != null) {
                    existing.x = batch.xs[i]
                    existing.y = batch.ys[i]
                } else if (activeTouches.size < TouchBatch.MAX_TOUCH_POINTS) {
                    activeTouches.add(createTouchPoint(id, batch.xs[i], batch.ys[i]))
                }
            }
        }
    }

    fun tick(): Boolean {
        var i = activeTouches.size - 1
        while (i >= 0) {
            val touchPoint = activeTouches[i]
            touchPoint.radiusAnimator.tick()
            touchPoint.radius = touchPoint.radiusAnimator.currentValue

            touchPoint.fadeAnimator.tick()
            touchPoint.intensity = touchPoint.fadeAnimator.currentValue

            if (!touchPoint.radiusAnimator.isRunning && !touchPoint.fadeAnimator.isRunning &&
                touchPoint.radius <= 0.01f && touchPoint.intensity <= 0.01f
            ) {
                activeTouches.removeAt(i)
            }
            i--
        }
        return activeTouches.isNotEmpty()
    }

    fun updateTouchPointArrays() {
        val touchCount = activeTouches.size.coerceAtMost(TouchBatch.MAX_TOUCH_POINTS)
        val scale = if (chromaticSettings.enabled) chromaticSettings.intensity * MAX_DISTORTION_OFFSET else 0f

        for (i in 0 until touchCount) {
            val touch = activeTouches[i]
            val base = i * 4
            touchPointsArray[base] = touch.x
            touchPointsArray[base + 1] = touch.y
            touchPointsArray[base + 2] = touch.radius
            touchPointsArray[base + 3] = touch.intensity * scale
        }
        touchPointCount = touchCount
    }

    private fun createTouchPoint(id: Int, x: Float, y: Float): TouchPoint {
        val fadeMs = chromaticSettings.fadeDurationMillis.toInt()
        val newTouch = TouchPoint(
            id = id,
            x = x,
            y = y,
            radius = 0f,
            intensity = 1f,
            radiusAnimator = TickingFloatAnimator((fadeMs * 1.5f).toInt(), AccelerateDecelerateInterpolator()),
            fadeAnimator = TickingFloatAnimator(fadeMs, AccelerateDecelerateInterpolator()),
        )
        newTouch.radiusAnimator.start(startValue = 0f, endValue = 1f)
        newTouch.fadeAnimator.reset()
        newTouch.fadeAnimator.currentValue = 1f
        return newTouch
    }

    private fun releaseTouch(touchPoint: TouchPoint) {
        touchPoint.radiusAnimator.start(startValue = touchPoint.radius, endValue = 0f)
        touchPoint.fadeAnimator.start(startValue = touchPoint.intensity, endValue = 0f)
        touchPoint.isReleased = true
    }

    private fun releaseAllActiveTouches() {
        for (touchPoint in activeTouches) {
            if (!touchPoint.isReleased) releaseTouch(touchPoint)
        }
    }

    private fun findActiveTouch(id: Int): TouchPoint? {
        for (touchPoint in activeTouches) {
            if (touchPoint.id == id && !touchPoint.isReleased) return touchPoint
        }
        return null
    }

    private fun containsId(ids: IntArray, count: Int, id: Int): Boolean {
        for (i in 0 until count) {
            if (ids[i] == id) return true
        }
        return false
    }
}
