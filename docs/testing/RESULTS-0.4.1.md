# Verifica 0.4.1-alpha — 2026-12-13

La [workflow 49130005268](https://github.com/CodingCat92/Lumina/actions/runs/49130005268), commit dc24990514cac4627889b6d852cf4c44c96d155a, ha superato entrambi i job.

- 57 test domain e 29 test repository: 86 test JVM/Room superati.
- Build APK debug e test Android riuscita; Android Lint superato.
- Certificato stabile SHA-256 confermato: 674fb00c327c7e7c58d9aee9038cdf9f6cd105b9a0b8160cd8de3fbf67b13071.
- Scenario Compose API 29 ampliato: documento JSON non valido produce finestra di errore; documento con nuclei per nome e lettura lunga (frase ripetuta 600 volte) produce finestra di successo, apre anteprima e si salva come bozza.
- Aggiornamento reale dall’APK pubblico 0.3 al versionCode 5: PIN e dati conservati. Ripristino totale e nuova configurazione verificati in un processo distinto. Le tre fasi separate riportano OK (1 test).
- JSON Schema del prompt verificato con Draft202012Validator.check_schema.

## Regressioni sull’importazione

Fixture ridotta che riproduce gli errori strutturali del documento Manzoni: nuclei dichiarati come nomi, nomi aggiuntivi nelle attività, stesso nucleo in capitoli diversi, parentesi Markdown. Verificati collegamenti validi dopo normalizzazione, conservazione di risposte e testo, esportazione/importazione, rifiuto di risposte inesistenti e ID mancanti nel formato canonico. L’esempio incluso nel nuovo prompt viene decodificato e validato senza avvisi.

Non è stato eseguito un confronto automatico dell’intero lungo documento incollato nella conversazione né una revisione storico-letteraria del contenuto. I test non certificano la correttezza didattica dei materiali generati. Nessun test su tablet fisico in questo incremento.

Durante lo sviluppo il nuovo scenario UI era stato inserito due volte: il compilatore ha segnalato una dichiarazione duplicata. Il test è stato corretto e l’intera pipeline finale rieseguita. Le esecuzioni intermedie annullate o fallite non sono dichiarate superate.

Risultati precedenti: RESULTS-0.4.md. Questa rimane una versione alpha.
