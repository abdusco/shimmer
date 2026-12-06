package dev.abdus.apps.shimmer.gl

import android.opengl.GLES30

class ShimmerProgram {
    val program: Int = ShaderCompiler.buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
    val attribPosition: Int = GLES30.glGetAttribLocation(program, "aPosition")
    val attribTexCoords: Int = GLES30.glGetAttribLocation(program, "aTexCoords")
    val uniforms: UniformCache

    init {
        // Texture units never change, so bind the samplers once instead of per draw.
        GLES30.glUseProgram(program)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uTexture0"), 0)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uTexture1"), 1)
        uniforms = UniformCache(program)
    }

    fun release() {
        GLES30.glDeleteProgram(program)
    }

    companion object {
        private val VERTEX_SHADER = """
            #version 300 es
            uniform vec3 uViewportTransform;
            layout(location = 0) in vec2 aPosition;
            layout(location = 1) in vec2 aTexCoords;
            out vec2 vTexCoords;
            out vec2 vScreenPos;
            void main() {
                vTexCoords = aTexCoords;
                vScreenPos = aPosition * 0.5 + 0.5;
                gl_Position = vec4(
                    aPosition.x * uViewportTransform.x + uViewportTransform.z,
                    aPosition.y * uViewportTransform.y,
                    0.0,
                    1.0
                );
            }
        """.trimIndent()

        private val FRAGMENT_SHADER = """
            #version 300 es
            precision mediump float;

            #define MAX_FINGERS 5

            uniform sampler2D uTexture0;
            uniform sampler2D uTexture1;
            uniform float uBlurMix;
            uniform float uAlpha;
            uniform vec3 uDuotoneLightColor;
            uniform vec3 uDuotoneDarkColor;
            uniform float uDuotoneOpacity;
            uniform int uDuotoneBlendMode;
            uniform float uDimAmount;
            uniform float uGrainAmount;
            uniform highp vec2 uGrainCount;
            uniform int uTouchPointCount;
            uniform highp vec4 uTouchPoints[MAX_FINGERS];
            uniform highp float uTime;

            in highp vec2 vTexCoords;
            in highp vec2 vScreenPos;
            out vec4 fragColor;

            #define LUMINOSITY(c) (dot(c, vec3(0.2126, 0.7152, 0.0722)))
            #define DUOTONE_BLEND_MODE_SCREEN 1
            #define EPSILON 1e-7
            #define INV_MAX_DISTORTION_OFFSET 50.0
            #define MAX_JITTER_AMPLITUDE 0.03

            highp float hash12(highp vec2 p) {
                highp vec3 p3 = fract(vec3(p.xyx) * 0.1031);
                p3 += dot(p3, p3.yzx + 33.33);
                return fract((p3.x + p3.y) * p3.z);
            }

            float valueNoise(highp vec2 p) {
                highp vec2 i = floor(p);
                highp vec2 f = fract(p);
                highp vec2 u = f * f * (3.0 - 2.0 * f);
                highp float a = hash12(i);
                highp float b = hash12(i + vec2(1.0, 0.0));
                highp float c = hash12(i + vec2(0.0, 1.0));
                highp float d = hash12(i + vec2(1.0));
                return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
            }

            vec3 sampleBlurred(highp vec2 uv) {
                if (uBlurMix < 0.001) return texture(uTexture0, uv).rgb;
                if (uBlurMix > 0.999) return texture(uTexture1, uv).rgb;
                return mix(texture(uTexture0, uv).rgb, texture(uTexture1, uv).rgb, uBlurMix);
            }

            vec3 applyDuotone(vec3 color) {
                if (uDuotoneOpacity <= 0.001) return color;
                float lum = LUMINOSITY(color);
                vec3 duotone = mix(uDuotoneDarkColor, uDuotoneLightColor, lum);
                if (uDuotoneBlendMode == DUOTONE_BLEND_MODE_SCREEN) {
                    duotone = 1.0 - (1.0 - color) * (1.0 - duotone);
                }
                return mix(color, duotone, uDuotoneOpacity);
            }

            vec3 applyDithering(vec3 color) {
                highp uint x = uint(gl_FragCoord.x);
                highp uint y = uint(gl_FragCoord.y);
                float dither = float(((x ^ y) * 14923u) & 255u) / 255.0;
                return color + (dither - 0.5) / 128.0;
            }

            vec3 applyNoise(vec3 color, float amount) {
                float lum = LUMINOSITY(color);
                float noise = hash12(floor(vTexCoords * uGrainCount));
                float mask = 4.0 * lum * (1.0 - lum);
                return color + (noise - 0.5) * amount * (0.1 + 0.5 * mask);
            }

            highp vec2 calculateTouchOffset() {
                highp vec2 offset = vec2(0.0);
                for (int i = 0; i < MAX_FINGERS; i++) {
                    if (i >= uTouchPointCount) break;

                    highp vec4 tp = uTouchPoints[i];
                    highp vec2 delta = vScreenPos - tp.xy;
                    highp float distSq = dot(delta, delta);
                    highp float radius = tp.z;

                    if (distSq < radius * radius) {
                        highp float invDist = inversesqrt(distSq + EPSILON);
                        highp float falloff = 1.0 - (distSq * invDist) / radius;
                        offset += (delta * invDist) * (tp.w * falloff);
                    }
                }
                return offset;
            }

            vec2 getNoiseVector() {
                highp float t = uTime * 0.5;
                highp vec2 base = vTexCoords * 5.0;
                float n1 = valueNoise(base + vec2(t, t * 1.3));
                float n2 = valueNoise(base + vec2(7.1, 4.3) + vec2(t * 1.7, t * 0.9));
                return (vec2(n1, n2) - 0.5) * 2.0;
            }

            // centerColor is the already duotoned sample at uv (green channel); only R and B need sampling.
            vec3 applyChromaticAberration(highp vec2 uv, highp vec2 offset, float offsetLen, vec3 centerColor) {
                vec2 jitterVec = getNoiseVector();
                float noiseStrength = clamp(offsetLen * INV_MAX_DISTORTION_OFFSET, 0.0, 1.0);
                highp vec2 shift = offset + vec2(jitterVec * (MAX_JITTER_AMPLITUDE * noiseStrength));

                vec3 r = applyDuotone(sampleBlurred(uv + shift));
                vec3 b = applyDuotone(sampleBlurred(uv - shift));
                return vec3(r.r, centerColor.g, b.b);
            }

            void main() {
                vec3 color = applyDuotone(sampleBlurred(vTexCoords));

                if (uTouchPointCount > 0) {
                    highp vec2 touchOffset = calculateTouchOffset();
                    highp float offsetSq = dot(touchOffset, touchOffset);
                    if (offsetSq > 1e-8) {
                        color = applyChromaticAberration(vTexCoords, touchOffset, sqrt(offsetSq), color);
                    }
                }

                color *= (1.0 - uDimAmount);

                if (uGrainAmount > 0.0) {
                    color = applyNoise(color, uGrainAmount);
                } else {
                    color = applyDithering(color);
                }

                fragColor = vec4(clamp(color, 0.0, 1.0), uAlpha);
            }
        """.trimIndent()
    }
}
