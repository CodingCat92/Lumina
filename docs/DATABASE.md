# Database locale

Room, schema versione 4, file privato `lumina.db`. Lo schema SQL completo, indici e foreign key sono esportati in `app/schemas/it.lumina.app.data.LuminaDatabase/4.json`. Nessun fallback distruttivo.

| Tabella | Chiave | Relazioni e politica |
|---|---|---|
| pictures | id | Immagine WebP ottimizzata, codificata in Base64, titolo e impronta SHA-256 come chiave |
| profiles | id | Pseudonimo, Custode, impostazioni JSON |
| adventures | id | Bozza serializzata, stato di archiviazione e data di rimozione facoltativa |
| versions | id | adventureId → adventures RESTRICT; UNIQUE(adventureId,number); snapshot immutabile |
| assignments | profileId,adventureId | profile CASCADE; version RESTRICT |
| sessions | id | profile CASCADE; version RESTRICT; cursore, risposta, aiuto, tempo, feedback, reviewKey |
| games | id | profile CASCADE, UNIQUE(profileId), stato della partita locale |
| attempts | id | profile CASCADE; version RESTRICT; session CASCADE; indice non univoco (sessionId,cursor) |
| rewards | profileId,eventKey | profile CASCADE; contabilità append-only di XP e cristalli |
| progress | profileId,versionId,unitId | profile CASCADE; version RESTRICT |
| reviews | profileId,conceptId | profile CASCADE; intervallo e prossima scadenza |
| journal | id | profile CASCADE; titolo, testo, data |
| unlocks | profileId,key | profile CASCADE; data del traguardo |

Gli ID interni di capitoli/tappe/prove/nuclei vivono nei documenti versionati. Il validatore verifica unicità e riferimenti prima della pubblicazione e dell’importazione. Non ci sono ancora tabelle separate per tutte le entità del modello finale; vedere ARCHITECTURE.md e la roadmap.

## Arena e immagini dalla versione 0.14

La migrazione SQL `MIGRATION_3_4` crea `pictures` e aggiunge a `sessions` la colonna facoltativa `duel`. La colonna resta nulla per sessioni precedenti, ripassi e tappe libere. Il JSON del duello contiene la configurazione, i valori iniziali del Custode, il turno, la carica e i punti vita residui. La transazione della risposta registra anche l’esito dello scontro. La chiave premio `victory:<tappa>:<boss>` impedisce doppie erogazioni. Le chiavi `boss:<indice>` e `win:<indice>` in `unlocks` registrano gli incontri del profilo.

Le crepe dello scudo derivano dai tentativi ordinati per profilo, versione e tappa. Le sessioni di recupero hanno chiave `heal:<tappa>`. Il gruppo di quiz viene selezionato al momento dell’avvio. Il progetto mantiene in locale le proposte di immagini. I documenti pubblicati includono soltanto i riferimenti alle immagini assegnate. L’archivio immagini è condiviso dall’installazione e rientra nel backup cifrato. Il pacchetto di corso con immagini usa lo schema 3.

## Cestino dalla versione 0.12

La migrazione SQL `MIGRATION_2_3` aggiunge `adventures.trashedAt`, un intero facoltativo con l’istante di rimozione in millisecondi dall’epoca Unix. Il valore iniziale `NULL` conserva la disponibilità delle avventure esistenti. Il campo `archived` resta indipendente. Il backup cifrato include la data anche per i percorsi rimossi. I backup precedenti vengono letti usando il valore predefinito `NULL`.

- Lo spostamento e il ripristino aggiornano la data solo se la riga è nello stato previsto. Il catalogo applica il filtro prima di esporre versioni, assegnazioni, tentativi e sessioni. Anche l’accesso attraverso gli ID delle vecchie sessioni viene ricontrollato dal repository.
- L’eliminazione definitiva è consentita soltanto per un’avventura già nel Cestino. Una transazione Room rimuove le partite collegate, le sessioni e i tentativi dipendenti, i progressi, le scadenze dei concetti esclusivi, le assegnazioni, le versioni e infine l’avventura. L’autorizzazione docente viene ricontrollata prima della conclusione della transazione.
- Gli altri percorsi, il registro dei premi, i traguardi, l’inventario e il diario rimangono associati ai profili. L’eliminazione di un profilo resta un’operazione distinta.
- Il formato dei pacchetti didattici `.lumina` conserva lo schema JSON 2. Il formato del backup cifrato mantiene il proprio identificativo di schema 1. I backup prodotti dalla 0.12 vanno ripristinati su una versione compatibile con il nuovo campo.

## Tesori 0.8

Nella versione 0.8, in `profiles.settings`, le preferenze serializzate includono `economy` per le regole del docente, `vault` per inventario, frammenti, aperture regalo, reliquie e selezioni, e `theatre` per gli effetti. I profili precedenti ricevono valori predefiniti alla lettura. Il documento dell’avventura può includere `relic`. La reliquia ottenuta viene copiata nel profilo e identificata dall’ID dell’avventura.

La stessa transazione Room aggiorna l’inventario e inserisce in `rewards` il movimento in cristalli. Un acquisto ha importo negativo o zero. La chiave composta impedisce un secondo addebito. Il backup cifrato conserva profili e movimenti. Prima di importare, il ripristino verifica le soglie economiche, le forme, i livelli di Forgia, gli oggetti posseduti, l’unicità degli spazi e i riferimenti alle reliquie. Se un controllo fallisce, l’operazione si interrompe prima di scrivere dati. Il reset del percorso conserva i premi, quello del profilo ne svuota l’inventario e il registro. Vedi [punteggi e ricompense](REWARDS.md).

## Migrazioni future

Aumentare `@Database(version=...)`, aggiungere una `Migration`, mantenere gli schemi esportati, registrare la migrazione nel builder Hilt. Testare con `MigrationTestHelper` e copie di database senza dati personali. Non usare reset o `fallbackToDestructiveMigration` per aggiornamenti reali. La migrazione SQL `MIGRATION_1_2` aggiunge `games` e rende non univoco l’indice dei tentativi per conservare le ripetizioni.

## Aggiornamento 0.1 → 0.2

Lo schema SQL resta 1: missioni e nuove impostazioni sono nel documento serializzato dell’avventura, con lista vuota come default per i dati precedenti. Nessuna tabella viene azzerata. Pubblicazione e assegnazioni sono atomiche; i completamenti compatibili sono copiati sulla nuova versione mantenendo la data originale. Nascondere un percorso elimina solo la relativa assegnazione. Il formato di esportazione dei contenuti passa invece allo schema JSON 2, distinto dalla versione SQL.

## Progetti lunghi dalla 0.11

Il DAO restituisce JSON ordinario al resto dell’app. Per le righe grandi, da 800.000 byte o se il titolo riduce lo spazio disponibile, `CourseText.kt` memorizza il contenuto di `adventures.draft` e `versions.content` in GZIP e Base64 con prefisso `lumina-gzip-1:`. La lettura accetta anche il JSON delle versioni precedenti. Il limite di sicurezza della riga è 1.800.000 byte e l’espansione è limitata a 16 MiB. Il formato di scambio dei contenuti rimane invariato con limite di 8 MiB per il manifest del pacchetto. Evita di tornare a una versione precedente dopo aver salvato un corso compresso.

Il progetto ChatGPT non ancora salvato come bozza risiede nel file interno `noBackupFilesDir/authoring-v1.json`. Include le istruzioni, il piano, il numero di tappe completate e l’ID di richiesta per la ripresa. Ogni aggiornamento usa `AtomicFile`. La configurazione del collegamento rimane separata. Il backup dell’Officina include le bozze salvate, escludendo questo progetto di lavoro e la configurazione del servizio.
