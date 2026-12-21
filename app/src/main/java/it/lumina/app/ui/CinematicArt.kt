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
import androidx.compose.ui.BiasAlignment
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
import it.lumina.domain.SoundRouting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Atlas regions are decoded off the UI thread, at display resolution, into a bounded cache.
 * No network, sheet-sized bitmap allocations, or persistent changes to teaching content. */
data class ArtRegion(@param:DrawableRes val resource:Int,val columns:Int=1,val rows:Int=1,val index:Int=0)
object ArtLibrary {
    val world=ArtRegion(R.drawable.world_vista)
    val emblem=ArtRegion(R.drawable.sigil)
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
    fun crypt(index:Int)=ArtRegion(R.drawable.crypt,3,3,index.coerceIn(0,8))
    fun artifact(index:Int)=ArtRegion(R.drawable.artifacts,4,4,index.coerceIn(0,15))
}
internal object ArtBitmaps {
    private val cache=object:LruCache<String,Bitmap>(24*1024*1024) {
        override fun sizeOf(key:String,value:Bitmap)=value.allocationByteCount
    }
    // Decode the requested section of our packaged PNG or WebP atlas only.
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
                val rect=if(art.resource==R.drawable.crypt) {
                    val y=intArrayOf(0,389,782,1254)
                    Rect(col*418+3,y[row]+3,(col+1)*418-3,y[row+1]-3)
                } else if(art.resource==R.drawable.tree_gems) {
                    val x=intArrayOf(277,760,1252)[col]
                    val y=if(row==0) 263 else 745
                    Rect(x-205,y-205,x+205,y+205)
                } else if(art.resource in collectionSheets || art.resource==R.drawable.medallions || art.resource==R.drawable.regalia) {
                    // The hand-painted margins vary slightly. Cut inside the clear gap between rows.
                    val icons=art.resource==R.drawable.regalia
                    val xs=if(icons) intArrayOf(0,250,504,749,1000) else intArrayOf(0,251,495,752,1000)
                    val ys=if(icons) intArrayOf(0,248,496,739,1000) else intArrayOf(0,328,when(art.resource) {
                        R.drawable.treasury_2 -> 638
                        R.drawable.treasury_3 -> 654
                        else -> 643
                    },1000)
                    Rect(xs[col]*decoder.width/1000,ys[row]*decoder.height/1000,
                        xs[col+1]*decoder.width/1000,ys[row+1]*decoder.height/1000)
                } else Rect(col*decoder.width/art.columns,row*decoder.height/art.rows,(col+1)*decoder.width/art.columns,(row+1)*decoder.height/art.rows)
                var sample=1
                while(maxOf(rect.width(),rect.height())/(sample*2)>=bucket) sample*=2
                checkNotNull(decoder.decodeRegion(rect,BitmapFactory.Options().apply { inSampleSize=sample; inPreferredConfig=Bitmap.Config.ARGB_8888 }))
            } finally { decoder.recycle() }
        }
        cache.put(key,bitmap) // Never recycle: a displayed Compose image may still reference an evicted entry.
        return bitmap
    }
}
@Composable fun CinematicArt(art:ArtRegion,modifier:Modifier=Modifier,description:String?=null,fit:Boolean=false,
    alignment:Alignment=Alignment.Center,placeholder:Color=if(art==ArtLibrary.emblem) Color.Transparent else Night) {
    val resources=LocalContext.current.resources
    BoxWithConstraints(modifier.background(placeholder).then(if(description==null) Modifier else Modifier.semantics { contentDescription=description })) {
        val density=LocalDensity.current
        val target=with(density) { maxOf(if(maxWidth.value.isFinite()) maxWidth else 512.dp,if(maxHeight.value.isFinite()) maxHeight else 512.dp).roundToPx() }
        val bitmap by key(art,target) {
            produceState<Bitmap?>(null) {
                value=withContext(Dispatchers.IO) { ArtBitmaps.load(resources,art,target) }
            }
        }
        bitmap?.let { Image(it.asImageBitmap(),null,Modifier.fillMaxSize().testTag("art-${art.resource}-${art.index}"),alignment=alignment,contentScale=if(fit) ContentScale.Fit else ContentScale.Crop) }
    }
}
/** Fixed decorative layer. Only the landscape is tinted, never the controls over it. */
internal enum class RealmScene(val art: ArtRegion) {
    ADVENTURE(ArtLibrary.setting("Giardini della conoscenza")),
    FIRST_LIGHT(ArtLibrary.world),
    STUDIO(ArtLibrary.workshop),
    GALLERY(ArtLibrary.setting("Rovine dimenticate")),
    VAULT(ArtLibrary.setting("Montagne dei cristalli")),
    STUDY(ArtLibrary.setting("Biblioteca arcana")),
    WILD(ArtLibrary.setting("Foresta incantata")),
    SKY(ArtLibrary.setting("Isole celesti")),
    JOURNAL(ArtLibrary.journal),
    ATLAS(ArtLibrary.setting("Cittadella delle stelle")),
    WORKSHOP(ArtLibrary.setting("Biblioteca arcana")),
    MENU(ArtLibrary.setting("Cittadella delle stelle"));

    fun veil(dark: Boolean): Brush {
        val tone = if (dark || this == MENU) Night else Parchment
        fun tint(alpha: Float) = tone.copy(alpha = alpha)
        return when (this) {
            // Keep the filters and account controls on a quieter part of the image.
            ADVENTURE, FIRST_LIGHT -> Brush.verticalGradient(
                0f to tint(.91f), .18f to tint(.86f), .42f to tint(.73f), 1f to tint(.69f)
            )
            STUDIO, GALLERY, VAULT, STUDY, WILD, SKY, JOURNAL, ATLAS -> Brush.verticalGradient(
                0f to tint(.94f), .19f to tint(.88f), .75f to tint(if(dark) .72f else .78f), 1f to tint(.85f)
            )
            // The opaque PIN card allows more of the architecture to show around it.
            WORKSHOP -> Brush.verticalGradient(
                0f to tint(.91f), .12f to tint(.86f), .37f to tint(.48f), 1f to tint(.42f)
            )
            MENU -> Brush.verticalGradient(
                0f to tint(.83f), .2f to tint(.78f), .5f to tint(.69f), 1f to tint(.79f)
            )
        }
    }
}

@Composable
internal fun BoxScope.RealmBackdrop(scene: RealmScene) {
    val prefs = LocalLuminaPreferences.current
    if (prefs.highContrast || prefs.focus) return
    val veil = remember(scene, prefs.dark) { scene.veil(prefs.dark) }
    // Frame the observatory in the narrow rail instead of cropping it off the left edge.
    val alignment = if (scene == RealmScene.MENU) BiasAlignment(-.53f, 0f) else Alignment.Center
    CinematicArt(
        scene.art, Modifier.matchParentSize().testTag("backdrop-${scene.name}"),
        alignment = alignment,
        placeholder = if (scene == RealmScene.MENU) Night else MaterialTheme.colorScheme.background
    )
    if (scene != RealmScene.STUDIO) Ambient(when(scene) {
        RealmScene.MENU, RealmScene.ATLAS -> 8
        RealmScene.STUDY, RealmScene.WORKSHOP, RealmScene.JOURNAL -> 1
        RealmScene.SKY -> 3
        RealmScene.VAULT -> 6
        RealmScene.WILD -> 0
        else -> 9
    },Modifier.matchParentSize())
    Spacer(Modifier.matchParentSize().background(veil))
}

@Composable fun GuardianArt(guardian:Guardian,modifier:Modifier=Modifier,stage:Int=1) {
    val shape=RoundedCornerShape(14.dp)
    BoxWithConstraints(modifier.clip(shape).border(1.dp,Brass.copy(alpha=.65f),shape)) {
        // Small square portraits keep the face visible even when the young animal sits low.
        val detail=maxHeight<=110.dp && maxWidth>=maxHeight*.92f
        val face=if(stage==1) .38f else if(stage==2) -.55f else -.88f
        CinematicArt(ArtLibrary.guardian(guardian,stage),Modifier.fillMaxSize(),
            "${guardian.title}, ${guardian.creature}, stadio $stage",fit=!detail,alignment=BiasAlignment(0f,if(detail) face else 0f))
    }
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
        Ambient((0..9).find { ArtLibrary.setting(SoundRouting.settings[it])==art } ?: 8,Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Night.copy(alpha=.94f),Night.copy(alpha=.73f),Night.copy(alpha=.45f)))))
        Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text(title,style=MaterialTheme.typography.headlineMedium,color=Parchment)
            subtitle?.let { Text(it,color=Parchment,style=MaterialTheme.typography.bodyMedium) }
        }
    }
}
