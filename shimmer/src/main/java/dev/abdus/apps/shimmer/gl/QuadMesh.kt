package dev.abdus.apps.shimmer.gl

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Fullscreen quad backed by a static 4-vertex triangle-strip VBO wrapped in a VAO.
 * Holds GL object names, so each EGL context needs its own instance.
 */
class QuadMesh {
    private var vao = 0
    private var vbo = 0

    companion object {
        private const val VERTEX_COUNT = 4
        private const val POSITION_BYTES = VERTEX_COUNT * 2 * 4
        private const val TEX_COORD_BYTES = VERTEX_COUNT * 2 * 4

        private val VERTEX_DATA = floatArrayOf(
            -1f, 1f,   // Top-left
            -1f, -1f,  // Bottom-left
            1f, 1f,    // Top-right
            1f, -1f,   // Bottom-right
        )

        private val TEX_COORD_DATA = floatArrayOf(
            0f, 0f,
            0f, 1f,
            1f, 0f,
            1f, 1f,
        )
    }

    /** Must be called with the program linked; the VAO records the given attribute locations. */
    fun init(positionAttrib: Int = 0, texCoordAttrib: Int = 1) {
        release()

        val data = ByteBuffer.allocateDirect(POSITION_BYTES + TEX_COORD_BYTES)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(VERTEX_DATA)
            .put(TEX_COORD_DATA)
        data.position(0)

        val ids = IntArray(1)
        GLES30.glGenBuffers(1, ids, 0)
        vbo = ids[0]
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(
            GLES30.GL_ARRAY_BUFFER, POSITION_BYTES + TEX_COORD_BYTES, data, GLES30.GL_STATIC_DRAW,
        )

        GLES30.glGenVertexArrays(1, ids, 0)
        vao = ids[0]
        GLES30.glBindVertexArray(vao)
        GLES30.glEnableVertexAttribArray(positionAttrib)
        GLES30.glVertexAttribPointer(positionAttrib, 2, GLES30.GL_FLOAT, false, 0, 0)
        GLES30.glEnableVertexAttribArray(texCoordAttrib)
        GLES30.glVertexAttribPointer(texCoordAttrib, 2, GLES30.GL_FLOAT, false, 0, POSITION_BYTES)

        GLES30.glBindVertexArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    fun draw() {
        if (vao == 0) return
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, VERTEX_COUNT)
    }

    fun release() {
        val ids = IntArray(1)
        if (vao != 0) {
            ids[0] = vao
            GLES30.glDeleteVertexArrays(1, ids, 0)
            vao = 0
        }
        if (vbo != 0) {
            ids[0] = vbo
            GLES30.glDeleteBuffers(1, ids, 0)
            vbo = 0
        }
    }
}
