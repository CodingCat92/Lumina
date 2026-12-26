package it.lumina.app.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import it.lumina.app.data.ProfileRow
import it.lumina.domain.*
import kotlin.math.*

private val realms=listOf(0,6,8,9,5)
private val giftsOfNature=listOf("Braci solari","Fioritura di ametiste","Volta stellata","Foglie d’oro","Danza delle maree")
private val guardianLight=listOf(Color(0xffffb951),Color(0xffd5aaff),Color(0xffffe2a2),Color(0xffe6da76),Color(0xff92faff))
private val legends=listOf(
    listOf("Fra le radici dei pini, una giovane volpe ascolta il bosco.","Le tre code di Fennar indicano strade ancora inesplorate.","La luce delle nove code di Aurelion rischiara il sentiero al tramonto."),
    listOf("Sul picco più alto Drako prova a spiegare le piccole ali.","Drakthor porta con sé le mappe dei valichi di cristallo.","La corona di Vaelthar rifrange la luce di mille ametiste."),
    listOf("Dalla sua roccia Nyx segue il viaggio della luna.","Con l’astrolabio Nythara ritrova la strada nelle notti senza luna.","Le ali di Astralis disegnano nuove costellazioni nel cielo."),
    listOf("Fra le orecchie di Milo spuntano le prime gemme.","Sylvan porta la primavera sulle sue corna di legno vivo.","Sui palchi di Eldoryn fiorisce un’intera foresta dorata."),
    listOf("Nami custodisce la prima goccia di una sorgente.","Neraya segue il fiume con il suo bastone da viaggio.","La coda iridescente di Thalassia solleva le maree.")
)

/** The portrait stays unwarped. Wind, floating crystals and light move on a separate layer. */
@Composable private fun Invocation(g:Guardian,stage:Int,trigger:Int,motion:Boolean) {
    if(trigger==0 || !motion) return
    val time=remember(trigger) { Animatable(0f) }
    LaunchedEffect(trigger) { time.animateTo(1f,tween(2700,easing=LinearEasing)) }
    val color=guardianLight[g.ordinal]
    Canvas(Modifier.fillMaxSize().clipToBounds()) {
        val t=time.value
        if(t>=1f) return@Canvas
        val wave=sin(t*PI.toFloat()).coerceIn(0f,1f)
        val r=size.minDimension
        if(r<=0) return@Canvas
        val glow=Offset(center.x,size.height*(.84f-t*.7f))
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha=.28f*wave), Color.Transparent),glow,r*.65f),r*.65f,glow)
        var last:Offset?=null
        repeat(24+stage*16) { i ->
            val w=(i*.618034f)%1f
            val life=((t-w*.24f)/.76f).coerceIn(0f,1f)
            if(life<=0f || life>=1f) return@repeat
            val a=i*2.39996f+life*3.4f
            val d=(.25f+(i%7)*.036f)*r
            val x=when(g) {
                Guardian.NAMI -> sin(a+life*4f)*d
                Guardian.NYX -> cos(a)*d
                else -> (w-.5f)*r+sin(a)*r*.08f
            }
            val y=if(g==Guardian.NYX) center.y+sin(a)*d*1.72f else size.height*(1f-life)
            val at=Offset(center.x+x,y)
            val c=color.copy(alpha=sin(PI.toFloat()*life).coerceIn(0f,1f))
            val p=r*(.003f+.0017f*(i%6))
            when(g) {
                Guardian.FENN -> {
                    drawLine(c,at,at+Offset(-p,p*4),p,cap=StrokeCap.Round)
                    drawCircle(c,p,at)
                }
                Guardian.DRAKO -> rotate(18f*sin(a),at) {
                    val cut=Path().apply { moveTo(at.x,at.y-p*3);lineTo(at.x+p,at.y);lineTo(at.x,at.y+p*3);lineTo(at.x-p,at.y);close() }
                    drawPath(cut,c)
                    drawLine(Color.White.copy(alpha=c.alpha),at-Offset(0f,p*3),at,p*.38f)
                }
                Guardian.NYX -> {
                    last?.takeIf { (it-at).getDistance()<r*.3f }?.let { drawLine(c.copy(alpha=.32f*c.alpha),it,at,1.dp.toPx()) }
                    drawLine(c,at-Offset(p*2,0f),at+Offset(p*2,0f),p*.45f)
                    drawLine(c,at-Offset(0f,p*3),at+Offset(0f,p*3),p*.45f)
                    drawCircle(c,p,at)
                    last=at
                }
                Guardian.MILO -> rotate(a*85,at) { drawOval(c,at-Offset(p*2,p),Size(p*4,p*2)) }
                Guardian.NAMI -> {
                    drawCircle(c,p*1.5f,at,style=Stroke(p*.35f))
                    drawCircle(c,p*.42f,at-Offset(p*.65f,p*.65f))
                }
            }
        }
    }
}

@Composable internal fun Sanctuary(g:Guardian,stage:Int,reached:Int,vault:Vault,prefs:Preferences,onClose:()->Unit) {
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        SanctuaryGallery(g,stage,reached,vault,prefs,onClose)
    }
}

/** Looking at an unlocked portrait does not change the active skin or progression. */
@Composable internal fun SanctuaryGallery(g:Guardian,stage:Int,reached:Int,vault:Vault,prefs:Preferences,onClose:()->Unit) {
    val audio=LocalLuminaAudio.current
    val names=Treasury.names[g.ordinal]
    var selected by rememberSaveable(g,stage) { mutableIntStateOf(stage) }
    var compare by rememberSaveable(g) { mutableStateOf(false) }
    var stars by rememberSaveable(g) { mutableStateOf(false) }
    if(stars && selected<=reached) ConstellationFigure(g,selected) { stars=false }
    var zoom by remember(g,selected,compare) { mutableFloatStateOf(1f) }
    var pan by remember(g,selected,compare) { mutableStateOf(Offset.Zero) }
    var trigger by remember(g,selected) { mutableIntStateOf(0) }
    val realm=realms[g.ordinal]
    val levels=listOf(1,prefs.economy.evolution,prefs.economy.ancient)
    fun summon() { trigger++; audio?.event(SoundEvent.valueOf(g.name),2) }
    fun resetView() { zoom=1f;pan=Offset.Zero }
    Box(Modifier.fillMaxSize().background(Night).testTag("sanctuary")) {
        if(!prefs.focus && !prefs.highContrast) {
            CinematicArt(ArtLibrary.setting(SoundRouting.settings[realm]),Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Night,Night.copy(alpha=.63f),Night))))
            Ambient(realm,Modifier.matchParentSize())
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=16.dp,vertical=8.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Santuario · "+g.creature,color=Gold,style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
                TextButton(onClick=onClose) { Text("Esci dal santuario",color=Parchment) }
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val panelWidth=minOf(420.dp,maxWidth*.42f)
                val wide=maxWidth>maxHeight && maxWidth>=680.dp
                val art:@Composable (Modifier)->Unit={ mod ->
                    Box(mod,contentAlignment=Alignment.Center) {
                        if(compare) {
                            Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                for(i in 1..reached) Column(Modifier.weight(1f).fillMaxHeight(),horizontalAlignment=Alignment.CenterHorizontally) {
                                    Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
                                        GuardianArt(g,Modifier.aspectRatio(.5f).clickable { selected=i;compare=false },i)
                                    }
                                    Text(names[i-1],color=Gold,style=MaterialTheme.typography.titleMedium)
                                }
                            }
                        } else {
                            Box(Modifier.aspectRatio(.5f).clip(RoundedCornerShape(18.dp))
                                .border(1.dp,Brass,RoundedCornerShape(18.dp))
                                .pointerInput(selected) {
                                    detectTransformGestures { _,drag,scale,_ ->
                                        zoom=(zoom*scale).coerceIn(1f,3.2f)
                                        val edge=Offset(size.width*.5f,size.height*.5f)*(zoom-1f)
                                        pan=Offset((pan.x+drag.x).coerceIn(-edge.x,edge.x),(pan.y+drag.y).coerceIn(-edge.y,edge.y))
                                    }
                                }) {
                                Crossfade(selected,animationSpec=tween(if(prefs.animate) 550 else 0),label="Forma") { form ->
                                    CinematicArt(ArtLibrary.guardian(g,form),Modifier.fillMaxSize().graphicsLayer {
                                        scaleX=zoom;scaleY=zoom;translationX=pan.x;translationY=pan.y
                                    },names[form-1],fit=true)
                                }
                                Invocation(g,selected,trigger,prefs.effects)
                            }
                        }
                    }
                }
                val info:@Composable (Modifier)->Unit={ mod ->
                    Column(mod.verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Text(if(compare) "Le forme sbloccate" else names[selected-1],style=MaterialTheme.typography.headlineLarge,color=Gold)
                        Text(if(compare) "Tocca un ritratto per osservarlo." else legends[g.ordinal][selected-1],color=Parchment)
                        for(i in 1..3) {
                            val unlocked=i<=reached
                            val line=when { !unlocked -> "Dal livello "+levels[i-1]; i==stage -> "Forma attiva"; else -> "Sbloccata" }
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(if(selected==i && !compare) Brass.copy(alpha=.24f) else Night.copy(alpha=.82f))
                                .clickable(enabled=unlocked) { selected=i;compare=false;resetView();audio?.event(SoundEvent.SELECT) }
                                .padding(9.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                if(unlocked) GuardianArt(g,Modifier.width(32.dp).height(64.dp),i)
                                else Artifact(11,Modifier.size(32.dp))
                                Column { Text(names[i-1],color=if(unlocked) Gold else Parchment,style=MaterialTheme.typography.titleMedium);Text(line,color=Parchment) }
                            }
                        }
                        if(reached>1) OutlinedButton({ compare=!compare }) { Text(if(compare) "Ritratto singolo" else "Confronta le forme",color=Gold) }
                        if(!compare) {
                            if(!prefs.focus && !prefs.highContrast) OutlinedButton({ stars=true }) {
                                Text("Costellazione di ${names[selected-1]}",color=Gold)
                            }
                            if(!prefs.focus) Button({ summon() }) { Text(giftsOfNature[g.ordinal]) }
                            if(trigger>0 && !prefs.effects) Text(g.motto,color=Parchment)
                            OutlinedButton({ if(zoom==1f) zoom=1.75f else resetView() }) {
                                Text(if(zoom==1f) "Ingrandisci" else "Ripristina vista",color=Parchment)
                            }
                        }
                        val pieces=vault.worn.map { Treasury.items[it].name }+listOfNotNull(vault.relics[vault.relicKey]?.title)
                        if(pieces.isNotEmpty()) {
                            Text("Equipaggiamento attivo",color=Gold,style=MaterialTheme.typography.titleMedium)
                            Text(pieces.joinToString(" · "),color=Parchment)
                        }
                    }
                }
                if(wide) Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(20.dp,Alignment.CenterHorizontally)) {
                    art(Modifier.weight(1f).fillMaxHeight())
                    info(Modifier.width(panelWidth).fillMaxHeight())
                } else Column(Modifier.fillMaxSize()) {
                    art(Modifier.fillMaxWidth().weight(1.45f))
                    info(Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
    }
}

@Composable internal fun Companion(data:AppData,profile:ProfileRow,vm:LuminaViewModel,latest:Long?=null) {
    val p=LocalLuminaPreferences.current
    val g=Guardian.valueOf(profile.guardian)
    val v=p.vault;val e=p.economy
    val points=data.points(profile.id)
    val level=Progression.level(points.xp).number
    val reached=v.reached(e,level)
    val visible=v.visible(e,level)
    val names=Treasury.names[g.ordinal]
    var scene by remember(profile.id) { mutableStateOf(false) }
    var ritual by remember(profile.id) { mutableIntStateOf(0) }
    var play by remember(profile.id) { mutableIntStateOf(-1) }
    var page by rememberSaveable(profile.id,latest) { mutableIntStateOf(0) }
    fun choose(action:VaultAction) { vm.action { vm.repository.treasure(profile.id,action) } }
    if(scene) Sanctuary(g,visible,reached,v,p) { scene=false }
    if(ritual>0) Evolution(g,ritual,p) { ritual=0 }
    if(play>=0) {
        Dialog(onDismissRequest={ play=-1 }) {
            Column(Modifier.background(Night,RoundedCornerShape(18.dp)).padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                Text(Treasury.spells[play],color=Gold)
                Box(Modifier.fillMaxWidth().height(290.dp),contentAlignment=Alignment.Center) {
                    if(!p.focus && !p.highContrast) CinematicArt(spellArt(play),Modifier.matchParentSize().clip(RoundedCornerShape(16.dp)))
                    GuardianArt(g,Modifier.width(136.dp).height(272.dp),visible)
                    Magic(tones[play%6],play,Modifier.matchParentSize())
                }
                TextButton({ play=-1 }) { Text("Chiudi",color=Gold) }
            }
        }
    }
    val power=points.xp+v.stats(e).sum()
    Ribbon(listOf("Custode","Equipaggiamento","Inventario","Incantesimi","Collezione"),page) { page=it }
    if(page in listOf(1,2,4)) {
        key(page) { Treasures(data,profile,vm,if(page==1) 2 else if(page==2) 1 else 4,embedded=true) }
        return
    }
    if(page==3) {
        LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            item { SceneHeader("Potere del Custode · $power","Scegli una magia da portare nelle Grandi Sfide.",ArtLibrary.setting("Isole celesti")) }
            items(Treasury.spells.size) { i ->
                val min=Treasury.spellPower[i]
                LuminaCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                        if(!p.focus && !p.highContrast) CinematicArt(spellArt(i), Modifier.size(86.dp).clip(RoundedCornerShape(14.dp)))
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            Text(Treasury.spells[i],style=MaterialTheme.typography.titleLarge)
                            Text("Potere richiesto · $min")
                            if(i==v.spell) Text("Incantesimo equipaggiato",style=MaterialTheme.typography.labelLarge)
                        }
                    }
                    if(power>=min) OutlinedButton({ choose(VaultAction.Spell(i));vm.audio.event(SoundEvent.SPELL,2);play=i }) {
                        Text(if(i==v.spell) "Attiva" else "Equipaggia e attiva")
                    }
                }
            }
        }
        return
    }
    GuardianOverview(data,profile,vm,latest) {
        Text("${names[visible-1]} · Potere $power",style=MaterialTheme.typography.titleLarge)
        MetalButton({ scene=true }) { Text("Apri il Santuario") }
        Text("Forme · livelli 1, ${e.evolution} e ${e.ancient}")
        Ribbon(names.take(reached),visible-1) { choose(VaultAction.Skin(it+1)) }
        if(reached>1) {
            TextButton({ choose(VaultAction.Skin(0)) }) { Text("Segui la forma più evoluta") }
            (2..reached).forEach { i ->
                OutlinedButton({ ritual=i;vm.audio.event(SoundEvent.EVOLUTION,2) }) { Text("Rituale · ${names[i-1]}") }
            }
        }
    }
}

@Composable private fun Evolution(g:Guardian,stage:Int,prefs:Preferences,done:()->Unit) {
    val film=prefs.animate && prefs.theatre.films
    val t=remember { Animatable(if(film) 0f else 1f) }
    LaunchedEffect(Unit) { if(film) t.animateTo(1f,tween(if(stage==3) 12000 else 8000,easing=LinearEasing)) }
    val art=when(g) { Guardian.FENN->0;Guardian.DRAKO->6;Guardian.NYX->8;Guardian.MILO->9;Guardian.NAMI->5 }
    Dialog(onDismissRequest=done,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Box(Modifier.fillMaxSize().background(Night),contentAlignment=Alignment.Center) {
            CinematicArt(ArtLibrary.setting(SoundRouting.settings[art]),Modifier.matchParentSize().graphicsLayer { alpha=.6f;scaleX=1+t.value*.13f;scaleY=scaleX })
            Ambient(art,Modifier.matchParentSize())
            for(i in stage-1..stage) key(i) {
                GuardianArt(g,Modifier.fillMaxHeight(.76f).aspectRatio(.5f).graphicsLayer {
                    alpha=if(i==stage) ((t.value-.48f)*6).coerceIn(0f,1f) else ((.54f-t.value)*7).coerceIn(0f,1f)
                },i)
            }
            Magic(tones[g.ordinal],stage*3,Modifier.matchParentSize())
            Canvas(Modifier.matchParentSize()) {
                val k=(1-abs(t.value-.535f)*6).coerceIn(0f,1f)
                drawCircle(Brush.radialGradient(listOf(Parchment.copy(alpha=k),Gold.copy(alpha=k*.8f),Color.Transparent),center,size.maxDimension*.67f),size.maxDimension*.67f)
            }
            Text(Treasury.names[g.ordinal][if(t.value<.52f) stage-2 else stage-1],Modifier.align(Alignment.TopCenter).padding(20.dp).background(Night).padding(12.dp),style=MaterialTheme.typography.headlineLarge,color=Gold)
            Button(done,Modifier.align(Alignment.BottomCenter).padding(16.dp)) { Text(if(t.value<1f) "Salta" else "Torna al Custode") }
        }
    }
}
