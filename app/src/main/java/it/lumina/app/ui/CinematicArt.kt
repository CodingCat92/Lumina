package it.lumina.app.ui

import android.graphics.Bitmap
import android.annotation.SuppressLint
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.content.res.Resources
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.lumina.app.R
import it.lumina.domain.Guardian
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Atlas regions are decoded off the UI thread, at display resolution, into a bounded cache.
 * No network, sheet-sized bitmap allocations, or persistent changes to teaching content. */
data class ArtRegion(@param:DrawableRes val resource:Int,val columns:Int=1,val rows:Int=1,val index:Int=0)
object ArtLibrary {
    val world=ArtRegion(R.drawable.world_vista)
    val emblem=ArtRegion(R.drawable.lumina_emblem)
    val settings=listOf("Foresta incantata","Biblioteca arcana","Rovine dimenticate","Isole celesti","Terre di fuoco","Regno sommerso","Montagne dei cristalli","Deserto delle meraviglie","Cittadella delle stelle","Giardini della conoscenza")
    fun setting(name:String):ArtRegion {
        val index=settings.indexOfFirst { it.equals(name.trim(),true) }
        return when(index) {
            in 0..3 -> ArtRegion(R.drawable.realms_one,2,2,index)
            in 4..7 -> ArtRegion(R.drawable.realms_two,2,2,index-4)
            in 8..9 -> ArtRegion(R.drawable.realms_three,2,2,index-8)
            else -> world // Custom teacher names remain intact; no guessed subject mapping.
        }
    }
    val journal=ArtRegion(R.drawable.realms_three,2,2,2)
    val workshop=ArtRegion(R.drawable.realms_three,2,2,3)
    fun guardian(guardian:Guardian,stage:Int)=ArtRegion(when(guardian) {
        Guardian.FENN->R.drawable.guardian_fenn; Guardian.DRAKO->R.drawable.guardian_drako
        Guardian.NYX->R.drawable.guardian_nyx; Guardian.MILO->R.drawable.guardian_milo; Guardian.NAMI->R.drawable.guardian_nami
    },3,1,stage.coerceIn(1,3)-1)
    fun artifact(index:Int)=ArtRegion(R.drawable.artifacts,4,4,index.coerceIn(0,15))
}
internal object ArtBitmaps {
    private val cache=object:LruCache<String,Bitmap>(24*1024*1024) {
        override fun sizeOf(key:String,value:Bitmap)=value.allocationByteCount
    }
    // openRawResource supports original PNG bytes in drawable-nodpi too; all callers use our PNG catalog.
    // The DrawableRes annotation deliberately prevents callers from passing unrelated IDs.
    @SuppressLint("ResourceType")
    @Suppress("DEPRECATION")
    fun load(resources:Resources,art:ArtRegion,target:Int):Bitmap {
        val bucket=when { target<=96->96; target<=256->256; target<=512->512; else->1024 }
        val key="$art:$bucket"
        cache.get(key)?.let { return it }
        val bitmap=resources.openRawResource(art.resource).use { input ->
            val decoder=checkNotNull(BitmapRegionDecoder.newInstance(input,false))
            try {
                val col=art.index%art.columns; val row=art.index/art.columns
                val rect=Rect(col*decoder.width/art.columns,row*decoder.height/art.rows,(col+1)*decoder.width/art.columns,(row+1)*decoder.height/art.rows)
                var sample=1
                while(maxOf(rect.width(),rect.height())/(sample*2)>=bucket) sample*=2
                checkNotNull(decoder.decodeRegion(rect,BitmapFactory.Options().apply { inSampleSize=sample; inPreferredConfig=Bitmap.Config.ARGB_8888 }))
            } finally { decoder.recycle() }
        }
        cache.put(key,bitmap) // Never recycle: a displayed Compose image may still reference an evicted entry.
        return bitmap
    }
}
@Composable fun CinematicArt(art:ArtRegion,modifier:Modifier=Modifier,description:String?=null,fit:Boolean=false) {
    val resources=LocalContext.current.resources
    BoxWithConstraints(modifier.background(Night).then(if(description==null) Modifier else Modifier.semantics { contentDescription=description })) {
        val density=LocalDensity.current
        val target=with(density) { maxOf(if(maxWidth.value.isFinite()) maxWidth else 512.dp,if(maxHeight.value.isFinite()) maxHeight else 512.dp).roundToPx() }
        val bitmap by key(art,target) {
            produceState<Bitmap?>(null) {
                value=withContext(Dispatchers.IO) { ArtBitmaps.load(resources,art,target) }
            }
        }
        bitmap?.let { Image(it.asImageBitmap(),null,Modifier.fillMaxSize().testTag("art-${art.resource}-${art.index}"),contentScale=if(fit) ContentScale.Fit else ContentScale.Crop) }
    }
}
@Composable fun GuardianArt(guardian:Guardian,modifier:Modifier=Modifier,stage:Int=1) {
    CinematicArt(ArtLibrary.guardian(guardian,stage),modifier.clip(RoundedCornerShape(14.dp)).border(1.dp,Brass.copy(alpha=.65f),RoundedCornerShape(14.dp)),"${guardian.title}, ${guardian.creature}, stadio $stage",fit=true)
}
@Composable fun Landscape(modifier:Modifier=Modifier,setting:String?=null) {
    CinematicArt(setting?.let(ArtLibrary::setting) ?: ArtLibrary.world,modifier)
}
@Composable fun Artifact(index:Int,modifier:Modifier=Modifier,description:String?=null) {
    CinematicArt(ArtLibrary.artifact(index),modifier.clip(RoundedCornerShape(8.dp)),description)
}
@Composable fun SceneHeader(title:String,subtitle:String?=null,art:ArtRegion=ArtLibrary.world) {
    val prefs=LocalLuminaPreferences.current
    if(prefs.focus || prefs.highContrast) { SectionTitle(title,subtitle); return }
    Box(Modifier.fillMaxWidth().heightIn(min=156.dp).clip(RoundedCornerShape(16.dp)).border(1.dp,Brass,RoundedCornerShape(16.dp))) {
        CinematicArt(art,Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Night.copy(alpha=.94f),Night.copy(alpha=.73f),Night.copy(alpha=.45f)))))
        Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text(title,style=MaterialTheme.typography.headlineMedium,color=Parchment)
            subtitle?.let { Text(it,color=Parchment,style=MaterialTheme.typography.bodyMedium) }
        }
    }
}
