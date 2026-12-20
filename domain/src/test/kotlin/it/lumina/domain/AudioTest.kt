package it.lumina.domain

import org.junit.Test
import kotlin.test.*

class AudioTest {
    private val scene=SoundScene(chapterId="chapter",unitId="unit",setting="Biblioteca arcana",guardian=Guardian.NYX)
    @Test fun `old profiles remain silent and settings round trip`() {
        val old=LuminaJson.decodeFromString<Preferences>("{\"dark\":true}")
        assertTrue(old.audio.muted); assertTrue(old.dark)
        val updated=old.copy(audio=AudioPreferences.discreet())
        assertEquals(updated,LuminaJson.decodeFromString<Preferences>(LuminaJson.encodeToString(Preferences.serializer(),updated)))
    }
    @Test fun `specific associations override inherited sounds and explicit silence wins`() {
        var lib=SoundLibrary(bindings=mapOf("global|MUSIC" to listOf("global"),"chapter:chapter|MUSIC" to listOf("chapter"),"unit:unit|MUSIC" to emptyList()))
        assertEquals(emptyList(),SoundRouting.resolve(SoundEvent.MUSIC,scene,lib))
        lib=lib.copy(bindings=lib.bindings-"unit:unit|MUSIC")
        assertEquals(listOf("chapter"),SoundRouting.resolve(SoundEvent.MUSIC,scene,lib))
    }
    @Test fun `study uses a quiet score and unknown environments retain a safe default`() {
        assertEquals(listOf("music_study"),SoundRouting.resolve(SoundEvent.MUSIC,scene.copy(studying=true),SoundLibrary()))
        assertEquals(listOf("ambience_1"),SoundRouting.resolve(SoundEvent.AMBIENCE,scene,SoundLibrary()))
        assertEquals(listOf("ambience_9"),SoundRouting.resolve(SoundEvent.AMBIENCE,scene.copy(setting="Altro"),SoundLibrary()))
    }
    @Test fun `focus mute and pause have priority over volume and voice ducks every bed`() {
        val p=AudioPreferences.cinematic()
        for(c in SoundChannel.entries) {
            assertEquals(0f,SoundRouting.gain(c,p.copy(muted=true),false))
            assertEquals(0f,SoundRouting.gain(c,p,false,paused=true))
            assertEquals(0f,SoundRouting.gain(c,p,true))
        }
        assertEquals(p.effects,SoundRouting.gain(SoundChannel.EFFECT,p.copy(focusEffects=true),true))
        assertEquals(p.music*.15f,SoundRouting.gain(SoundChannel.MUSIC,p,false,speaking=true))
    }
    @Test fun `invalid volume cannot enter the native mixer`() {
        val p=AudioPreferences(false,Float.NaN,2f,-1f,Float.POSITIVE_INFINITY).safe()
        assertEquals(0f,p.music); assertEquals(1f,p.ambience); assertEquals(0f,p.effects); assertEquals(0f,p.voice)
    }
    @Test fun `associations reject missing tracks and category mismatch`() {
        val track=SoundTrack("music","Music",SoundChannel.MUSIC,"music.ogg",30.0)
        assertFailsWith<IllegalArgumentException> { SoundRouting.validate(SoundLibrary(bindings=mapOf("global|CORRECT" to listOf("music"))),listOf(track)) }
        assertFailsWith<IllegalArgumentException> { SoundRouting.validate(SoundLibrary(bindings=mapOf("global|MUSIC" to listOf("missing"))),listOf(track)) }
        SoundRouting.validate(SoundLibrary(bindings=mapOf("global|MUSIC" to listOf("music"))),listOf(track))
    }
    @Test fun `custom tracks cannot escape the private directory`() {
        val track=SoundTrack("custom_"+"a".repeat(64),"test",SoundChannel.MUSIC,"../outside",30.0,license="CC0",imported=true)
        assertFailsWith<IllegalArgumentException> { SoundRouting.validate(SoundLibrary(custom=listOf(track)),emptyList()) }
    }
    @Test fun `each feedback event has three distinct variants`() {
        SoundEvent.entries.filter { it.channel==SoundChannel.EFFECT }.forEach { e ->
            val ids=SoundRouting.resolve(e,scene,SoundLibrary()); assertEquals(3,ids.distinct().size)
        }
    }
}
