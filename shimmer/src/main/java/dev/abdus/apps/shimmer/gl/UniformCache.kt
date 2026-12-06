package dev.abdus.apps.shimmer.gl

import android.opengl.GLES30

/**
 * Skips glUniform* calls whose value hasn't changed since the last draw.
 * Uniform state belongs to the program, so one cache is shared by every renderer drawing with it.
 */
class UniformCache(val program: Int) {
    private val uMvpMatrix = GLES30.glGetUniformLocation(program, "uMVPMatrix")
    private val uDuotoneLight = GLES30.glGetUniformLocation(program, "uDuotoneLightColor")
    private val uDuotoneDark = GLES30.glGetUniformLocation(program, "uDuotoneDarkColor")
    private val uDuotoneOpacity = GLES30.glGetUniformLocation(program, "uDuotoneOpacity")
    private val uDuotoneBlendMode = GLES30.glGetUniformLocation(program, "uDuotoneBlendMode")
    private val uDimAmount = GLES30.glGetUniformLocation(program, "uDimAmount")
    private val uGrainAmount = GLES30.glGetUniformLocation(program, "uGrainAmount")
    private val uGrainCount = GLES30.glGetUniformLocation(program, "uGrainCount")
    private val uTouchPointCount = GLES30.glGetUniformLocation(program, "uTouchPointCount")
    private val uTouchPoints = GLES30.glGetUniformLocation(program, "uTouchPoints")
    private val uTouchIntensities = GLES30.glGetUniformLocation(program, "uTouchIntensities")
    private val uTime = GLES30.glGetUniformLocation(program, "uTime")
    private val uBlurMix = GLES30.glGetUniformLocation(program, "uBlurMix")
    private val uAlpha = GLES30.glGetUniformLocation(program, "uAlpha")

    private val mvp = FloatArray(16)
    private var mvpValid = false
    private var duotoneLightColor = 0
    private var duotoneDarkColor = 0
    private var duotoneColorsValid = false
    private var duotoneOpacity = Float.NaN
    private var duotoneBlendMode = -1
    private var dimAmount = Float.NaN
    private var grainAmount = Float.NaN
    private var grainCountX = Float.NaN
    private var grainCountY = Float.NaN
    private var time = Float.NaN
    private var blurMix = Float.NaN
    private var alpha = Float.NaN
    private var touchPointCount = 0

    fun setMvpMatrix(value: FloatArray) {
        if (mvpValid && value.contentEquals(mvp)) return
        GLES30.glUniformMatrix4fv(uMvpMatrix, 1, false, value, 0)
        value.copyInto(mvp)
        mvpValid = true
    }

    fun setDuotoneColors(lightColor: Int, darkColor: Int) {
        if (duotoneColorsValid && lightColor == duotoneLightColor && darkColor == duotoneDarkColor) return
        GLES30.glUniform3f(
            uDuotoneLight,
            ((lightColor shr 16) and 0xFF) / 255f,
            ((lightColor shr 8) and 0xFF) / 255f,
            (lightColor and 0xFF) / 255f,
        )
        GLES30.glUniform3f(
            uDuotoneDark,
            ((darkColor shr 16) and 0xFF) / 255f,
            ((darkColor shr 8) and 0xFF) / 255f,
            (darkColor and 0xFF) / 255f,
        )
        duotoneLightColor = lightColor
        duotoneDarkColor = darkColor
        duotoneColorsValid = true
    }

    fun setDuotoneOpacity(value: Float) {
        if (value == duotoneOpacity) return
        GLES30.glUniform1f(uDuotoneOpacity, value)
        duotoneOpacity = value
    }

    fun setDuotoneBlendMode(value: Int) {
        if (value == duotoneBlendMode) return
        GLES30.glUniform1i(uDuotoneBlendMode, value)
        duotoneBlendMode = value
    }

    fun setDimAmount(value: Float) {
        if (value == dimAmount) return
        GLES30.glUniform1f(uDimAmount, value)
        dimAmount = value
    }

    fun setGrain(amount: Float, countX: Float, countY: Float) {
        if (amount != grainAmount) {
            GLES30.glUniform1f(uGrainAmount, amount)
            grainAmount = amount
        }
        if (countX != grainCountX || countY != grainCountY) {
            GLES30.glUniform2f(uGrainCount, countX, countY)
            grainCountX = countX
            grainCountY = countY
        }
    }

    fun setTime(value: Float) {
        if (value == time) return
        GLES30.glUniform1f(uTime, value)
        time = value
    }

    fun setBlurMix(value: Float) {
        if (value == blurMix) return
        GLES30.glUniform1f(uBlurMix, value)
        blurMix = value
    }

    fun setAlpha(value: Float) {
        if (value == alpha) return
        GLES30.glUniform1f(uAlpha, value)
        alpha = value
    }

    fun setTouchPoints(points: FloatArray, intensities: FloatArray, count: Int) {
        if (count == 0 && touchPointCount == 0) return

        GLES30.glUniform1i(uTouchPointCount, count)
        if (count > 0) {
            GLES30.glUniform3fv(uTouchPoints, count, points, 0)
            GLES30.glUniform1fv(uTouchIntensities, count, intensities, 0)
        }
        touchPointCount = count
    }
}
