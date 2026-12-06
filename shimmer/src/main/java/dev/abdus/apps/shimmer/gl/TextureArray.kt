package dev.abdus.apps.shimmer.gl

import android.opengl.GLES30

class TextureArray {
    private var handles = IntArray(0)
    var aspectRatio = 0f
        private set

    val isEmpty: Boolean get() = handles.isEmpty()
    val size: Int get() = handles.size
    val sourceHandle: Int get() = if (handles.isNotEmpty()) handles[0] else 0

    fun set(newHandles: IntArray, aspectRatio: Float) {
        release()
        handles = newHandles
        this.aspectRatio = aspectRatio
        GLES30.glFlush()
    }

    fun replaceBlurred(blurredHandles: IntArray) {
        if (handles.isEmpty()) return
        if (handles.size > 1) {
            GLES30.glDeleteTextures(handles.size - 1, handles, 1)
        }
        val next = IntArray(1 + blurredHandles.size)
        next[0] = handles[0]
        blurredHandles.copyInto(next, destinationOffset = 1)
        handles = next
        GLES30.glFlush()
    }

    fun bind(index: Int, textureUnit: Int) {
        require(index in handles.indices) { "Invalid texture index" }
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + textureUnit)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, handles[index])
    }

    fun release() {
        if (handles.isNotEmpty()) {
            GLES30.glDeleteTextures(handles.size, handles, 0)
            handles = IntArray(0)
            aspectRatio = 0f
        }
    }
}
