# Database locale

Room, schema versione 1, file privato `lumina.db`. Lo schema SQL completo, indici e foreign key sono esportati in `app/schemas/it.lumina.app.data.LuminaDatabase/1.json`. Nessun fallback distruttivo.

| Tabella | Chiave | Relazioni e politica |
|---|---|---|
| profiles | id | Pseudonimo, Custode, impostazioni JSON |
| adventures | id | Bozza serializzata e stato archiviazione |
| versions | id | adventureId → adventures RESTRICT; UNIQUE(adventureId,number); snapshot immutabile |
| assignments | profileId,adventureId | profile CASCADE; version RESTRICT |
| sessions | id | profile CASCADE; version RESTRICT; cursore, risposta, aiuto, tempo, feedback, reviewKey |
| attempts | id | profile CASCADE; version RESTRICT; session CASCADE; UNIQUE(sessionId,cursor) |
| rewards | profileId,eventKey | profile CASCADE; contabilità append-only di XP e cristalli |
| progress | profileId,versionId,unitId | profile CASCADE; version RESTRICT |
| reviews | profileId,conceptId | profile CASCADE; intervallo e prossima scadenza |
| journal | id | profile CASCADE; titolo, testo, data |
| unlocks | profileId,key | profile CASCADE; data del traguardo |

Gli ID interni di capitoli/tappe/prove/nuclei vivono nei documenti versionati. Il validatore verifica unicità e riferimenti prima della pubblicazione e dell’importazione. Non ci sono ancora tabelle separate per tutte le entità del modello finale; vedere ARCHITECTURE.md e la roadmap.

Eliminare un profilo elimina i suoi dati dipendenti, non quelli altrui né i contenuti. Le versioni pubblicate non sono eliminabili dall’interfaccia attuale. Archiviare la bozza non cancella versioni, assegnazioni o risultati. Una sessione iniziata conserva sempre la versione originale.

## Migrazioni future

Aumentare `@Database(version=...)`, aggiungere una `Migration`, mantenere gli schemi esportati, registrare la migrazione nel builder Hilt. Testare con `MigrationTestHelper` e copie di database senza dati personali. Non usare reset o `fallbackToDestructiveMigration` per aggiornamenti reali. La versione 1 non ha una migrazione precedente da eseguire.

## Aggiornamento 0.1 → 0.2

Lo schema SQL resta 1: missioni e nuove impostazioni sono nel documento serializzato dell’avventura, con lista vuota come default per i dati precedenti. Nessuna tabella viene azzerata. Pubblicazione e assegnazioni sono atomiche; i completamenti compatibili sono copiati sulla nuova versione mantenendo la data originale. Nascondere un percorso elimina solo la relativa assegnazione. Il formato di esportazione dei contenuti passa invece allo schema JSON 2, distinto dalla versione SQL.
