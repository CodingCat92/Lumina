package it.lumina.app.ui

import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import it.lumina.domain.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

/** Procedural joint hierarchy. +Y up, +Z forward. All parts share a single indexed mesh. */
internal class GuardianRenderer(
    val species:Guardian,val stage:Int,val vault:Vault,val motion:Boolean,val detail:Int,
    val failure:()->Unit
):GLSurfaceView.Renderer {
    @Volatile var yaw=32f
    @Volatile var pitch=8f
    @Volatile var zoom=1f
    @Volatile var reaction=0
    @Volatile var started=-10000L
    fun react(which:Int) { reaction=which; started=SystemClock.uptimeMillis() }
    private val vertex="""
        attribute vec3 p;
        uniform mat4 camera, model;
        uniform vec4 form;
        varying vec3 normal, local;
        void main(){
            float taper=max(.06,1.-form.w*p.y);
            vec3 q=p*vec3(taper,1.,taper);
            gl_Position=camera*model*vec4(q*form.xyz,1.);
            normal=mat3(model)*(vec3(p.x,p.y*taper+form.w*dot(p.xz,p.xz),p.z)/form.xyz);
            local=p;
        }
    """
    private val fragment="""
        precision mediump float;
        varying vec3 normal, local;
        uniform vec4 tint;
        void main(){
            vec3 n=normalize(normal);
            vec3 l=normalize(vec3(-.6,.9,.55));
            float key=max(0.,dot(n,l));
            float rim=pow(1.-abs(n.z),2.6);
            float spec=pow(max(0.,dot(n,normalize(l+vec3(0.,0.,1.)))),27.);
            float strands=.96+.04*sin(local.x*78.+local.z*35.+sin(local.y*9.));
            vec3 c=tint.rgb*(vec3(.27,.32,.44)+vec3(1.,.88,.68)*key*strands+tint.a);
            gl_FragColor=vec4(c+vec3(.36,.65,.95)*rim*.55+vec3(1.,.92,.76)*spec*.33,1.);
        }
    """
    private var program=0
    private var model=0
    private var form=0
    private var tint=0
    private var camera=0
    private var count=0
    private var aspect=1f
    private val projection=FloatArray(16)
    private val bones=Array(14) { FloatArray(16) }
    private var depth=0
    private val bone get()=bones[depth]
    override fun onSurfaceChanged(gl:GL10?,w:Int,h:Int) { glViewport(0,0,w,h); aspect=w.toFloat()/h.coerceAtLeast(1) }
    override fun onSurfaceCreated(gl:GL10?,cfg:EGLConfig?) {
        try {
            fun shader(kind:Int,src:String):Int {
                val s=glCreateShader(kind)
                glShaderSource(s,src); glCompileShader(s)
                val ok=IntArray(1); glGetShaderiv(s,GL_COMPILE_STATUS,ok,0)
                check(ok[0]!=0)
                return s
            }
            program=glCreateProgram()
            glAttachShader(program,shader(GL_VERTEX_SHADER,vertex))
            glAttachShader(program,shader(GL_FRAGMENT_SHADER,fragment))
            glBindAttribLocation(program,0,"p"); glLinkProgram(program)
            val ok=IntArray(1); glGetProgramiv(program,GL_LINK_STATUS,ok,0); check(ok[0]!=0)
            glUseProgram(program)
            model=glGetUniformLocation(program,"model"); form=glGetUniformLocation(program,"form")
            tint=glGetUniformLocation(program,"tint"); camera=glGetUniformLocation(program,"camera")
            val n=when(detail) { 3->18;2->14;else->10 }
            val rows=n/2
            val v=ByteBuffer.allocateDirect((rows+1)*(n+1)*12).order(ByteOrder.nativeOrder()).asFloatBuffer()
            val ix=ByteBuffer.allocateDirect(rows*n*12).order(ByteOrder.nativeOrder()).asShortBuffer()
            for(i in 0..rows) for(j in 0..n) {
                val a=PI*i/rows; val b=PI*2*j/n
                v.put((sin(a)*cos(b)).toFloat()).put(cos(a).toFloat()).put((sin(a)*sin(b)).toFloat())
                if(i<rows && j<n) {
                    val k=i*(n+1)+j
                    for(index in intArrayOf(k,k+n+1,k+1,k+1,k+n+1,k+n+2)) ix.put(index.toShort())
                }
            }
            count=ix.position()
            v.position(0); ix.position(0)
            val buffers=IntArray(2); glGenBuffers(2,buffers,0)
            glBindBuffer(GL_ARRAY_BUFFER,buffers[0]); glBufferData(GL_ARRAY_BUFFER,v.capacity()*4,v,GL_STATIC_DRAW)
            glEnableVertexAttribArray(0); glVertexAttribPointer(0,3,GL_FLOAT,false,0,0)
            glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,buffers[1]); glBufferData(GL_ELEMENT_ARRAY_BUFFER,count*2,ix,GL_STATIC_DRAW)
            glEnable(GL_DEPTH_TEST)
        } catch(_:Exception) { program=0; failure() }
    }
    private inline fun joint(x:Float,y:Float,z:Float,rz:Float=0f,rx:Float=0f,ry:Float=0f,render:()->Unit) {
        bone.copyInto(bones[depth+1]); depth++
        Matrix.translateM(bone,0,x,y,z)
        if(ry!=0f) Matrix.rotateM(bone,0,ry,0f,1f,0f)
        if(rx!=0f) Matrix.rotateM(bone,0,rx,1f,0f,0f)
        if(rz!=0f) Matrix.rotateM(bone,0,rz,0f,0f,1f)
        render()
        depth--
    }
    private fun part(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,color:Int,
                     rz:Float=0f,rx:Float=0f,tip:Float=0f,light:Float=0f) {
        joint(x,y,z,rz,rx) {
            glUniformMatrix4fv(model,1,false,bone,0)
            glUniform4f(form,w,h,d,tip)
            glUniform4f(tint,(color shr 16 and 255)/255f,(color shr 8 and 255)/255f,(color and 255)/255f,light)
            glDrawElements(GL_TRIANGLES,count,GL_UNSIGNED_SHORT,0)
        }
    }
    private val owl=species==Guardian.NYX
    private val dragon=species==Guardian.DRAKO
    private val deer=species==Guardian.MILO
    private val water=species==Guardian.NAMI
    private val fox=species==Guardian.FENN
    private val ivory=0xffe6bc
    private val gold=0xe6a13e
    private val coal=0x171526
    private val fur=when(species) {
        Guardian.FENN->if(stage==3) 0xf0cd91 else 0xc85923
        Guardian.DRAKO->when(stage) { 1->0x459fa7;2->0x235578;else->0x472773 }
        Guardian.NYX->when(stage) { 1->0x795044;2->0x343875;else->0x261951 }
        Guardian.MILO->when(stage) { 1->0x878a38;2->0x69462b;else->0x11634c }
        Guardian.NAMI->when(stage) { 1->0x49bdbc;2->0x19578e;else->0x32bca7 }
    }
    private val gem=intArrayOf(0xff9a32,0x52daff,0xad83ff,0x67f389,0x5fffe2)[species.ordinal]
    private val gear=vault.worn.map { Treasury.items[it] }.associate { it.slot to
        intArrayOf(0xb7bdcc,0x39c788,0x359fff,0x9453fa,0xffb523,0xf5413b)[it.rank] }
    private val sides=floatArrayOf(-1f,1f)
    override fun onDrawFrame(gl:GL10?) = drawAt(SystemClock.uptimeMillis())

    /** The emulator can reproduce gestures at fixed timestamps using the same renderer. */
    internal fun drawAt(now:Long) {
        if(program==0) return
        glClearColor(.035f,.066f,.105f,1f)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        val t=if(motion) (now%600000L)*.001f else 0f
        val pulse=if(motion) sin(((now-started)/1700f).coerceIn(0f,1f)*PI.toFloat()) else 0f
        val jump=if(reaction==2) pulse else 0f
        val calm=if(reaction==1) pulse else 0f
        val s=stage.toFloat()
        val half=(if(stage==3) 2.26f else 2.06f)/zoom*max(1f,1.12f/aspect)
        Matrix.frustumM(projection,0,-half*aspect/9,half*aspect/9,-half/9,half/9,1f,24f)
        Matrix.translateM(projection,0,0f,0f,-9f)
        glUniformMatrix4fv(camera,1,false,projection,0)
        Matrix.setIdentityM(bone,0)
        Matrix.rotateM(bone,0,pitch,1f,0f,0f)
        Matrix.rotateM(bone,0,yaw,0f,1f,0f)
        part(0f,-1.34f,0f,1.7f,.11f,1.7f,0x483a39)
        part(0f,-1.29f,0f,1.64f,.08f,1.64f,BrassMetal)
        part(0f,-1.25f,0f,1.57f,.06f,1.57f,0x233349)
        val breath=sin(t*2.15f)
        val lift=jump*.46f+if(water) .17f*sin(t*1.6f) else 0f
        joint(0f,lift-(if(stage==1 && !water) .29f else .14f),0f) {
            val upright=owl || water
            val size=if(stage==1) .85f else 1f
            Matrix.scaleM(bone,0,size,size,size)
            part(0f,.02f,0f,.49f,.5f+breath*.017f,if(upright) .52f else .94f,fur)
            part(0f,.26f,.49f,.43f,.68f+.018f*breath,.42f,if(owl) fur else ivory,rx=16f)
            if(!owl) tails(t,jump)
            if(owl && stage==3) {
                // A moving constellation traces a halo behind Astralis.
                for(i in 0..31) {
                    val a=i*(PI.toFloat()/16f)+t*.29f
                    val radius=if(i%4==0) .069f else .027f
                    part(.95f*cos(a),.94f+.95f*sin(a),.03f,radius,radius,.034f,if(i%4==0) gold else gem,light=.8f)
                }
            }
            for(b in sides) {
                if(!water) legs(b,upright,jump)
                else gear[4]?.let { part(b*.39f,.21f,.07f,.145f,.12f,.25f,it) }
                if(stage==3) {
                    if(dragon) for(i in 0..4) {
                        part(b*.34f,.46f-i*.11f,.41f-.22f*i,.14f,.38f-i*.042f,.16f,gold,-b*41f,-36f,.81f)
                    }
                    if(deer) for(i in 0..5) {
                        val angle=i*.51f
                        part(b*.42f*cos(angle),.47f+.06f*sin(angle),.43f+.41f*sin(angle),
                            .18f,.31f,.12f,if(i%2==0) 0x7db344 else 0x29855a,-b*53f,28f,.73f)
                    }
                    if(water) {
                        // Two wake ribbons follow the body independently of the tail.
                        for(i in 0..13) {
                            val a=i*.34f+t*1.8f
                            val r=.096f-.004f*i
                            part(b*(.31f+.076f*i),-.04f-.048f*i+sin(a)*.17f,.26f-.094f*i,
                                r*1.52f,r,r*1.75f,if(i%4==3) ivory else gem,light=.6f)
                        }
                    }
                }
                if(owl || dragon || water || 2 in gear) {
                    wings(b,t,jump,0f)
                    if((owl || dragon) && stage==3) wings(b,t,jump,-.42f)
                }
                if(stage>=2) for(i in 0..3) part(.32f*b,.53f-.11f*i,.38f-.25f*i,.105f,.28f,.13f,
                    if(deer) 0x468341 else gem,-23*b,-45f,.73f,.23f)
                gear[1]?.let { part(.36f*b,.08f,.13f,.23f,.51f,.72f,it,-9*b) }
            }
            if(gear.containsKey(2)) part(0f,.22f,-.57f,.59f,.14f,.95f,gear.getValue(2),rx=-26f+5*breath)
            val headScale=if(stage==1) 1.16f else 1f
            if(stage==3 && 3 !in gear) {
                part(0f,.52f,.58f,.5f,.088f,.44f,gold,rx=-13f)
                part(0f,.43f,1f,.112f,.146f,.074f,gem,tip=-.52f,light=.58f)
            }
            joint(0f,.86f+breath*.021f,.72f,4f*sin(.85f*t)+calm*12f,calm*14f-jump*14f,13f*sin(t*.73f)+pulse*14f) {
                Matrix.scaleM(bone,0,headScale,headScale,headScale)
                head(t,calm,s)
            }
            gear[3]?.let { part(0f,.45f,.57f,.56f,.073f,.51f,it,rx=-13f) }
            if(5 in gear || vault.relicKey!=null) part(0f,.24f,.94f,.13f,.17f,.08f,gear[5]?:gold,light=.55f)
            if(stage==3 || 7 in gear || pulse>.01f) {
                for(i in 0..25) {
                    val a=t*.82f+i*2.4f
                    val r=1.44f+pulse*.41f
                    part(r*cos(a),.24f+.91f*sin(i*1.7f+t),r*sin(a),.022f,.04f,.022f,gear[7]?:gem,light=1.4f)
                }
            }
        }
    }
    private val BrassMetal=0xae803f
    private fun head(t:Float,calm:Float,s:Float) {
        val w=if(owl) .66f else .53f
        part(0f,0f,0f,w,.49f,.47f,fur)
        for(b in sides) {
            val blink=if(t%4.7f in 4.5f..4.68f || calm>.66f) .013f else if(owl) .167f else .096f
            if(owl) part(b*.26f,.01f,.31f,.317f,.34f,.13f,ivory)
            else part(b*.36f,-.17f,.13f,.16f,.32f,.21f,ivory,rz=b*56,tip=.67f)
            part(b*.235f,.025f,.43f,if(owl) .178f else .102f,blink,.059f,coal)
            if(blink>.02f) {
                part(b*.23f,.02f,.483f,blink*.72f,blink*.77f,.028f,if(owl) gold else gem,light=.35f)
                part(b*.23f,.02f,.508f,blink*.32f,blink*.62f,.014f,coal)
                part(b*.23f-.017f,.057f,.523f,.017f,.019f,.009f,0xffffff,light=.5f)
            }
            val tilt=-b*(if(deer || water) 64f else 21f)+sin(4*t+b)*4f
            joint(.32f*b,.24f,0f,tilt) {
                part(0f,.24f,0f,.164f,if(owl) .25f else .37f,.13f,if(dragon) gem else fur,tip=.78f)
                part(0f,.22f,.093f,.099f,.24f,.05f,if(fox) 0x963c37 else gold,tip=.74f)
            }
            if(stage==3 && water) {
                // Fan of translucent-looking fins sweeping back above the ears.
                for(i in 0..4) {
                    val fin=.48f-i*.052f
                    joint(b*.29f,.19f,-.08f,-b*(28f+i*20f+6f*sin(t*2f)),-32f) {
                        part(0f,fin,0f,.113f,fin*1.18f,.075f,if(i%2==0) gem else ivory,tip=.79f,light=.32f)
                    }
                }
            }
            if(deer || dragon && stage>1 || fox && stage==3) {
                joint(b*.22f,.33f,-.15f,-b*23,-28f) {
                    part(0f,s*.17f,0f,.085f,s*.24f,.08f,if(deer) gold else gem,tip=.72f)
                    if(dragon && stage==3) {
                        part(b*.22f,.39f,.02f,.14f,.58f,.12f,gold,-b*36f,tip=.86f)
                        part(b*.45f,.73f,.02f,.07f,.16f,.09f,gem,-b*36f,tip=.89f,light=.66f)
                    }
                    if(deer) for(i in 1..stage) {
                        part(b*.09f,i*.24f,0f,.055f,.24f,.057f,gold,-b*47,tip=.5f)
                        part(b*.26f,i*.24f+.16f,0f,.098f,.14f,.06f,gem,-b*50,tip=.57f)
                    }
                }
            }
        }
        if(owl) part(0f,-.15f,.48f,.093f,.153f,.123f,gold,rx=-21f,tip=-.88f)
        else {
            val length=when { dragon->.36f; water->.13f; else->.24f }
            part(0f,-.16f,.41f,.217f,.166f,length,if(dragon) fur else ivory)
            part(0f,-.12f,.398f+length,.10f,.071f,.069f,coal,tip=-.34f)
        }
        if(stage>=2 || 6 in gear) part(0f,.264f,.401f,.075f,.125f,.05f,gear[6]?:gem,rx=-20f,light=.77f)
        gear[0]?.let {
            part(0f,.33f,0f,w*.96f,.085f,.417f,it)
            for(i in -2..2) part(i*.145f,.435f,.32f-abs(i)*.055f,.067f,.18f-.035f*abs(i),.05f,it,tip=.77f)
        }
    }
    private fun legs(b:Float,upright:Boolean,jump:Float) {
        for(i in 0..(if(upright) 0 else 1)) {
            val z=if(i==0) .53f else -.55f
            joint(b*.31f,-.12f,z,rx=jump*(if(i==0) -36 else 28)) {
                part(0f,-.2f,0f,.177f,.34f,.213f,fur,rx=if(i==0) 4f else -21f)
                part(0f,-.57f,.006f,.117f,.34f,.115f,if(owl) gold else coal,rx=if(i==0) 0f else 12f)
                part(0f,-.856f,.066f,.15f,.099f,.211f,if(deer) coal else ivory)
                gear[4]?.let { part(0f,-.68f,0f,.16f,.091f,.149f,it) }
            }
        }
    }
    private fun wings(b:Float,t:Float,jump:Float,y:Float) {
        val beat=sin(t*2.3f+y*2)*7+jump*44
        val span=(if(stage==1) .55f else if(stage==2) .88f else 1.11f)*(if(y==0f) 1f else .78f)
        val angle=when { water -> -15f; stage==3 -> 34f; else -> 20f }
        joint(b*.38f,.37f+y,.07f,b*(angle+beat+y*108f),-15f) {
            Matrix.scaleM(bone,0,span,span,span)
            part(b*.36f,0f,0f,.56f,.19f,.17f,gear[2]?:fur)
            for(i in 0..8) {
                joint(b*(.21f+i*.077f),0f,-.06f,b*(24f+i*7f),-18f) {
                    val len=.54f+.03f*i
                    part(0f,-len*.44f,0f,.118f,len*.7f,.076f,if(i%3==0) gem else gear[2]?:fur,tip=-.66f)
                    if(dragon) part(.08f*b,-len*.44f,.04f,.033f,len*.72f,.04f,if(stage==3) gold else ivory,tip=-.82f)
                    if(stage==3) part(0f,-len*.97f,.046f,.06f,len*.23f,.037f,if(owl) gold else gem,tip=-.76f,light=.43f)
                }
            }
        }
    }
    private fun tails(t:Float,jump:Float) {
        val n=if(fox) listOf(1,3,9)[stage-1] else 1
        for(i in 0 until n) {
            val fan=(i-(n-1)*.5f)/max(1,n/2)
            val a=sin(t*1.7f+i*.44f)
            joint(0f,.02f,-.65f,ry=fan*72+15*a+if(n==1) 26f else 0f) {
                if(fox || deer) {
                    val r=if(deer) .36f else 1f
                    joint(0f,0f,0f,rx=37f+19f*a+12f*jump) {
                        part(0f,0f,-.62f*r,.24f*r,.25f*r,.91f*r,fur)
                        part(0f,.15f*r,-1.26f*r,.22f*r,.49f*r,.23f*r,if(stage==3) gold else ivory,rx=-58f,tip=.7f)
                    }
                } else {
                    for(k in 0..8) {
                        val r=.28f-k*.024f
                        part(.28f*sin(t*2+k*.42f),-.15f+.22f*sin(t+k*.35f),-.158f*k,r,r,.26f,fur)
                    }
                    if(water) for(b in sides) part(.28f*sin(t*2+3.36f)+b*.2f,-.15f+.22f*sin(t+2.8f),-1.42f,.14f,.45f,.09f,gem,-b*60,-38f,.55f)
                }
            }
        }
    }
}
