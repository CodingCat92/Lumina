package it.lumina.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import it.lumina.domain.*
import kotlin.math.*

/** A moving reflection on the metal and motes suspended around the exhibit.
 * Rank controls the light, never the number of rewards. The plate stays still. */
@Composable internal fun TreasureLight(rank:Int,modifier:Modifier,collection:Int=0) {
    val prefs=LocalLuminaPreferences.current
    if(!prefs.animate || prefs.theatre.economyMode) return
    val pulse=phase(7600+collection*230)
    val color=tones[rank]
    val count=if(prefs.effects) (rank+1)*prefs.theatre.quality else 0
    Canvas(modifier.clipToBounds()) {
        val t=pulse.value
        val s=size.minDimension
        val h=sin(t*6.283f)
        if(rank>0) {
            val source=center+Offset(s*.4f*cos(t*6.283f),s*.25f*h)
            radiance(source,color,s*.57f,.018f*rank+.015f)
        }
        // One oblique glint per cycle. Keep the centre of the icon readable.
        if(t<.42f) {
            val x=(t/.42f*1.6f-.3f)*size.width
            val b=Brush.linearGradient(listOf(Color.Transparent,Parchment.copy(alpha=.1f),Color.Transparent),
                Offset(x-s*.12f,center.y),Offset(x+s*.12f,center.y+s*.07f))
            drawRect(b,blendMode=BlendMode.Screen)
        }
        repeat(count) { i ->
            val age=(i*.618034f+t*(1+i%2))%1f
            val angle=i*2.4f+age*.9f
            val position=center+Offset(cos(angle),sin(angle))*(s*(.44f-age*.11f))
            val opacity=sin(age*PI.toFloat()).coerceIn(0f,1f)
            val r=s*(.0025f+.001f*(i%3))
            drawCircle(color.copy(alpha=opacity*.88f),r,position)
            if(i%3==0) radiance(position,color,r*5,opacity*.46f)
        }
    }
}

internal fun DrawScope.radiance(position:Offset,color:Color,radius:Float,strength:Float) {
    if(radius<=0 || strength<=0) return
    val base=color.copy(alpha=strength.coerceAtMost(1f))
    drawCircle(Brush.radialGradient(listOf(base,base.copy(alpha=0f)),position,radius),
        radius,position,blendMode=BlendMode.Screen)
}

@Composable internal fun TreasureShowcase(
    item:Treasure,v:Vault,e:Economy,crystals:Int,busy:Boolean,
    onUpgrade:(Int)->Unit,onDismiss:()->Unit
) {
    val prefs=LocalLuminaPreferences.current
    val sound=LocalLuminaAudio.current
    var forge by rememberSaveable(item.id) { mutableStateOf(false) }
    val shape=RoundedCornerShape(18.dp)
    val level=v.owned[item.id]
    Dialog(onDismissRequest=onDismiss,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Box(Modifier.fillMaxSize().testTag("treasure-detail").background(Night)) {
            if(!prefs.focus && !prefs.highContrast) {
                val art=if(forge) forgeArt else ArtLibrary.setting(SoundRouting.settings[item.collection])
                CinematicArt(art,Modifier.matchParentSize())
                Spacer(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
                    Night.copy(alpha=.83f),Night.copy(alpha=.54f),Night.copy(alpha=.88f)
                ))))
                if(forge) ForgeFire(Modifier.matchParentSize()) else Ambient(item.collection,Modifier.matchParentSize())
            }
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text(if(forge) "La Forgia" else SoundRouting.settings[item.collection],
                        style=MaterialTheme.typography.titleLarge,color=Gold,modifier=Modifier.weight(1f))
                    TextButton(onClick=onDismiss) { Text("Chiudi",color=Parchment) }
                }
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val wide=maxWidth>=700.dp && maxHeight>=320.dp && maxWidth>maxHeight
                    val exhibitHeight=(maxHeight*.6f).coerceIn(220.dp,380.dp)
                    val panelWidth=minOf(450.dp,maxWidth*.46f)
                    val panel:@Composable (Modifier)->Unit={ mod ->
                        Column(mod.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                            if(!wide) ZoomExhibit(item,Modifier.fillMaxWidth().height(exhibitHeight))
                            Surface(shape=shape,color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,Brass)) {
                                Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                                    Text(item.name,style=MaterialTheme.typography.headlineMedium)
                                    Text("${Treasury.rarity[item.rank]} · ${Treasury.slots[item.slot]} · ${if(level==null) "Da trovare" else "Livello $level su 5"}",
                                        color=MaterialTheme.colorScheme.secondary)
                                    Text(Treasury.lore[item.collection],style=MaterialTheme.typography.bodyLarge)
                                    Text("Bonus · +${item.bonus(e,level?:1)} ${Treasury.stats[item.stat]}",style=MaterialTheme.typography.titleMedium)
                                    if(forge) {
                                        Text("${crystals.crystalCount()} · ${v.ore.fragmentCount()}")
                                        UpgradeControl(item,v,e,crystals,busy,onUpgrade)
                                        TextButton({ forge=false }) { Text("Torna al confronto") }
                                    } else {
                                        GearComparison(item,v,e)
                                        if(level!=null && e.forging && level<5) {
                                            MetalButton({ forge=true;sound?.event(SoundEvent.OPEN) }) { Text("Apri la Forgia") }
                                        } else if(level==5) Text("Livello massimo")
                                    }
                                }
                            }
                        }
                    }
                    if(wide) Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(24.dp)) {
                        ZoomExhibit(item,Modifier.weight(1f).fillMaxHeight())
                        panel(Modifier.width(panelWidth))
                    } else panel(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable private fun GearComparison(item:Treasure,v:Vault,e:Economy) {
    val worn=item.id in v.worn
    val current=v.worn.map { Treasury.items[it] }.firstOrNull { it.slot==item.slot }?.name
        ?: if(item.slot==5) v.relics[v.relicKey]?.title else null
    val before=v.stats(e)
    // Simulate equipping even a locked exhibit, including set bonuses and displaced relics.
    // All values are immutable. Never dispatch a vault action from the comparison itself.
    val sample=if(item.id in v.owned) v else v.copy(owned=v.owned+(item.id to 1))
    val after=sample.wear(item.id).stats(e)
    HorizontalDivider()
    Text(if(worn) "Se lo rimuovi" else "Se lo indossi",style=MaterialTheme.typography.titleLarge)
    if(!worn) Text(current?.let { "Sostituisce $it" } ?: "Spazio libero · ${Treasury.slots[item.slot]}")
    if(before==after) Text("I bonus totali restano uguali.")
    else {
        Text("Bonus dell’equipaggiamento, inclusi i set")
        Treasury.stats.indices.filter { before[it]!=after[it] }.forEach { i ->
            Text("${Treasury.stats[i]} · ${before[i]} → ${after[i]}",style=MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable private fun ZoomExhibit(item:Treasure,modifier:Modifier) {
    var zoom by remember(item.id) { mutableFloatStateOf(1f) }
    var pan by remember(item.id) { mutableStateOf(Offset.Zero) }
    Column(modifier,horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
            val shape=RoundedCornerShape(18.dp)
            Box(Modifier.aspectRatio(1f).clip(shape).border(1.dp,Brass,shape)
                .pointerInput(item.id) {
                    detectTransformGestures { centroid,drag,scale,_ ->
                        val half=Offset(size.width*.5f,size.height*.5f)
                        val next=(zoom*scale).coerceIn(1f,3.2f)
                        val edge=half*(next-1f)
                        val centre=centroid-half
                        val move=(pan-centre)*(next/zoom)+centre+drag
                        pan=Offset(move.x.coerceIn(-edge.x,edge.x),move.y.coerceIn(-edge.y,edge.y))
                        zoom=next
                    }
                }) {
                CinematicArt(treasureArt(item),Modifier.matchParentSize().graphicsLayer {
                    scaleX=zoom;scaleY=zoom;translationX=pan.x;translationY=pan.y
                },item.name,fit=true)
                if(zoom==1f) TreasureLight(item.rank,Modifier.matchParentSize(),item.collection)
            }
        }
        OutlinedButton({ zoom=if(zoom==1f) 1.8f else 1f;pan=Offset.Zero },border=BorderStroke(1.dp,Brass),
            colors=ButtonDefaults.outlinedButtonColors(containerColor=Night,contentColor=Parchment)) {
            Text(if(zoom==1f) "Ingrandisci" else "Ripristina vista")
        }
    }
}
