package it.lumina.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import it.lumina.app.data.*
import it.lumina.domain.*

/** On a landscape tablet, the combatants remain visible while a long question scrolls. */
@Composable
internal fun ColumnScope.ArenaLayout(active:Boolean, arena:@Composable () -> Unit,
                                     content:@Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val spacing=Arrangement.spacedBy(14.dp)
        if(active && maxWidth>=820.dp) {
            Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(.48f).verticalScroll(rememberScrollState())) { arena() }
                Column(Modifier.weight(.52f).verticalScroll(rememberScrollState()),
                    verticalArrangement=spacing,content=content)
            }
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=spacing) {
                if(active) arena()
                content()
            }
        }
    }
}

/** The animation has no authority over the turn or the navigation buttons. */
@Composable
internal fun BattlePanel(b:DuelState,guardian:Guardian,stage:Int,prefs:Preferences,
                         ended:Boolean,showMove:Boolean,pair:Int=0) {
    val move=when {
        b.won && !showMove -> DuelMove.IDLE
        pair>0 -> DuelMove.STRIKE
        pair<0 -> DuelMove.BLOCK
        !showMove -> DuelMove.IDLE
        else -> when(b.action) {
            ActionKind.READY -> DuelMove.IDLE
            ActionKind.BOSS -> DuelMove.BOSS
            ActionKind.DODGE -> DuelMove.DODGE
            ActionKind.BLOCK -> DuelMove.BLOCK
            ActionKind.STRIKE -> DuelMove.STRIKE
            ActionKind.ULTIMATE -> DuelMove.ULTIMATE
        }
    }
    val animate=prefs.animate && prefs.theatre.films && !prefs.theatre.economyMode
    var playing by rememberSaveable(b.turn,pair,move) { mutableStateOf(animate && move!=DuelMove.IDLE) }
    val boss=b.opponent
    val sound=LocalLuminaAudio.current
    LaunchedEffect(b.turn,move) {
        if(playing && pair==0 && move!=DuelMove.IDLE) sound?.event(if(move==DuelMove.ULTIMATE) SoundEvent.SPELL else SoundEvent.BATTLE,2)
    }
    val cue=when {
        b.won -> "Boss superato! Puoi completare le prove rimaste."
        ended -> "Il Boss si ritira. La tappa resta completata. Puoi tornare a sfidarlo."
        b.life==1 -> "Scudo di luce attivo · puoi continuare in sicurezza."
        !showMove -> if(b.config.ultimates) "Risonanza ${b.charge}/3 · ${ultimateName(guardian,stage)}" else "Rispondi per lanciare la tua magia."
        move==DuelMove.ULTIMATE -> "${ultimateName(guardian,stage)} · ${b.amount} danni"
        move==DuelMove.STRIKE -> "${Treasury.spells.getOrNull(prefs.vault.spell) ?: Treasury.spells.first()} · ${b.amount} danni"
        move==DuelMove.DODGE -> "${boss.attack} · schivata!"
        else -> "${boss.attack} · ${b.amount} danni allo scudo" + if(move==DuelMove.BLOCK) " · parata" else ""
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xff101b2a))) {
        Row(Modifier.fillMaxWidth().padding(12.dp),horizontalArrangement=Arrangement.spacedBy(24.dp)) {
            @Composable fun RowScope.meter(name:String,life:Int,max:Int,tint:Color) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                    Text("$name · $life/$max",style=MaterialTheme.typography.labelLarge,color=Color.White)
                    LinearProgressIndicator(progress={ life.toFloat()/max },modifier=Modifier.fillMaxWidth().height(7.dp),
                        color=tint,trackColor=Color(0xff395065))
                }
            }
            meter(guardian.title,b.life,b.maxLife,Color(0xff71e9c2))
            meter("${boss.name} · Fase ${b.phase}",b.enemy,b.maxEnemy,Color(0xffffb467))
        }
        if(!prefs.focus && !prefs.highContrast && prefs.theatre.quality>0) {
            DuelArena(guardian,stage,b.config.boss,b.phase,boss.realm,if(playing) move else DuelMove.IDLE,b.turn+pair,
                Modifier.fillMaxWidth().heightIn(max=300.dp).aspectRatio(2.6f),
                reducedMotion=!animate,noFlashes=prefs.noFlashes,speed=prefs.battleSpeed,
                onFinished={ playing=false })
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=14.dp)) {
            Text(cue,Modifier.weight(1f).padding(vertical=10.dp).semantics { liveRegion=LiveRegionMode.Polite },
                style=MaterialTheme.typography.bodyMedium,color=Color(0xffffe3a8))
            if(playing && animate) TextButton(onClick={ playing=false }) { Text("Salta animazione",color=Color.White) }
        }
    }
}
