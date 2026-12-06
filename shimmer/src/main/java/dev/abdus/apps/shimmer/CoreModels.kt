package dev.abdus.apps.shimmer

import android.graphics.Color
import android.view.animation.DecelerateInterpolator
import kotlinx.serialization.Serializable

/**
 * Represents the target state of the wallpaper.
 * All user-configurable properties should be here.
 */
data class RenderState(
    val imageWidth: Int,
    val imageHeight: Int,
    val imageGeneration: Int,
    val blurPercent: Float,
    val dimAmount: Float,
    val duotone: Duotone,
    val duotoneAlwaysOn: Boolean,
    val grain: GrainSettings,
    val chromaticAberration: ChromaticAberrationSettings,
)

/**
 * Film grain overlay settings.
 * @property enabled Whether grain is applied
 * @property amount Strength of the grain (0.0 = off, 1.0 = strong)
 * @property scale Normalized grain size slider (0.0 = fine, 1.0 = coarse)
 */
@Serializable
data class GrainSettings(
    val enabled: Boolean = false,
    val amount: Float = 0.18f,
    val scale: Float = 0.5f,
) {
    companion object {
        /** Minimum grain size in image pixels (fine grain) */
        const val GRAIN_SIZE_MIN_IMAGE_PX = 0.1f

        /** Maximum grain size in image pixels (coarse grain) */
        const val GRAIN_SIZE_MAX_IMAGE_PX = 1.5f
    }
}


data class TouchPoint(
    val id: Int,
    var x: Float,
    var y: Float,
    var radius: Float = 0f,
    var intensity: Float = 1f,
    var isReleased: Boolean = false,
    val radiusAnimator: TickingFloatAnimator = TickingFloatAnimator(4000, DecelerateInterpolator()),
    val fadeAnimator: TickingFloatAnimator = TickingFloatAnimator(500, DecelerateInterpolator())
)


/**
 * Represents surface dimensions with width, height, and computed aspect ratio.
 */
data class SurfaceDimensions(
    val width: Int,
    val height: Int
) {
    val aspectRatio: Float
        get() = if (height == 0) 1f else width.toFloat() / height
}

enum class DuotoneBlendMode(val value: Int) {
    NORMAL(0),
    SCREEN(1),
}

data class Duotone(
    val lightColor: Int = Color.WHITE,
    val darkColor: Int = Color.BLACK,
    val opacity: Float = 0f,
    val blendMode: DuotoneBlendMode = DuotoneBlendMode.NORMAL,
)

class TouchBatch(capacity: Int = MAX_TOUCH_POINTS) {
    val ids = IntArray(capacity)
    val xs = FloatArray(capacity)
    val ys = FloatArray(capacity)
    val isUp = BooleanArray(capacity)
    var count = 0

    fun clear() {
        count = 0
    }

    fun copyFrom(other: TouchBatch) {
        val n = other.count.coerceAtMost(ids.size)
        count = n
        if (n > 0) {
            other.ids.copyInto(ids, 0, 0, n)
            other.xs.copyInto(xs, 0, 0, n)
            other.ys.copyInto(ys, 0, 0, n)
            other.isUp.copyInto(isUp, 0, 0, n)
        }
    }

    companion object {
        const val MAX_TOUCH_POINTS = 5
    }
}

@Serializable
enum class GestureAction {
    TOGGLE_BLUR,
    ADD_TO_FAVORITES,
    RANDOM_DUOTONE,
    NEXT_IMAGE,
    NONE,
}

@Serializable
data class GestureSettings(
    val tripleTapAction: GestureAction = GestureAction.TOGGLE_BLUR,
    val twoFingerDoubleTapAction: GestureAction = GestureAction.NEXT_IMAGE,
    val threeFingerDoubleTapAction: GestureAction = GestureAction.NONE,
) {
    fun toMap(): Map<TapGesture, GestureAction> = mapOf(
        TapGesture.TRIPLE_TAP to tripleTapAction,
        TapGesture.TWO_FINGER_DOUBLE_TAP to twoFingerDoubleTapAction,
        TapGesture.THREE_FINGER_DOUBLE_TAP to threeFingerDoubleTapAction,
    )
}
