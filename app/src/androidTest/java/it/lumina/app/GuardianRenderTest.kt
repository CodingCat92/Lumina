package it.lumina.app

import android.graphics.Bitmap
import android.opengl.EGL14.*
import android.opengl.GLES20.*
import it.lumina.app.ui.GuardianRenderer
import it.lumina.domain.*
import java.nio.ByteBuffer
import org.junit.Test
import org.junit.Assert.*

/** Render every rig offscreen, independently of SurfaceView composition and PixelCopy timing. */
class GuardianRenderTest {
    @Test fun portraitsInThreeDimensions() {
        val d=eglGetDisplay(EGL_DEFAULT_DISPLAY)
        check(eglInitialize(d,IntArray(2),0,IntArray(2),0))
        val cfg=arrayOfNulls<android.opengl.EGLConfig>(1)
        val attrs=intArrayOf(EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_RENDERABLE_TYPE,EGL_OPENGL_ES2_BIT,
            EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_DEPTH_SIZE,16,EGL_NONE)
        check(eglChooseConfig(d,attrs,0,cfg,0,1,IntArray(1),0))
        val n=480
        val s=eglCreatePbufferSurface(d,cfg[0],intArrayOf(EGL_WIDTH,n,EGL_HEIGHT,n,EGL_NONE),0)
        val ctx=eglCreateContext(d,cfg[0],EGL_NO_CONTEXT,intArrayOf(EGL_CONTEXT_CLIENT_VERSION,2,EGL_NONE),0)
        check(eglMakeCurrent(d,s,s,ctx))
        try {
            val atlas=Bitmap.createBitmap(n*3,n*5,Bitmap.Config.ARGB_8888)
            val bytes=ByteBuffer.allocateDirect(n*n*4)
            fun frame(r:GuardianRenderer,time:Long=0L):IntArray {
                r.drawAt(time)
                bytes.position(0)
                glReadPixels(0,0,n,n,GL_RGBA,GL_UNSIGNED_BYTE,bytes)
                assertEquals(GL_NO_ERROR,glGetError())
                return IntArray(n*n) { i ->
                    val j=((n-i/n-1)*n+i%n)*4
                    android.graphics.Color.rgb(bytes[j].toInt() and 255,bytes[j+1].toInt() and 255,bytes[j+2].toInt() and 255)
                }
            }
            val hashes=mutableSetOf<Int>()
            for(g in Guardian.entries) for(i in 1..3) {
                val r=GuardianRenderer(g,i,Vault(),false,3) { fail("Errore di compilazione degli shader") }
                r.onSurfaceCreated(null,null);r.onSurfaceChanged(null,n,n)
                val picture=frame(r)
                assertTrue(picture.count { it!=picture[0] }>n*n/24)
                assertTrue(hashes.add(picture.contentHashCode()))
                atlas.setPixels(picture,0,n,(i-1)*n,g.ordinal*n,n,n)
                r.yaw+=90
                assertFalse(frame(r).contentEquals(picture))
            }
            writeVisual("custodi-3d",atlas)
            // Sample a live reaction with a fixed camera, then rotate around the character.
            val fox=GuardianRenderer(Guardian.FENN,3,Vault(),true,3) { fail("Shader Fenn") }
            fox.onSurfaceCreated(null,null);fox.onSurfaceChanged(null,n,n)
            val still=frame(fox,850L)
            fox.reaction=2
            fox.started=0L
            assertFalse(still.contentEquals(frame(fox,850L)))
            val sheet=Bitmap.createBitmap(n*6,n*4,Bitmap.Config.ARGB_8888)
            repeat(3) { part ->
                repeat(24) { i ->
                    val k=part*24+i
                    val turn=((k-23)/48f).coerceIn(0f,1f)
                    fox.yaw=32f+360f*turn*turn*(3f-2f*turn)
                    sheet.setPixels(frame(fox,k*1000L/16),0,n,(i%6)*n,(i/6)*n,n,n)
                }
                writeVisual("fenn-$part",sheet)
            }
        } finally {
            eglMakeCurrent(d,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT)
            eglDestroySurface(d,s);eglDestroyContext(d,ctx);eglTerminate(d)
        }
    }
}
