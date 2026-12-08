# Pacchetti Lumina, schema 2

Un file `.lumina` è uno ZIP contenente un solo `manifest.json` UTF-8. Il manifest contiene `schema: 2`, `kind: "content"`, `adventure`. Tutti i campi sono serializzati con Kotlinx Serialization (`encodeDefaults=true`, `ignoreUnknownKeys=false`). Lo [schema JSON](schema/lumina-v2.schema.json) descrive la struttura; il validatore Kotlin applica anche i vincoli tra riferimenti e soluzioni.

La gerarchia è `adventure → chapters → units → activities`; ciascun oggetto conserva il proprio ID. I capitoli includono nuclei concettuali. `Activity.options` contiene `id`, `text`, `match`. Nelle scelte le risposte corrette sono ID delle opzioni; negli ordinamenti sono gli ID in sequenza; nelle associazioni sono i valori `match` nell’ordine delle opzioni; nelle risposte brevi sono stringhe equivalenti. Gli aiuti sono ordinati dal livello 1 al 4.

Importare crea una copia indipendente con nuovi ID per avventura, capitoli, tappe, prove, nuclei e missioni, rimappando i collegamenti. Gli ID delle opzioni sono locali alla prova. Non c’è un aggiornamento automatico distruttivo dei percorsi esistenti. Versioni dello schema non riconosciute vengono rifiutate.

Limite attuale: nessun allegato multimediale; tutti i file inattesi vengono rifiutati. L’evoluzione con cartella media, MIME whitelist, hash e quota sarà uno schema successivo. Lo schema 2 aggiunge `adventure.missions` (ID, titolo, descrizione, obiettivo, quantità, cristalli, attivazione). Restano importabili i pacchetti schema 1 senza missioni; lo schema 1 con missioni viene rifiutato. Le versioni precedenti dell’app non possono importare il formato 2. Lo schema 1 è conservato nella documentazione.

## Backup completo `.luminab`

Formato binario: ASCII `LUMINAB1` (8 byte), salt (32 byte), IV GCM (12 byte), ciphertext con tag GCM (128 bit). Il magic è AAD. Il payload UTF-8 è `BackupData` schema 1 con tutte le righe del database. Chiave derivata dalla passphrase con PBKDF2-SHA256/600.000, 256 bit. PIN, verifier e chiavi Keystore non compaiono nel payload.

Il ripristino viene eseguito in una transazione. Profili sovrapposti e avventure non-demo in conflitto sono rifiutati; il demo usa un ID di versione stabile, non duplicato. Nessun backup può cambiare il PIN della nuova installazione. Su perdita del file o della passphrase non esiste recovery remoto.
