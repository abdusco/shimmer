package dev.abdus.apps.shimmer.gl

import android.opengl.GLES30
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

const val MAX_SUPPORTED_BLUR_RADIUS_PIXELS = 400

/**
 * Generates separable Gaussian blur keyframe textures directly on the active GL context
 * using FBOs, avoiding offscreen EGL setup and GPU->CPU->GPU readbacks.
 */
class GLBlur {
    companion object {
        // Max downscaled radius is 400 / 8 = 50px -> at most 26 linear-interpolated taps.
        private const val MAX_SAMPLES = 32
        private val COLOR_ATTACHMENT = intArrayOf(GLES30.GL_COLOR_ATTACHMENT0)

        // language=glsl
        private const val VERTEX_SHADER = """#version 300 es
            layout(location = 0) in vec2 aPosition;
            layout(location = 1) in vec2 aTexCoords;
            out vec2 vTexCoord;
            void main() {
                vTexCoord = aTexCoords;
                // Flip Y when rendering into FBOs so top-down GLUtils.texImage2D UVs stay top-down.
                gl_Position = vec4(aPosition.x, -aPosition.y, 0.0, 1.0);
            }
        """

        // language=glsl
        private const val FRAGMENT_SHADER_COPY = """#version 300 es
            precision mediump float;
            uniform sampler2D uTexture;
            in highp vec2 vTexCoord;
            out vec4 fragColor;
            void main() {
                fragColor = texture(uTexture, vTexCoord);
            }
        """

        // language=glsl
        private val FRAGMENT_SHADER_BLUR = """#version 300 es
            precision mediump float;
            uniform sampler2D uTexture;
            uniform highp vec2 uStep;
            uniform int uSampleCount;
            uniform highp float uOffsets[$MAX_SAMPLES];
            uniform float uWeights[$MAX_SAMPLES];
            in highp vec2 vTexCoord;
            out vec4 fragColor;

            void main() {
                vec4 color = texture(uTexture, vTexCoord) * uWeights[0];
                for (int i = 1; i < $MAX_SAMPLES; i++) {
                    if (i >= uSampleCount) break;
                    highp vec2 offset = uStep * uOffsets[i];
                    color += (texture(uTexture, vTexCoord + offset) + texture(uTexture, vTexCoord - offset)) * uWeights[i];
                }
                fragColor = color;
            }
        """
    }

    private var programCopy = 0
    private var programBlur = 0
    private val framebuffers = IntArray(2)

    private var uStep = -1
    private var uSampleCount = -1
    private var uOffsets = -1
    private var uWeights = -1

    private val weightsCache = HashMap<Int, Pair<FloatArray, FloatArray>>()

    init {
        programCopy = ShaderCompiler.buildProgram(VERTEX_SHADER, FRAGMENT_SHADER_COPY)
        programBlur = ShaderCompiler.buildProgram(VERTEX_SHADER, FRAGMENT_SHADER_BLUR)

        GLES30.glUseProgram(programCopy)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(programCopy, "uTexture"), 0)

        GLES30.glUseProgram(programBlur)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(programBlur, "uTexture"), 0)
        uStep = GLES30.glGetUniformLocation(programBlur, "uStep")
        uSampleCount = GLES30.glGetUniformLocation(programBlur, "uSampleCount")
        uOffsets = GLES30.glGetUniformLocation(programBlur, "uOffsets")
        uWeights = GLES30.glGetUniformLocation(programBlur, "uWeights")

        GLES30.glGenFramebuffers(2, framebuffers, 0)
    }

    /**
     * Generates blur keyframe textures from [sourceTex] and returns their GL texture handles.
     * Restores the default framebuffer and viewport on exit.
     */
    fun generateLevels(
        sourceTex: Int,
        srcWidth: Int,
        srcHeight: Int,
        blurAmount: Float,
        quad: QuadMesh,
        restoreWidth: Int,
        restoreHeight: Int,
    ): IntArray {
        val requestedRadius = ceil(blurAmount * MAX_SUPPORTED_BLUR_RADIUS_PIXELS)
            .coerceAtMost(MAX_SUPPORTED_BLUR_RADIUS_PIXELS.toFloat())
        if (requestedRadius < 1f || srcWidth <= 0 || srcHeight <= 0) return IntArray(0)

        val numKeyframes = when {
            requestedRadius < 10f -> 1
            requestedRadius < 40f -> 2
            else -> ceil(requestedRadius / 40f).toInt().coerceIn(1, 4)
        }

        val result = IntArray(numKeyframes)
        var scratchTex = 0
        var scratchW = 0
        var scratchH = 0
        val scratchBuf = IntArray(1)

        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)

        try {
            for (i in 1..numKeyframes) {
                val progress = (i.toFloat() / numKeyframes).pow(2f)
                val currentRadius = requestedRadius * progress
                val divisor = (currentRadius / 40f).coerceIn(2f, 8f)
                val targetW = max(1, (srcWidth / divisor).toInt())
                val targetH = max(1, (srcHeight / divisor).toInt())

                val outTex = TextureLoader.allocate(targetW, targetH)
                result[i - 1] = outTex

                // Pass 0: downscale sourceTex -> outTex
                GLES30.glViewport(0, 0, targetW, targetH)
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, framebuffers[0])
                GLES30.glFramebufferTexture2D(
                    GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                    GLES30.GL_TEXTURE_2D, outTex, 0,
                )
                GLES30.glInvalidateFramebuffer(GLES30.GL_FRAMEBUFFER, 1, COLOR_ATTACHMENT, 0)
                GLES30.glUseProgram(programCopy)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sourceTex)
                quad.draw()

                val r = (currentRadius / divisor).roundToInt()
                if (r < 1) continue

                if (scratchTex == 0 || scratchW != targetW || scratchH != targetH) {
                    if (scratchTex != 0) {
                        scratchBuf[0] = scratchTex
                        GLES30.glDeleteTextures(1, scratchBuf, 0)
                    }
                    scratchTex = TextureLoader.allocate(targetW, targetH)
                    scratchW = targetW
                    scratchH = targetH
                }

                val (weights, offsets) = calculateOptimizedWeights(r)
                GLES30.glUseProgram(programBlur)
                GLES30.glUniform1i(uSampleCount, weights.size)
                GLES30.glUniform1fv(uWeights, weights.size, weights, 0)
                GLES30.glUniform1fv(uOffsets, offsets.size, offsets, 0)

                // Pass 1: horizontal (outTex -> scratchTex)
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, framebuffers[1])
                GLES30.glFramebufferTexture2D(
                    GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                    GLES30.GL_TEXTURE_2D, scratchTex, 0,
                )
                GLES30.glInvalidateFramebuffer(GLES30.GL_FRAMEBUFFER, 1, COLOR_ATTACHMENT, 0)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, outTex)
                GLES30.glUniform2f(uStep, 1f / targetW, 0f)
                quad.draw()

                // Pass 2: vertical (scratchTex -> outTex)
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, framebuffers[0])
                GLES30.glInvalidateFramebuffer(GLES30.GL_FRAMEBUFFER, 1, COLOR_ATTACHMENT, 0)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, scratchTex)
                GLES30.glUniform2f(uStep, 0f, 1f / targetH)
                quad.draw()
            }
        } finally {
            if (scratchTex != 0) {
                scratchBuf[0] = scratchTex
                GLES30.glDeleteTextures(1, scratchBuf, 0)
            }
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            if (restoreWidth > 0 && restoreHeight > 0) {
                GLES30.glViewport(0, 0, restoreWidth, restoreHeight)
            }
        }

        return result
    }

    private fun calculateOptimizedWeights(radius: Int): Pair<FloatArray, FloatArray> =
        weightsCache.getOrPut(radius) {
            val sigma = max(radius / 3f, 0.5f)
            val standardWeights = FloatArray(radius + 1)
            var sum = 0f
            for (i in 0..radius) {
                val w = exp(-0.5f * (i * i) / (sigma * sigma))
                standardWeights[i] = w
                sum += if (i == 0) w else 2f * w
            }
            for (i in standardWeights.indices) standardWeights[i] /= sum

            val optWeights = ArrayList<Float>()
            val optOffsets = ArrayList<Float>()
            optWeights.add(standardWeights[0])
            optOffsets.add(0f)

            var i = 1
            while (i < standardWeights.size) {
                val w1 = standardWeights[i]
                val w2 = if (i + 1 < standardWeights.size) standardWeights[i + 1] else 0f
                val combined = w1 + w2
                optWeights.add(combined)
                optOffsets.add((w1 * i + w2 * (i + 1)) / combined)
                i += 2
            }

            val size = optWeights.size.coerceAtMost(MAX_SAMPLES)
            FloatArray(size) { optWeights[it] } to FloatArray(size) { optOffsets[it] }
        }

    fun release() {
        GLES30.glDeleteFramebuffers(2, framebuffers, 0)
        if (programBlur != 0) GLES30.glDeleteProgram(programBlur)
        if (programCopy != 0) GLES30.glDeleteProgram(programCopy)
        programBlur = 0
        programCopy = 0
    }
}
