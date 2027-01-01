# Verifica di Lumina 0.13.1-alpha

[Codice Android 895e9c6](https://github.com/CodingCat92/Lumina/commit/895e9c6398b97aeee4a1e6ee5016f3e5df98985a) · [GitHub Actions](https://github.com/CodingCat92/Lumina/actions/runs/53115115125) · [Verifiche della 0.13.0](RESULTS-0.13.0.md)

## Caso di prova

Il report sul Sistema Solare descrive una risposta con le chiusure visibili in chat e un messaggio di chiusura mancante nell’app. Il lettore precedente riconosceva il primo marcatore a inizio riga. Se le ultime tre righe erano unite, attribuiva le altre due chiusure al testo del primo marcatore.

Gli allegati disponibili erano il report e la patch. I due file didattici originali e il contenuto effettivo degli appunti sul dispositivo non erano disponibili. La riproduzione usa dati sintetici con la struttura del report. La causa dei due episodi sul tablet resta da confermare.

## Verifiche locali

- La patch è stata applicata sul ramo `fix/chiusure-guidate` a partire da `3e25922`. Prima delle estensioni, `./gradlew :domain:test` ha superato 121 test.
- [AdventurePlanTest](../../domain/src/test/kotlin/it/lumina/domain/AdventurePlanTest.kt) verifica le chiusure unite con e senza spazi, i separatori Unicode, le righe finali dell’anteprima e i messaggi per testo su una riga, duplicati e interruzioni. Verifica anche titolo, tipologie di domanda, abbinamento per due giocatori e mancato avanzamento.
- [SolarSystemImportTest](../../domain/src/test/kotlin/it/lumina/domain/SolarSystemImportTest.kt) sviluppa due capitoli con una tappa ciascuno. Ogni tappa ha 1 lettura, 20 quiz, 20 soluzioni e 80 aiuti. Le risposte errate lasciano invariato il progetto serializzato.
- [AdventureWorkTest](../../app/src/test/java/it/lumina/app/AdventureWorkTest.kt) verifica che una risposta errata, un testo cambiato dopo l’anteprima, una sessione docente scaduta o una seconda conferma non possano aggiornare il progetto. Il file viene scritto soltanto dopo una conferma valida.
- Il comando `python3 -B -W error -m unittest discover -s bridge` ha superato 17 test senza chiamare servizi esterni.

### Prova combinatoria

Una prova locale indipendente ha generato una tappa sintetica con 20 quiz. Nei due intervalli fra le tre chiusure sono stati combinati 18 separatori, compresi stringa vuota, spazio, tabulazione, LF, CR, CRLF, VT, FF, NEL, spazi unificatori, caratteri a larghezza zero, separatori Unicode di riga e paragrafo e una sequenza mista.

- 324 varianti valide accettate con 20 quiz, 80 aiuti e tre chiusure riconosciute.
- 1.296 varianti respinte. Per ciascuna coppia di separatori la prova ha omesso il marcatore finale, invertito le ultime due chiusure, aggiunto il suffisso `_ALTRO` e duplicato `@FINE_LUMINA`, in quattro risposte distinte.

## Compilazione Android

In locale e su GitHub Actions sono passati 125 test del dominio e 68 test JVM dell’app, senza errori o test saltati. Compilato anche l’APK di strumentazione Android. Android Lint ha segnalato 0 errori e 24 avvisi riguardanti le dipendenze, il target e l’uso di KTX.

Verificati i digest degli artefatti scaricati e il [certificato di distribuzione](../SIGNING-CERTIFICATE.txt) con `apksigner`. Il pacchetto `it.lumina.app` ha versione 0.13.1-alpha, codice 16, SDK minimo 26 e target 36. SHA-256 dell’APK di debug `0d42fb0dafcf93035cc2e64a6d3fc6fe14c6af21368e07e3b029d8e40b7bcf0d`.

## Prove su emulatore Android

Nella [prima esecuzione](https://github.com/CodingCat92/Lumina/actions/runs/53114056154) sono passati 15 test su 16. Il test di interfaccia chiedeva di scorrere fino a un pulsante fisso nella finestra di anteprima dell’indice. Compose ha segnalato che il pulsante era esterno all’area scorrevole. Abbiamo corretto il test affinché verifichi la visibilità e prema direttamente i comandi fissi.

[GuidedImportTest](../../app/src/androidTest/java/it/lumina/app/GuidedImportTest.kt) ha elaborato due tappe da venti quiz con chiusure unite. La prima arriva come stringa e la seconda passa attraverso un TXT UTF-8 letto dal componente dell’Officina. Il test verifica gli errori per aiuto mancante, doppia chiusura, tappa appiattita e interruzione, la conservazione del testo, la rilettura delle tappe dopo il salvataggio e il rifiuto di una seconda conferma.

Nella [seconda esecuzione](https://github.com/CodingCat92/Lumina/actions/runs/53115115125/job/164477520046) sull’emulatore Pixel C con Android 10, API 29, x86_64, sono passati tutti i 16 test, senza esclusioni. L’APK dell’app delle due esecuzioni è identico byte per byte.

[OnboardingTest](../../app/src/androidTest/java/it/lumina/app/OnboardingTest.kt) ha immesso una risposta troncata, controllato l’errore e ritrovato il testo originale nell’editor. Ha poi eseguito l’azione Incolla dagli appunti Android con chiusure unite, verificato i conteggi e le tre righe normalizzate nella [finestra di anteprima](../screenshots/0.13.1/app-anteprima-tappa.webp), annullato e confermato dopo un secondo controllo. Per la tappa successiva ha fornito al gestore dei trasferimenti l’URI di un TXT locale in UTF-8, con separatori Unicode e spazi invisibili. Ha verificato il passaggio dalla finestra del testo ricevuto alla stessa anteprima e completato il progetto.

### Aggiornamento

Lo [script di collaudo](../../scripts/device-test.sh) ha installato la versione 0.13.0-alpha pubblicata e sostituito il pacchetto con la 0.13.1-alpha usando `adb install -r`. Sono passate le verifiche di preparazione, persistenza dopo aggiornamento e stato dopo azzeramento di [UpgradePersistenceTest](../../app/src/androidTest/java/it/lumina/app/UpgradePersistenceTest.kt). Tra i dati verificati ci sono PIN, profilo, Custode, diario, progressi, sessione sospesa e inventario.

La richiesta separata di azzeramento intenzionale termina l’app tramite Android. L’instrumentation riporta `Process crashed` per quella chiamata. La prova indipendente successiva ha verificato l’assenza dei dati precedenti e la configurazione di un nuovo PIN.

### Limiti

L’emulatore ha usato risposte sintetiche. La prova di incolla utilizza gli appunti Android. La prova del TXT simula il risultato del selettore di documenti ed esegue il codice reale di lettura e verifica. Restano da verificare su un tablet fisico il passaggio dall’app ChatGPT, la selezione del documento con i diversi gestori di file e il contenuto effettivo delle due risposte segnalate.
