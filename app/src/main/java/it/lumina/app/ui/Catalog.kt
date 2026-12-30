package it.lumina.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.lumina.app.data.*
import it.lumina.domain.*

/** Room emits tables independently. Only expose versions whose parent is present and outside the trash. */
internal fun AppData.visible():AppData {
    val (active,bin)=adventures.partition { it.trashedAt==null }
    val parents=active.mapTo(hashSetOf()) { it.id }
    val available=versions.filter { it.adventureId in parents }
    val ids=available.mapTo(hashSetOf()) { it.id }
    val visibleAttempts=attempts.filter { it.versionId in ids }
    val visibleReviews=if (visibleAttempts.size==attempts.size || reviews.isEmpty()) reviews else {
        val encountered=visibleAttempts.groupBy { it.profileId }.mapValues { (_, rows) ->
            rows.flatMapTo(hashSetOf()) { LuminaJson.decodeFromString<List<String>>(it.concepts) }
        }
        reviews.filter { it.conceptId in encountered[it.profileId].orEmpty() }
    }
    return copy(
        adventures=active, trashed=bin, versions=available,
        assignments=assignments.filter { it.adventureId in parents && it.versionId in ids },
        sessions=sessions.filter { it.versionId in ids },
        progress=progress.filter { it.versionId in ids },
        attempts=visibleAttempts, reviews=visibleReviews
    )
}

data class CatalogEntry(val version:VersionRow,val content:Adventure)
fun AppData.catalog(profileId:String)=assigned(profileId).map { CatalogEntry(it,LuminaJson.decodeFromString<Adventure>(it.content)) }
fun AppData.scoped(profileId:String,adventureIds:Set<String>):AppData {
    val scopedVersions=versions.filter { it.adventureId in adventureIds }
    val ids=scopedVersions.map { it.id }.toSet()
    return copy(
        adventures=adventures.filter { it.id in adventureIds }, versions=scopedVersions, trashed=emptyList(),
        assignments=assignments.filter { it.profileId==profileId && it.adventureId in adventureIds },
        attempts=attempts.filter { it.profileId==profileId && it.versionId in ids },
        progress=progress.filter { it.profileId==profileId && it.versionId in ids },
        sessions=sessions.filter { it.profileId==profileId && it.versionId in ids }
    )
}
@Composable fun CatalogSelector(entries:List<CatalogEntry>,realm:String?,adventureId:String?,onRealm:(String?)->Unit,onAdventure:(String?)->Unit) {
    if(entries.isEmpty()) return
    val realms=entries.map { it.content.subject }.distinct().sorted()
    val adventures=entries.filter { realm==null || it.content.subject==realm }
    Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=4.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        var realmOpen by remember { mutableStateOf(false) }; var adventureOpen by remember { mutableStateOf(false) }
        Box(Modifier.weight(1f)) {
            OutlinedButton(onClick={ realmOpen=true },modifier=Modifier.fillMaxWidth()) { Text("Regno: ${realm ?: "Tutti"}") }
            DropdownMenu(realmOpen,{ realmOpen=false }) {
                DropdownMenuItem(text={ Text("Tutti i Regni") },onClick={ onRealm(null); realmOpen=false })
                realms.forEach { title -> DropdownMenuItem(text={ Text(title) },onClick={ onRealm(title); realmOpen=false }) }
            }
        }
        Box(Modifier.weight(1f)) {
            OutlinedButton(onClick={ adventureOpen=true },modifier=Modifier.fillMaxWidth()) { Text("Avventura: ${entries.find { it.content.id==adventureId }?.content?.title ?: "Tutte"}") }
            DropdownMenu(adventureOpen,{ adventureOpen=false }) {
                DropdownMenuItem(text={ Text("Tutte le Avventure del Regno") },onClick={ onAdventure(null); adventureOpen=false })
                adventures.forEach { entry -> DropdownMenuItem(text={ Text(entry.content.title) },onClick={ onAdventure(entry.content.id); adventureOpen=false }) }
            }
        }
    }
}
