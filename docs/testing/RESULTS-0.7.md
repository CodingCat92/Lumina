# Verifica 0.7.0-alpha

[Build Android 50623047981](https://github.com/CodingCat92/Lumina/actions/runs/50623047981) · [Codice verificato 7535d11](https://github.com/CodingCat92/Lumina/commit/7535d11dcbfa1eece6ebe1bb18301f189827865a) · [Risultati 0.6.1-alpha](RESULTS-0.6.1.md)

## Compilazione e test JVM

- 75 test del dominio e 35 dell’app superati, nessun test ignorato. Android Lint riporta 0 errori e 21 avvisi nelle categorie UseKtx, AndroidGradlePluginVersion, GradleDependency, OldTargetApi e NewerVersionAvailable.
- Il primo ciclo di test ha rilevato che il prompt prendeva la lunghezza del testo in costruzione al posto del valore impostato per la lettura. Il codice ora usa esplicitamente il valore del docente. Il test di regressione controlla la frase «circa 3 parole» e il raddoppio del numero di quiz in multiplayer.
- Le prove di Lumina Script 2 coprono gli ambiti parziali, l’indice, i tre formati di quiz, le definizioni dei concetti, la normalizzazione, le soluzioni non valide, la riparazione selettiva, il riconoscimento del JSON precedente e il rifiuto di strutture non supportate.
- Il test del [file Manzoni.txt](../../domain/src/test/resources/Manzoni.txt) usa il lettore e i controlli dell’app. Verifica due tappe, quattro quiz distinti per tappa distribuiti tra due giocatori, quattro aiuti e una spiegazione per ciascun quiz.
- Le prove Room verificano il rifiuto del salvataggio senza autorizzazione, l’annullamento dell’intera operazione in caso di collisione e il rifiuto di una modifica basata su una bozza superata. La versione pubblicata resta invariata.

## Controlli sul pacchetto

- Il certificato stabile verificato con apksigner ha impronta SHA-256 `674fb00c327c7e7c58d9aee9038cdf9f6cd105b9a0b8160cd8de3fbf67b13071`.
- SHA-256 dell’APK di debug `95be1d28faac4165d1382655bca6f7a197f8d57bf1cb4a5d09ac5f6ba9fc2719`.
- Il catalogo sonoro e le impronte delle 79 tracce Ogg nell’APK coincidono con i riferimenti del repository.

## Tablet emulato e aggiornamento

Il 20 dicembre 2026 entrambi i lavori GitHub Actions sono terminati con successo. Sul Pixel C emulato con Android 10 (API 29) sono passati quattro test strumentali. Il percorso Compose di importazione ha mostrato un errore per JSON illeggibile, aperto l’anteprima di un JSON precedente con lettura lunga e salvato la bozza. Con Script 2 ha rilevato una soluzione inesistente, mostrato il centro di validazione e accettato il testo corretto con anteprima e conferma.

È stata installata la 0.6.1-alpha pubblica, poi sostituita con la build con codice versione 9 senza disinstallare. Sono passate le fasi `seedBeforeUpdate`, `verifyAfterUpdate` e `verifyFactoryReset`. Sono stati verificati PIN corretto ed errato, profilo, Custode, audio disattivato, sessione sospesa, risposta, tempo, aiuti, premi, diario e progressi. La cancellazione dei dati termina il processo di strumentazione. Una nuova esecuzione ha verificato l’azzeramento dei dati e la possibilità di impostare un nuovo PIN.

## Limiti del collaudo

Il file Manzoni è stato letto dal test JVM. Su Android il test usa il campo di testo. Il selettore file di sistema, l’interazione con un servizio AI esterno, tutti i passaggi dell’editor di riparazione e l’accessibilità completa richiedono ancora un collaudo manuale. Nessuna prova su tablet fisico in questo ciclo.
