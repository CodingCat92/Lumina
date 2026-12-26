# Verifica di Lumina 0.9.0-alpha

[Build Android 50743718924](https://github.com/CodingCat92/Lumina/actions/runs/50743718924) · [Codice verificato 3cb0585](https://github.com/CodingCat92/Lumina/commit/3cb058588a2a393c9511c5141f7f87e24dccca27) · [Galleria del collaudo](../screenshots/0.9.0/README.md) · [Risultati della 0.8](RESULTS-0.8.md)

## Compilazione e test JVM

Sono passati tutti i 123 test JVM, 81 del dominio e 42 dell’app. I quattro casi di `KnowledgeModelTest` verificano l’isolamento dei profili e delle versioni assegnate, il conteggio degli XP dopo lo spostamento di un’attività, l’accesso al ripasso e l’esclusione delle soluzioni mostrate dalla stima della padronanza. Android Lint segnala 0 errori e 23 avvisi nelle categorie UseKtx, AndroidGradlePluginVersion, GradleDependency, OldTargetApi e NewerVersionAvailable.

## Identità dell’APK di prova

- Pacchetto `it.lumina.app`, codice versione 11, Android minimo 8.0 (API 26), destinazione API 36. Il manifest risultante non richiede il permesso INTERNET.
- SHA-256 dell’APK `988d03c257da9e0ab47c7a36cdbdcd53a469b38aabfdbe4ed44fdef2b5d56146`.
- SHA-256 del certificato stabile verificato con apksigner `674fb00c327c7e7c58d9aee9038cdf9f6cd105b9a0b8160cd8de3fbf67b13071`.
- Le 20 risorse WebP incluse nell’APK coincidono byte per byte con le immagini del progetto e occupano 10 288 230 byte. I ritagli dei 120 oggetti risultano distinti e contengono tutti un’immagine. Il sigillo è trasparente agli angoli. Verificati anche il catalogo e le impronte delle 88 tracce Ogg.

## Prove su tablet emulato

Sono passati tutti i sette test strumentali su Pixel C emulato con Android 10 (API 29). Il [collaudo](../../scripts/device-test.sh) ha usato dati di prova.

- L’Albero della conoscenza mostra i conteggi della prima tappa e del primo frutto. La prova passa dal ramo di Geografia a quello di Italiano, aziona i pulsanti di zoom, torna all’ultima scoperta e seleziona un concetto. Verifica che il comando di ripasso indichi la versione e la tappa attese e che il passaggio al contrasto elevato conservi il concetto selezionato.
- Le prove grafiche controllano la decodifica delle immagini dei 120 oggetti, dei sei forzieri aperti e chiusi, degli incantesimi e delle altre icone. Controllano anche la trasparenza del sigillo, gli sfondi, le preferenze di lettura e il confronto delle 15 forme nel Santuario.
- La prova di navigazione attraversa il primo avvio, la rotazione, il PIN, l’Officina, la pubblicazione, l’importazione di testo, il percorso e le ricompense. Verifica il blocco della spesa con saldo insufficiente, poi l’acquisto, l’equipaggiamento e il potenziamento della corona alla Forgia. La prova audio comprende catalogo, importazione locale e riproduzione.

## Aggiornamento dalla 0.8.0-alpha

Lo script ha installato sull’emulatore la 0.8.0-alpha pubblicata e ha preparato un profilo con una sessione interrotta e un oggetto indossato. Dopo l’arresto del processo ha installato la 0.9.0-alpha con `adb install -r`. Sono passate le verifiche separate `seedBeforeUpdate`, `verifyAfterUpdate` e `verifyFactoryReset`.

Il PIN errato è stato rifiutato, quello corretto ha riaperto l’Officina. Sono stati controllati il profilo, il Custode e il suo nome, l’audio disattivato, i progressi, le ricompense, il prezzo personalizzato, l’inventario, l’oggetto indossato, il diario e la ripresa della sessione con risposta, aiuti e tempo trascorso. La prova verifica che l’acquisto sia registrato una sola volta.

L’azzeramento è stato provato solo sui dati sintetici dell’emulatore. Android interrompe il processo di test durante la cancellazione dei dati. Il messaggio `Process crashed` nella fase `requestFactoryReset` corrisponde a questa interruzione. Una verifica successiva, indipendente, ha accertato l’assenza dei dati precedenti e la possibilità di impostare un nuovo PIN.

## Limiti

Le [schermate](../screenshots/0.9.0/README.md) documentano stati dell’interfaccia. Le animazioni di sistema erano disattivate sull’emulatore. Il collaudo ha usato i pulsanti dell’albero. I gesti a due dita, la fluidità durante le transizioni, la resa sonora e la navigazione con TalkBack richiedono ancora prove su un tablet fisico. Il confronto delle evoluzioni usa livelli predisposti per il test. Il percorso fino al livello 25 resta da provare in una classe.
