package it.lumina.domain

import org.junit.Test
import kotlin.test.*
import java.time.*
import java.io.ByteArrayOutputStream
import java.util.zip.*
import kotlinx.serialization.encodeToString

class MissionTest {
    @Test fun `progress follows local calendar over daylight saving transition`() {
        val zone=ZoneId.of("Europe/Rome"); val day=LocalDate.of(2026,3,29)
        val mission=MissionDefinition(objective=MissionObjective.ACTIVITIES,target=10)
        val times=listOf("2026-03-28T22:59:00Z","2026-03-28T23:00:00Z","2026-03-29T21:59:00Z","2026-03-29T22:00:00Z")
        val events=times.map { MissionEvent(mission.objective,it,Instant.parse(it).toEpochMilli()) }
        assertEquals(2,MissionEngine.progress(mission,events,day,zone))
    }
    @Test fun `progress deduplicates unit completions carried between versions`() {
        val day=LocalDate.of(2026,12,8); val at=day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val event=MissionEvent(MissionObjective.UNITS,"same-unit",at)
        assertEquals(1,MissionEngine.progress(MissionDefinition(objective=MissionObjective.UNITS,target=3),listOf(event,event),day,ZoneOffset.UTC))
    }
    @Test fun `labels and unit order do not invalidate learning but changed activities do`() {
        val old=Demo.adventure(); val renamed=old.copy(title="Nuovo titolo",subject="Geografia",chapters=old.chapters.map { c -> c.copy(title="Nuovo capitolo",units=c.units.reversed().map { it.copy(title="Tappa rinominata") }) })
        assertEquals(old.units().map { it.id }.toSet(),VersionPolicy.compatibleUnits(old,renamed))
        val changed=renamed.copy(chapters=renamed.chapters.map { c -> c.copy(units=c.units.map { u -> u.copy(activities=u.activities.map { it.copy(prompt="Consegna diversa") }) }) })
        assertTrue(VersionPolicy.compatibleUnits(old,changed).isEmpty())
    }
    @Test fun `mission validation rejects empty titles invalid targets and duplicate ids`() {
        val mission=MissionDefinition(id="same",title="",target=0,crystals=-1)
        val errors=Validator.adventure(Demo.adventure().copy(missions=listOf(mission,mission)))
        assertTrue(errors.any { "titolo" in it }); assertTrue(errors.any { "obiettivo" in it }); assertTrue(errors.any { "duplicati" in it })
    }
    @Test fun `package v2 round trips editable missions and copy remaps their ids`() {
        val a=Demo.adventure().copy(missions=listOf(MissionDefinition(title="Esplora",target=2)))
        assertEquals(a,ContentPackage.read(ContentPackage.write(a)))
        val copy=a.independentCopy(); assertNotEquals(a.missions.single().id,copy.missions.single().id); assertEquals(a.missions.single().title,copy.missions.single().title)
    }
    private fun legacy(manifest:PackageManifest):ByteArray {
        val out=ByteArrayOutputStream(); ZipOutputStream(out).use { it.putNextEntry(ZipEntry("manifest.json")); it.write(LuminaJson.encodeToString(manifest).toByteArray()); it.closeEntry() }; return out.toByteArray()
    }
    @Test fun `legacy v1 content remains readable without injecting missions`() {
        val a=Demo.adventure(); assertEquals(a,ContentPackage.read(legacy(PackageManifest(schema=1,adventure=a))))
    }
    @Test fun `v1 cannot silently carry v2 mission fields`() {
        assertFails { ContentPackage.read(legacy(PackageManifest(schema=1,adventure=Demo.adventure().copy(missions=listOf(MissionDefinition(title="Nuova")))))) }
    }
}
