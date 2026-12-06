package dev.abdus.apps.shimmer.gl

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import android.service.wallpaper.WallpaperService
import android.util.Log
import android.view.Choreographer
import android.view.SurfaceHolder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * OpenGL ES 3.0 wallpaper service driven by a background HandlerThread, EGL14, and Choreographer.
 */
open class GLWallpaperService : WallpaperService() {
    companion object {
        private const val TAG = "GLWallpaperService"
        const val RENDERMODE_WHEN_DIRTY = 0
        const val RENDERMODE_CONTINUOUSLY = 1
    }

    override fun onCreateEngine(): Engine = GLEngine()

    interface Renderer {
        fun onSurfaceCreated()
        fun onSurfaceChanged(width: Int, height: Int)
        fun onDrawFrame()
        fun onSurfaceDestroyed() {}
    }

    open inner class GLEngine : Engine() {
        private var renderer: Renderer? = null
        private var eglClientVersion = 3
        private var glThread: HandlerThread? = null
        private var glHandler: Handler? = null

        private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var eglConfig: EGLConfig? = null
        private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        private var currentHolder: SurfaceHolder? = null

        private var width = 0
        private var height = 0
        private var paused = false
        private var renderMode = RENDERMODE_CONTINUOUSLY
        private val renderPending = AtomicBoolean(false)
        private var choreographer: Choreographer? = null

        private val frameCallback = Choreographer.FrameCallback {
            renderPending.set(false)
            drawFrame()
        }
        private val scheduleFrameRunnable = Runnable { scheduleFrameLocked() }

        fun setEGLContextClientVersion(version: Int) {
            check(glThread == null) { "setRenderer has already been called" }
            require(version == 2 || version == 3) { "Only GLES 2.0 and 3.0 are supported" }
            eglClientVersion = version
        }

        fun setRenderer(renderer: Renderer) {
            check(glThread == null) { "setRenderer has already been called" }
            this.renderer = renderer
            val thread = HandlerThread("GLThread", Process.THREAD_PRIORITY_DEFAULT)
            thread.start()
            glThread = thread
            glHandler = Handler(thread.looper).also { h ->
                h.post { choreographer = Choreographer.getInstance() }
            }
        }

        fun setRenderMode(mode: Int) {
            glHandler?.post {
                renderMode = mode
                if (mode == RENDERMODE_CONTINUOUSLY) scheduleFrameLocked()
            }
        }

        open fun requestRender() {
            val handler = glHandler ?: return
            if (renderPending.compareAndSet(false, true)) {
                if (Looper.myLooper() == handler.looper) {
                    scheduleFrameLocked()
                } else {
                    handler.post(scheduleFrameRunnable)
                }
            }
        }

        fun queueEvent(runnable: Runnable) {
            glHandler?.post(runnable)
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            glHandler?.post {
                currentHolder = holder
                if (initEgl(holder)) {
                    renderer?.onSurfaceCreated()
                    if (width > 0 && height > 0) {
                        renderer?.onSurfaceChanged(width, height)
                        scheduleFrameLocked()
                    }
                }
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            glHandler?.post {
                currentHolder = holder
                this.width = width
                this.height = height
                if (eglSurface != EGL14.EGL_NO_SURFACE) {
                    renderer?.onSurfaceChanged(width, height)
                    scheduleFrameLocked()
                }
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            glHandler?.post {
                paused = !visible
                if (paused) {
                    choreographer?.removeFrameCallback(frameCallback)
                    renderPending.set(false)
                } else {
                    scheduleFrameLocked()
                }
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            val handler = glHandler
            if (handler != null) {
                val latch = CountDownLatch(1)
                handler.post {
                    try {
                        choreographer?.removeFrameCallback(frameCallback)
                        renderPending.set(false)
                        if (eglSurface != EGL14.EGL_NO_SURFACE) {
                            renderer?.onSurfaceDestroyed()
                            destroyEglSurface()
                        }
                        currentHolder = null
                    } finally {
                        latch.countDown()
                    }
                }
                try {
                    latch.await(2, TimeUnit.SECONDS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            super.onDestroy()
            val handler = glHandler
            val thread = glThread
            glHandler = null
            glThread = null
            if (handler != null && thread != null) {
                handler.post {
                    choreographer?.removeFrameCallback(frameCallback)
                    if (eglSurface != EGL14.EGL_NO_SURFACE) {
                        renderer?.onSurfaceDestroyed()
                    }
                    destroyEgl()
                    thread.quitSafely()
                }
                try {
                    thread.join(2000)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
        }

        private fun scheduleFrameLocked() {
            if (paused || eglSurface == EGL14.EGL_NO_SURFACE || width <= 0 || height <= 0) {
                renderPending.set(false)
                return
            }
            renderPending.set(true)
            choreographer?.let {
                it.removeFrameCallback(frameCallback)
                it.postFrameCallback(frameCallback)
            }
        }

        private fun drawFrame() {
            if (paused || eglSurface == EGL14.EGL_NO_SURFACE || width <= 0 || height <= 0) return

            renderer?.onDrawFrame()

            if (!EGL14.eglSwapBuffers(eglDisplay, eglSurface)) {
                val error = EGL14.eglGetError()
                if (error == EGL14.EGL_CONTEXT_LOST) {
                    Log.w(TAG, "EGL context lost, recreating")
                    renderer?.onSurfaceDestroyed()
                    destroyEgl()
                    val holder = currentHolder
                    if (holder != null && initEgl(holder)) {
                        renderer?.onSurfaceCreated()
                        if (width > 0 && height > 0) {
                            renderer?.onSurfaceChanged(width, height)
                            scheduleFrameLocked()
                        }
                    }
                } else {
                    Log.w(TAG, "eglSwapBuffers failed: 0x${Integer.toHexString(error)}")
                }
                return
            }

            if (renderMode == RENDERMODE_CONTINUOUSLY) {
                scheduleFrameLocked()
            }
        }

        private fun initEgl(holder: SurfaceHolder): Boolean {
            if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
                eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
                if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
                    Log.e(TAG, "eglGetDisplay failed")
                    return false
                }
                val version = IntArray(2)
                if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
                    Log.e(TAG, "eglInitialize failed")
                    eglDisplay = EGL14.EGL_NO_DISPLAY
                    return false
                }
                val configAttribs = intArrayOf(
                    EGL14.EGL_RED_SIZE, 8,
                    EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_DEPTH_SIZE, 0,
                    EGL14.EGL_STENCIL_SIZE, 0,
                    EGL14.EGL_RENDERABLE_TYPE, if (eglClientVersion == 3) 64 else 4,
                    EGL14.EGL_NONE,
                )
                val configs = arrayOfNulls<EGLConfig>(1)
                val numConfigs = IntArray(1)
                if (!EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] == 0) {
                    Log.e(TAG, "eglChooseConfig failed")
                    return false
                }
                eglConfig = configs[0]
            }

            if (eglContext == EGL14.EGL_NO_CONTEXT) {
                val contextAttribs = intArrayOf(
                    EGL14.EGL_CONTEXT_CLIENT_VERSION, eglClientVersion,
                    EGL14.EGL_NONE,
                )
                eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
                if (eglContext == EGL14.EGL_NO_CONTEXT) {
                    Log.e(TAG, "eglCreateContext failed")
                    return false
                }
            }

            destroyEglSurface()
            val surface = EGL14.eglCreateWindowSurface(
                eglDisplay, eglConfig, holder.surface, intArrayOf(EGL14.EGL_NONE), 0,
            )
            if (surface == null || surface == EGL14.EGL_NO_SURFACE) {
                Log.e(TAG, "eglCreateWindowSurface failed: ${EGL14.eglGetError()}")
                return false
            }
            eglSurface = surface

            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                Log.e(TAG, "eglMakeCurrent failed: ${EGL14.eglGetError()}")
                destroyEglSurface()
                return false
            }
            EGL14.eglSwapInterval(eglDisplay, 1)
            return true
        }

        private fun destroyEglSurface() {
            if (eglSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglMakeCurrent(
                    eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT,
                )
                EGL14.eglDestroySurface(eglDisplay, eglSurface)
                eglSurface = EGL14.EGL_NO_SURFACE
            }
        }

        private fun destroyEgl() {
            destroyEglSurface()
            if (eglContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglDestroyContext(eglDisplay, eglContext)
                eglContext = EGL14.EGL_NO_CONTEXT
            }
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglTerminate(eglDisplay)
                eglDisplay = EGL14.EGL_NO_DISPLAY
            }
            eglConfig = null
        }
    }
}
