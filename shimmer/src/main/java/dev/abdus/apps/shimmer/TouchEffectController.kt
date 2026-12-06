package dev.abdus.apps.shimmer

import android.os.Handler
import android.os.Looper
import android.view.MotionEvent

/**
 * Manages touch effect activation with delay and coordinates with the renderer
 * without allocating per touch event.
 */
class TouchEffectController(
    private val onTouchPointsChanged: (TouchBatch) -> Unit,
    private val activationDelayMs: Long = 100L,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val batch = TouchBatch()
    private val emptyBatch = TouchBatch()
    private var isActive = false

    private val activationRunnable = Runnable {
        isActive = true
        if (batch.count > 0) {
            onTouchPointsChanged(batch)
        }
    }

    fun onTouchEvent(event: MotionEvent, surfaceWidth: Int, surfaceHeight: Int) {
        extractTouchPoints(event, surfaceWidth, surfaceHeight)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isActive = false
                handler.removeCallbacks(activationRunnable)
                handler.postDelayed(activationRunnable, activationDelayMs)
                onTouchPointsChanged(emptyBatch)
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(activationRunnable)
                onTouchPointsChanged(if (batch.count > 0) batch else emptyBatch)
                isActive = false
            }

            else -> {
                if (isActive && batch.count > 0) {
                    onTouchPointsChanged(batch)
                }
            }
        }
    }

    private fun extractTouchPoints(event: MotionEvent, surfaceWidth: Int, surfaceHeight: Int) {
        if (surfaceWidth <= 0 || surfaceHeight <= 0) {
            batch.clear()
            return
        }

        val action = event.actionMasked
        val count = event.pointerCount.coerceAtMost(TouchBatch.MAX_TOUCH_POINTS)
        val invW = 1f / surfaceWidth
        val invH = 1f / surfaceHeight

        batch.count = count
        for (i in 0 until count) {
            batch.ids[i] = event.getPointerId(i)
            batch.xs[i] = event.getX(i) * invW
            batch.ys[i] = 1f - (event.getY(i) * invH)
            batch.isUp[i] = action == MotionEvent.ACTION_UP ||
                action == MotionEvent.ACTION_CANCEL ||
                (action == MotionEvent.ACTION_POINTER_UP && i == event.actionIndex)
        }
    }

    fun cleanup() {
        handler.removeCallbacks(activationRunnable)
        batch.clear()
        isActive = false
    }
}
