# Pacchetti Lumina

Un file `.lumina` è uno ZIP con un solo `manifest.json` UTF-8 ed eventuali immagini. Il manifest contiene `schema: 2` per i percorsi senza immagini oppure `schema: 3` per i percorsi con immagini, `kind: "content"`, `adventure`. Tutti i campi sono serializzati con Kotlinx Serialization (`encodeDefaults=true`, `ignoreUnknownKeys=false`). Lo [schema JSON](schema/lumina-v2.schema.json) descrive la struttura; il validatore Kotlin applica anche i vincoli tra riferimenti e soluzioni.

La gerarchia è `adventure → chapters → units → activities`; ciascun oggetto conserva il proprio ID. I capitoli includono nuclei concettuali. `Activity.options` contiene `id`, `text`, `match`. Nelle scelte le risposte corrette sono ID delle opzioni; negli ordinamenti sono gli ID in sequenza; nelle associazioni sono i valori `match` nell’ordine delle opzioni; nelle risposte brevi sono stringhe equivalenti. Gli aiuti sono ordinati dal livello 1 al 4.

Importare crea una copia indipendente con nuovi ID per avventura, capitoli, tappe, prove, nuclei e missioni, rimappando i collegamenti. Gli ID delle opzioni sono locali alla prova. Non c’è un aggiornamento automatico distruttivo dei percorsi esistenti. Versioni dello schema non riconosciute vengono rifiutate.

Lo schema 2 aggiunge `adventure.missions` (ID, titolo, descrizione, obiettivo, quantità, cristalli, attivazione). Restano importabili i pacchetti schema 1 senza missioni; lo schema 1 con missioni viene rifiutato. Le versioni precedenti dell’app non possono importare il formato 2. Lo schema 1 è conservato nella documentazione.

## Boss facoltativi

I due formati di esportazione possono contenere `encounter` su avventura, capitolo e tappa. L’assenza del campo lascia libero il livello corrispondente. `boss` è un indice stabile da 0 a 11. `turns` a zero comprende tutte le domande, un valore positivo indica quanti quiz finali usare. [Regole e precedenze](ARENA.md). Usare Lumina 0.14 o successiva per aprire i pacchetti che contengono Boss.

## Percorsi illustrati

Lo [schema 3](schema/lumina-v3.schema.json) aggiunge `pictures` ad avventure, capitoli, tappe, attività e concetti. Ogni voce indica il digest SHA-256 `asset`, il titolo, la didascalia, il testo alternativo, la posizione e l’eventuale requisito per il quiz. Le proposte del docente rimangono private. Lo ZIP contiene solo le immagini effettivamente assegnate, con un file WebP per digest nel percorso `images/<digest>` in esadecimale minuscolo. L’archivio locale riutilizza le copie identiche.

Il limite è 24 MiB per lo ZIP e per il contenuto decompresso, 8 MiB per il manifest e 640 KiB per ciascuna immagine ottimizzata. L’app verifica i nomi, le dimensioni, il digest, la corrispondenza dei riferimenti e la leggibilità delle immagini prima del salvataggio. I file inattesi o duplicati causano il rifiuto del pacchetto. Aggiorna il dispositivo di destinazione prima di importare.

## Backup completo `.luminab`

Formato binario: ASCII `LUMINAB1` (8 byte), salt (32 byte), IV GCM (12 byte), ciphertext con tag GCM (128 bit). Il magic è AAD. Il payload UTF-8 è `BackupData` schema 1 con tutte le righe del database. Chiave derivata dalla passphrase con PBKDF2-SHA256/600.000, 256 bit. PIN, verifier e chiavi Keystore non compaiono nel payload.

Il backup comprende anche l’archivio immagini e le proposte delle bozze salvate. Il limite complessivo è 32 MiB. Il ripristino viene eseguito in una transazione. Profili sovrapposti e avventure non-demo in conflitto sono rifiutati; il demo usa un ID di versione stabile, non duplicato. Nessun backup può cambiare il PIN della nuova installazione. Su perdita del file o della passphrase non esiste recovery remoto.
