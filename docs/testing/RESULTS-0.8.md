# Verifica 0.8.0-alpha

[Build Android 50655858476](https://github.com/CodingCat92/Lumina/actions/runs/50655858476) · [Codice verificato 0819710](https://github.com/CodingCat92/Lumina/commit/081971040556fcdbe023fa00b211ae7c9ac2d8a1) · [Schermate del collaudo](../screenshots/0.8.0/README.md) · [Risultati della 0.7](RESULTS-0.7.md)

Entrambi i lavori GitHub Actions sono terminati con successo il 20 dicembre 2026.

## Compilazione e test JVM

Sono passati 81 test del dominio e 38 dell’app, senza omissioni. Le prove includono il calcolo dei bonus, le soglie di evoluzione, i premi al primo completamento, gli acquisti, la Forgia e la validazione dell’inventario al ripristino. Android Lint segnala 0 errori e 21 avvisi nelle categorie UseKtx, AndroidGradlePluginVersion, GradleDependency, OldTargetApi e NewerVersionAvailable.

## Prove su tablet emulato

Sono passati tutti e cinque i test strumentali della suite su Pixel C emulato, Android 10 (API 29).

- Il test del Santuario ha aperto il confronto per ogni specie con tre stadi già disponibili. Ha verificato il caricamento dei ritratti, acquisito [le cinque schermate](../screenshots/0.8.0/README.md) e ripristinato la vista singola. Il controllo visivo delle schermate ha confermato tre illustrazioni diverse per specie.
- Il test di navigazione ha esercitato il PIN, l’Officina, la pubblicazione, il percorso, il Santuario, il blocco dell’acquisto con saldo insufficiente, le ricompense, la scelta dell’oggetto, l’equipaggiamento e la Forgia.
- Due prove hanno controllato le preferenze di lettura, le ambientazioni e la resa dei ritratti. Un’altra ha esercitato il catalogo sonoro, l’importazione di audio locale e la riproduzione.

## Aggiornamento e ripristino di fabbrica

Lo [script](../../scripts/device-test.sh) ha installato la versione pubblica 0.7.0-alpha, creato dati di prova, arrestato il processo e installato la 0.8.0-alpha sullo stesso emulatore con `adb install -r`. Sono passate le tre verifiche separate `seedBeforeUpdate`, `verifyAfterUpdate` e `verifyFactoryReset`.

Dopo l’aggiornamento il PIN errato è stato rifiutato, quello corretto ha riaperto l’Officina. Sono stati verificati il profilo, il Custode con il suo nome, l’audio disattivato, i progressi, le ricompense, il diario e la ripresa della sessione con risposta, aiuti e tempo trascorso. La prova di azzeramento è stata eseguita solo sui dati sintetici dell’emulatore. Android interrompe il processo di strumentazione alla cancellazione dei dati. La verifica indipendente successiva ha accertato l’assenza dei dati precedenti e la possibilità di impostare un nuovo PIN.

## Identità dell’APK di prova

- Pacchetto `it.lumina.app`, codice versione 10, Android minimo 8.0 (API 26), destinazione API 36. Il manifest risultante non richiede il permesso INTERNET.
- SHA-256 dell’APK `52fb59ed05fd04ca274db485dabf633442bb524a06b354266ad6b16d7b05ac4b`.
- SHA-256 del certificato stabile verificato con apksigner `674fb00c327c7e7c58d9aee9038cdf9f6cd105b9a0b8160cd8de3fbf67b13071`.
- I cinque trittici presenti nell’APK coincidono byte per byte con le immagini della galleria. Verificati anche il catalogo e le impronte delle 88 tracce Ogg.

## Limiti

La prova ha usato dati predisposti per il confronto delle 15 forme. Resta da verificare un percorso reale fino al livello 25. Gli effetti sono animati su ritratti illustrati, con l’equipaggiamento attivo indicato a parte. Restano da collaudare su tablet fisici le prestazioni durante le animazioni, la compatibilità con TalkBack e la resa sonora. L’emulatore usa le animazioni di sistema disabilitate.
