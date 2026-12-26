package it.lumina.app.ui

import android.content.res.Resources
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import it.lumina.app.R
import it.lumina.domain.Guardian
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.*

/** The 3D rig is rendered ahead of time. Only one 1920 × 1920 atlas is cached.
 * Each view consists of 20 stride frames and five stationary breathing poses. */
internal object TrailFrames {
    private val cache = LruCache<Int,ImageBitmap>(1)
    fun sheet(guardian: Guardian, stage:Int):Int = when (guardian) {
        Guardian.FENN -> listOf(R.drawable.walk_fenn_1,R.drawable.walk_fenn_2,R.drawable.walk_fenn_3)
        Guardian.DRAKO -> listOf(R.drawable.walk_drako_1,R.drawable.walk_drako_2,R.drawable.walk_drako_3)
        Guardian.NYX -> listOf(R.drawable.walk_nyx_1,R.drawable.walk_nyx_2,R.drawable.walk_nyx_3)
        Guardian.MILO -> listOf(R.drawable.walk_milo_1,R.drawable.walk_milo_2,R.drawable.walk_milo_3)
        Guardian.NAMI -> listOf(R.drawable.walk_nami_1,R.drawable.walk_nami_2,R.drawable.walk_nami_3)
    }[stage.coerceIn(1,3)-1]

    @Synchronized fun load(resources:Resources, id:Int):ImageBitmap {
        cache.get(id)?.let { return it }
        val bitmap = requireNotNull(BitmapFactory.decodeResource(resources,id,
            BitmapFactory.Options().apply { inScaled=false })).asImageBitmap()
        check(bitmap.width==1920 && bitmap.height==1920)
        cache.put(id,bitmap)
        return bitmap
    }

    fun index(phase:Float,facing:Float,moving:Boolean):Int {
        val angle = acos(abs(facing).coerceIn(0f,1f))
        val view = when { angle<.406f -> 0; angle<.895f -> 1; angle<1.355f -> 2; else -> 3 }
        val f = phase-floor(phase)
        return 25*view + if(moving) (20*f).toInt().coerceIn(0,19) else 20+(5*f).toInt().coerceIn(0,4)
    }
}

@Composable
internal fun TrailGuardian(
    guardian:Guardian, stage:Int, phase:Float, facing:Float, moving:Boolean, modifier:Modifier=Modifier
) {
    val resources=LocalContext.current.resources
    val resource=remember(guardian,stage) { TrailFrames.sheet(guardian,stage) }
    val image by key(resource) {
        produceState<ImageBitmap?>(null,resource) {
            value=withContext(Dispatchers.IO) { TrailFrames.load(resources,resource) }
        }
    }
    val frame=TrailFrames.index(phase,facing,moving)
    val flying=guardian==Guardian.DRAKO || guardian==Guardian.NYX || (guardian==Guardian.NAMI && stage==3)
    Canvas(modifier.semantics { contentDescription="${guardian.title} sul sentiero, forma $stage" }
        .testTag(if(image==null) "trail-loading" else "trail-${guardian.name}-$stage")) {
        val atlas=image ?: return@Canvas
        val w=size.minDimension
        val shadow=if(flying) .31f else .62f
        val floor=Offset(center.x,center.y+w*.326f)
        scale(.84f+.23f*abs(facing),.20f,floor) {
            drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha=shadow),Color.Transparent),floor,w*.33f),w*.33f,floor)
        }
        // At the front view yaw crosses zero before the lead hoof switches sides.
        scale(if(facing<0) -1f else 1f,1f,center) {
            drawImage(atlas,IntOffset((frame%10)*192,(frame/10)*192),IntSize(192,192),
                IntOffset((center.x-w*.5f).roundToInt(),(center.y-w*.5f).roundToInt()),
                IntSize(w.roundToInt(),w.roundToInt()),filterQuality=FilterQuality.Low)
        }
    }
}
