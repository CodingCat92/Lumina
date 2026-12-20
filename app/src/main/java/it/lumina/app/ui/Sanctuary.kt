package it.lumina.app.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import it.lumina.app.data.ProfileRow
import it.lumina.domain.*
import kotlin.math.*
import kotlinx.coroutines.delay

import android.opengl.GLSurfaceView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*

@Composable internal fun Sanctuary(g:Guardian,stage:Int,vault:Vault,prefs:Preferences,onClose:()->Unit) {
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val audio=LocalLuminaAudio.current
    var error by remember { mutableStateOf(false) }
    val quality=prefs.theatre.quality
    val view=remember { GLSurfaceView(context) }
    val renderer=remember {
        GuardianRenderer(g,stage,vault,prefs.animate,quality) { view.post { error=true } }
    }
    fun tap(i:Int) {
        renderer.react(i)
        view.requestRender()
        audio?.event(if(i==2) SoundEvent.valueOf(g.name) else SoundEvent.SPELL,2)
    }
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Column(Modifier.fillMaxSize().background(Night).safeDrawingPadding().padding(12.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text(Treasury.names[g.ordinal][stage-1]+" · Santuario",color=Gold,style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
                TextButton(onClick=onClose) { Text("Esci dal santuario",color=Gold) }
            }
            if(error) {
                Text("Vista 3D non disponibile su questo dispositivo.",color=Parchment)
                GuardianArt(g,Modifier.weight(1f).fillMaxWidth(),stage)
            } else {
                AndroidView(factory={
                    view.apply {
                        setEGLContextClientVersion(2); setRenderer(renderer)
                        renderMode=GLSurfaceView.RENDERMODE_WHEN_DIRTY
                    }
                },modifier=Modifier.fillMaxWidth().weight(1f).testTag("sanctuary").semantics {
                    contentDescription="Modello tridimensionale di ${g.title}"
                }.pointerInput(Unit) {
                    detectTransformGestures { _,pan,zoom,_ ->
                        renderer.yaw+=pan.x*.35f
                        renderer.pitch=(renderer.pitch+pan.y*.22f).coerceIn(-33f,55f)
                        renderer.zoom=(renderer.zoom*zoom).coerceIn(.62f,2.1f)
                        view.requestRender()
                    }
                }.pointerInput(Unit) {
                    detectTapGestures(onDoubleTap={ tap(2) },onLongPress={ tap(1) },onTap={ tap(if(it.y<size.height*.46f) 1 else 3) })
                })
                DisposableEffect(owner) {
                    val listener=LifecycleEventObserver { _,event ->
                        if(event==Lifecycle.Event.ON_PAUSE) view.onPause()
                        if(event==Lifecycle.Event.ON_RESUME) view.onResume()
                    }
                    owner.lifecycle.addObserver(listener)
                    onDispose { owner.lifecycle.removeObserver(listener);view.onPause() }
                }
                LaunchedEffect(prefs.animate) {
                    while(prefs.animate) {
                        if(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) view.requestRender()
                        delay(if(prefs.theatre.economyMode) 80 else if(quality==3) 20 else 34)
                    }
                }
                Text("Trascina per ruotare. Allarga due dita per avvicinarti. Tocca o premi a lungo per interagire.",color=Parchment)
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("Ruota","Avvicina","Ripristina vista","Accarezza","Balzo","Magia").forEachIndexed { i,name ->
                        if(i<3 || prefs.animate) TextButton(onClick={
                            when(i) {
                                0->renderer.yaw+=45
                                1->renderer.zoom=(renderer.zoom+.15f).coerceAtMost(2.1f)
                                2->{ renderer.zoom=1f;renderer.yaw=32f;renderer.pitch=8f }
                                else->tap(i-2)
                            }
                            view.requestRender()
                        }) { Text(name,color=Gold) }
                    }
                }
            }
        }
    }
}

@Composable internal fun Companion(data:AppData,profile:ProfileRow,vm:LuminaViewModel) {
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
    var page by rememberSaveable(profile.id) { mutableIntStateOf(0) }
    fun choose(action:VaultAction) { vm.action { vm.repository.treasure(profile.id,action) } }
    if(scene) Sanctuary(g,visible,v,p) { scene=false }
    if(ritual>0) Evolution(g,ritual,p) { ritual=0 }
    if(play>=0) {
        Dialog(onDismissRequest={ play=-1 }) {
            Column(Modifier.background(Night,RoundedCornerShape(18.dp)).padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                Text(Treasury.spells[play],color=Gold)
                Box(Modifier.fillMaxWidth().height(290.dp),contentAlignment=Alignment.Center) {
                    GuardianArt(g,Modifier.size(176.dp),visible)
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
                    Text(Treasury.spells[i],style=MaterialTheme.typography.titleLarge)
                    Text("Potere richiesto · $min")
                    if(power>=min) OutlinedButton({ choose(VaultAction.Spell(i));vm.audio.event(SoundEvent.SPELL,2);play=i }) {
                        Text(if(i==v.spell) "Attiva" else "Equipaggia e attiva")
                    }
                }
            }
        }
        return
    }
    GuardianOverview(data,profile) {
        Text("${names[visible-1]} · Potere $power",style=MaterialTheme.typography.titleLarge)
        if(p.theatre.quality>0 && !p.focus) MetalButton({ scene=true }) { Text("Esplora in 3D") }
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
                GuardianArt(g,Modifier.fillMaxHeight(.72f).aspectRatio(.64f).graphicsLayer {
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
