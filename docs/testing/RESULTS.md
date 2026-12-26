# Verifica di Lumina 0.10.0-alpha

[Build Android 51954525507](https://github.com/CodingCat92/Lumina/actions/runs/51954525507) · [Codice verificato 5f4c36a](https://github.com/CodingCat92/Lumina/commit/5f4c36a3fc8d35f65ace79fb9cf072b43cd09873) · [Galleria](../screenshots/0.10.0/README.md) · [Risultati della 0.9](RESULTS-0.9.md)

## Quiz e risposte errate

Nel [test delle risposte](../../app/src/androidTest/java/it/lumina/app/AnswerFlowTest.kt) il quiz gira con il ViewModel dell’app, un database Room isolato e una finestra di 560 × 360 dp. La dimensione del testo è al 150%. La prova contiene titoli, domande e spiegazioni lunghi. I controlli sull’azione principale verificano la visibilità senza scorrere fino al pulsante.

| Prova | Risultato osservato |
| --- | --- |
| Scelta singola, poi vero/falso | Prima della scelta la conferma è visibile e disabilitata. Lo studente risponde Roma, riprova con Milano, poi sbaglia la domanda successiva, apre la soluzione e prosegue. Room conserva due errori e una risposta corretta. La tappa risulta completata. |
| Scelta multipla con aiuto | La sola scelta di Bergamo produce il messaggio di approfondimento. Il secondo tentativo con Milano e Bergamo è corretto. Entrambi conservano l’aiuto e il premio di recupero compare una sola volta. |
| Multiplayer | Entrambi sbagliano su domande diverse. La conferma è disponibile a ogni turno e la tappa termina. Nello storico individuale compare soltanto il tentativo del profilo. |
| Vecchio esercizio di ordinamento | Il componente mostra un avviso se un identificativo nell’ordine salvato non corrisponde più alle opzioni. La visualizzazione conserva la risposta originale. |

La conferma ha uno spazio riservato. L’esito e la soluzione richiesta precedono la scena del capitolo. Un nuovo tentativo riparte da una risposta vuota. I salvataggi periodici controllano la sessione e la posizione corrente prima di aggiornare la bozza. Una prova assente nella versione salvata ha un’uscita esplicita. Le pagine lunghe evitano di creare un’unica superficie grafica traslucida durante l’animazione.

Nessuna chiusura dell’app nei casi di quiz provati. Senza il registro del tablet da cui proviene la segnalazione non è possibile attribuire con certezza la chiusura originale a una singola causa. Se ricapita, annotare modello, versione Android, orientamento, tipo di domanda, uso di aiuti e passaggi per riprodurla con un profilo di prova. Evitare di condividere nomi degli alunni, PIN o backup.

## Compilazione e pacchetto

- Sono passati tutti i 127 test JVM, 81 del dominio e 46 dell’app. Android Lint segnala zero errori e 24 avvisi nelle categorie UseKtx, AndroidGradlePluginVersion, GradleDependency, OldTargetApi e NewerVersionAvailable.
- Pacchetto `it.lumina.app`, codice versione 12, Android minimo 8.0 (API 26), destinazione API 36. Il manifest risultante non richiede il permesso INTERNET.
- SHA-256 dell’APK `eab60438fffa75aa4694d1f628dd6e8c3529b929d836e7d1681a38fb0bc5ffb7`.
- SHA-256 del certificato stabile verificato con apksigner `674fb00c327c7e7c58d9aee9038cdf9f6cd105b9a0b8160cd8de3fbf67b13071`.
- Le 37 risorse WebP incluse nell’APK coincidono byte per byte con le immagini del progetto. Anche le impronte delle 88 tracce Ogg e il loro catalogo coincidono con i riferimenti del progetto.

## Android su tablet emulato

Sono passati 14 test strumentali su Pixel C emulato con Android 10 (API 29). Il [collaudo](../../scripts/device-test.sh) utilizza dati di prova.

- Un controllo locale su tutti i 1.500 fotogrammi ha rilevato un margine trasparente di almeno due pixel lungo i bordi di ogni cella e 100 sagome distinte per ciascuna forma. Il test Android del sentiero carica le 15 forme, controlla il passaggio al padiglione e all’ultima porta e verifica coordinate, orientamento e indici di animazione in 501 posizioni lungo il tracciato.
- La prova del cielo seleziona la terza forma di Fenn. Rimuovere il diadema fa passare il potere da 1233 a 1180. La simulazione è annullabile. Il test copre anche il cambio di contrasto e l’accesso all’ultima crescita. I test JVM confrontano i 15 disegni e verificano che i bonus di set lascino invariati i 1105 XP dell’esempio.
- Il Grimorio mostra la nota a margine, consente di sfogliare il libro ed esclude il concetto incontrato soltanto da un altro profilo. Le altre prove attraversano primo avvio, rotazione, blocco docente, editor, importazioni, pubblicazione, mappa, Albero della conoscenza, Tesori, Forgia, Santuario e audio.
- Nella [prima esecuzione](https://github.com/CodingCat92/Lumina/actions/runs/51953216865) un test cercava il titolo di un capitolo ovunque nella mappa. Lo trovava sia nel panorama sia nell’elenco e falliva. Il controllo finale cerca il titolo nella sola intestazione del panorama.

## Aggiornamento dalla 0.9.0-alpha

L’emulatore ha installato la versione 0.9 pubblicata. Dopo aver creato il profilo e salvato una sessione interrotta, lo script ha arrestato il processo e installato la 0.10 tramite `adb install -r`. Sono passate le verifiche indipendenti `seedBeforeUpdate`, `verifyAfterUpdate` e `verifyFactoryReset`.

Il PIN errato è stato rifiutato, quello corretto ha riaperto l’Officina. Sono stati controllati il profilo, il Custode e il suo nome, l’audio disattivato, i progressi, le ricompense, il prezzo personalizzato, l’inventario, l’oggetto indossato, il diario e la ripresa della sessione con risposta, aiuti e tempo trascorso. L’acquisto risulta registrato una sola volta.

L’azzeramento è stato provato esclusivamente sui dati sintetici dell’emulatore. Android interrompe il processo di test durante la cancellazione dei dati. Il messaggio `Process crashed` nella fase `requestFactoryReset` corrisponde a questa interruzione intenzionale. La verifica successiva ha accertato l’assenza dei dati precedenti e la possibilità di impostare un nuovo PIN.

## Limiti del collaudo

L’emulatore aveva le animazioni di sistema disattivate. Il test controlla la resa di singoli fotogrammi. La fluidità, il consumo di memoria su tablet meno potenti, l’audio e TalkBack richiedono prove su dispositivi fisici. Il confronto delle evoluzioni utilizza livelli predisposti per il test. La [matrice dei requisiti](../REQUIREMENTS.md) elenca le funzioni parziali e quelle ancora da realizzare.
