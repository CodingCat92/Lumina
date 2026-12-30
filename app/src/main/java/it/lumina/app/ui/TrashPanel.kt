package it.lumina.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.lumina.app.data.AdventureRow
import it.lumina.domain.Adventure
import it.lumina.domain.LuminaJson
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val deletionDate = DateTimeFormatter.ofPattern("d MMMM yyyy · HH:mm", Locale.ITALIAN)
private val AdventureRow.displayTitle get() = title.ifBlank { "Avventura da nominare" }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrashPanel(
    trashed: List<AdventureRow>,
    vm: LuminaViewModel,
    busy: Boolean,
    onCourses: () -> Unit
) {
    val rows = remember(trashed) { trashed.sortedByDescending { it.trashedAt } }
    LazyColumn(Modifier.fillMaxSize().testTag("trash-list"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            SceneHeader(
                "Avventure nel cestino",
                "Le avventure restano qui finché non le ripristini o le elimini definitivamente.",
                ArtLibrary.setting("Biblioteca arcana")
            )
        }
        if (rows.isEmpty()) item {
            LuminaCard(Modifier.fillMaxWidth()) {
                Text("Il cestino è vuoto", style = MaterialTheme.typography.titleLarge)
                Text("In Percorsi scegli «Sposta nel cestino» accanto all’avventura da rimuovere. Puoi farlo anche per le avventure archiviate.")
                OutlinedButton(onClick = onCourses) { Text("Torna ai percorsi") }
            }
        }
        items(rows, key = { it.id }) { row ->
            // The subject lives in the draft. Decode only visible rows, off the UI thread.
            val subject by produceState("", row.draft) {
                value = withContext(Dispatchers.Default) {
                    try {
                        LuminaJson.decodeFromString<Adventure>(row.draft).subject
                    } catch (_: IllegalArgumentException) {
                        // An unreadable draft must still be removable by the teacher.
                        ""
                    }
                }
            }
            LuminaCard(Modifier.fillMaxWidth().testTag("trash-row-${row.id}")) {
                if (subject.isNotBlank()) Text(subject, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text(row.displayTitle, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                row.trashedAt?.let { time ->
                    val date = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).format(deletionDate)
                    Text("Nel cestino dal $date", style = MaterialTheme.typography.bodyMedium)
                }
                Text(if (row.archived) "Al ripristino resterà archiviata." else "Al ripristino tornerà in Percorsi.")
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TrashButton(TrashOperation.RESTORE, row, vm, busy)
                    TrashButton(TrashOperation.DELETE, row, vm, busy)
                }
            }
        }
    }
}

internal enum class TrashOperation(val tag: String, val label: String, val title: String) {
    MOVE("move", "Sposta nel cestino", "Spostare nel cestino?"),
    RESTORE("restore", "Ripristina", "Ripristinare l’avventura?"),
    DELETE("delete", "Elimina definitivamente", "Eliminare per sempre?")
}

@Composable
internal fun TrashButton(operation: TrashOperation, row: AdventureRow, vm: LuminaViewModel, busy: Boolean) {
    var confirming by remember(operation, row.id, row.trashedAt) { mutableStateOf(false) }
    val color = if (operation == TrashOperation.DELETE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val icon = when (operation) {
        TrashOperation.MOVE -> Icons.Default.DeleteOutline
        TrashOperation.RESTORE -> Icons.Default.RestoreFromTrash
        TrashOperation.DELETE -> Icons.Default.DeleteForever
    }
    TextButton(
        onClick = { confirming = true },
        modifier = Modifier.testTag("trash-${operation.tag}-${row.id}"),
        enabled = !busy,
        colors = ButtonDefaults.textButtonColors(contentColor = color)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(operation.label)
    }
    if (!confirming) return

    val explanation = when (operation) {
        TrashOperation.MOVE ->
            "L’avventura scomparirà da Percorsi e dalle schermate degli alunni. Nel Cestino potrai ripristinarla con le sue versioni, assegnazioni e progressi."
        TrashOperation.RESTORE ->
            (if (row.archived) "L’avventura tornerà in Percorsi come archiviata." else "L’avventura tornerà in Percorsi.") +
                " Gli alunni a cui era assegnata potranno riprendere da dove si erano fermati."
        TrashOperation.DELETE ->
            "Questa operazione è irreversibile. Eliminerai la bozza e tutte le versioni. Per ogni profilo verranno cancellati anche assegnazioni, sessioni, partite, risposte, ripassi e progressi di questa avventura.\n\nGli XP e i cristalli già ottenuti restano. Se vuoi conservare una copia, annulla ed esporta un backup da Trasferimenti."
    }
    ManuscriptDialog(
        onDismissRequest = { confirming = false },
        title = { Text(operation.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(row.displayTitle, style = MaterialTheme.typography.titleMedium)
                Text(explanation)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                modifier = Modifier.testTag("trash-confirm-${operation.tag}"),
                colors = ButtonDefaults.textButtonColors(contentColor = color),
                onClick = {
                    confirming = false
                    vm.action {
                        when (operation) {
                            TrashOperation.MOVE -> vm.repository.moveToTrash(row.id)
                            TrashOperation.RESTORE -> vm.repository.restoreFromTrash(row.id)
                            TrashOperation.DELETE -> vm.repository.deleteCourse(row.id)
                        }
                    }
                }
            ) { Text(operation.label) }
        },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text("Annulla") } }
    )
}
