# Verifica di Lumina 0.12.0-alpha

[Codice verificato 1b75148](https://github.com/CodingCat92/Lumina/commit/1b751480520088b1c738cff2284a8a10cd951837) · [Controlli Android](https://github.com/CodingCat92/Lumina/actions/runs/52972313199) · [Risultati della 0.11](RESULTS-0.11.md)

## Compilazione e verifiche

| Controllo | Esito |
|---|---|
| Dominio Kotlin | 106 test superati, nessuno saltato |
| App, JVM e Robolectric | 66 test superati, nessuno saltato |
| Emulatore Pixel C, Android 10 API 29, x86_64 | 15 test superati, nessuno saltato |
| Aggiornamento dalla 0.11.0-alpha pubblicata | Preparazione, controllo dei dati aggiornati e verifica dopo azzeramento superati |
| Servizio Python | 17 test superati senza rete esterna |
| Schemi Room e SQLite | Migrazioni 1 → 2 → 3 e 2 → 3 verificate su database sintetici |
| Android Lint | 0 errori e 24 avvisi riguardanti versioni, API target e uso di KTX |
| APK di debug | Firma di distribuzione verificata, versione 14, Android 8 o successivo, target 36 |

I risultati della tabella provengono dai report di GitHub Actions e dal controllo SQLite locale. Durante il lavoro sul Cestino il primo tentativo locale con Robolectric si è interrotto per spazio temporaneo insufficiente. Dopo lo spostamento dei file temporanei anche il computer di sviluppo ha completato i 106 test del dominio, i 66 test dell’app, i 17 test Python e la compilazione dell’APK per i test Android.

Confrontati i digest degli artefatti di compilazione con quelli di GitHub. `apksigner` ha verificato il [certificato di distribuzione](../SIGNING-CERTIFICATE.txt), `aapt` il pacchetto `it.lumina.app` e la versione. Verificati 37 WebP, 88 Ogg e il catalogo nell’APK. SHA-256 dell’APK `5459c9a28d4579606aa6323f27a72e1bf629e5c3835a005e8a46341064177f15`.

## JSON rigoroso

- [DidacticFileTest](../../app/src/test/java/it/lumina/app/DidacticFileTest.kt) ha letto un file JSON UTF-8 con BOM, verificato che il salvataggio richieda l’Officina aperta, riletto la bozza da Room e pubblicato la prima versione in un passaggio separato. Ha controllato l’invalidazione dell’anteprima al cambio di testo o opzioni e il rifiuto di byte UTF-8 errati, testi vuoti, caratteri NUL e file oltre il limite.
- Il [documento su Manzoni](../../domain/src/test/resources/Manzoni.json) è stato letto dal codice Kotlin. Sono stati riconosciuti un capitolo, tre tappe, sei letture, quindici quiz con soluzioni e sessanta aiuti. Nessun errore o avviso.
- Un controllo separato con il validatore Python `Draft202012Validator` ha verificato gli schemi per Regno, Avventura, Capitolo, Tappa, Letture, Quiz e Indice. Per ogni ambito abbiamo confrontato lo schema generato con quello nel prompt, accettato un esempio conforme e rifiutato proprietà estranee, ambito errato e formato nullo o sconosciuto. Il [file di riferimento](../schema/lumina-didattica-1.schema.json) coincide con lo schema predefinito.
- Un documento sintetico da 639.027 caratteri, costruito replicando il capitolo su Manzoni, ha prodotto sul computer una sola avventura di 40 capitoli, 120 tappe, 240 letture, 600 quiz e 2.400 aiuti. Dopo la rimozione dell’ultima soluzione, la verifica si è fermata con l’indicazione `$.avventure[0].capitoli[39].tappe[2].quiz[4].soluzioni`. Questa è una prova del lettore Kotlin. Non misura il tempo di risposta di un modello esterno né le prestazioni del tablet.
- La prima esecuzione GitHub del nuovo protocollo si è fermata durante la compilazione di una classe di test. Abbiamo esplicitato i tipi Kotlin e ripetuto i controlli sul codice aggiornato.

## Prove su Android

Sul [codice iniziale del controllo dei frammenti](https://github.com/CodingCat92/Lumina/actions/runs/52927477293) il test dell’Officina si è fermato due volte. Al primo tentativo Compose ha segnalato una modifica concorrente prima della schermata Testo AI. Al secondo la nuova bozza JSON è stata salvata, poi è scaduta l’attesa dell’anteprima del vecchio JSON. Il controllo separato dello stesso documento storico di 2.400 parole ha dato sette avvisi e nessun errore. Il test ora attende che il comando sia abilitato, lo attiva tramite le azioni accessibili e verifica esplicitamente la selezione di **Formati precedenti** prima di sostituire il testo.

Nella [build verificata](https://github.com/CodingCat92/Lumina/actions/runs/52972313199/job/164011035500) tutti i 15 test sono passati. [OnboardingTest](../../app/src/androidTest/java/it/lumina/app/OnboardingTest.kt) ha esercitato i seguenti passaggi.

- [Testo AI](../screenshots/0.12.0/app-testo-json.webp) ha respinto un testo errato. Un documento valido di Storia con quantità diverse è stato accettato dopo aver disattivato il solo confronto numerico. Sono stati controllati anteprima, conferma, salvataggio, lettura del vecchio JSON e correzione di uno Script 2. Il testo è stato inserito nel campo con Compose.
- Dopo il salvataggio di un’avventura di Matematica, il test ha spostato la bozza nel [Cestino](../screenshots/0.12.0/app-cestino.webp), annullato la cancellazione definitiva, ripristinato la bozza e verificato la sua ricomparsa nei percorsi. Un secondo spostamento ha permesso di confermare l’eliminazione definitiva e verificare che il Cestino fosse vuoto.

[UpgradePersistenceTest](../../app/src/androidTest/java/it/lumina/app/UpgradePersistenceTest.kt) ha preparato i dati sulla 0.11 pubblicata e installato la 0.12 con sostituzione del pacchetto. Il PIN errato è stato rifiutato, quello precedente accettato. Profilo, Custode, equipaggiamento, diario, progressi, aiuti, tempo e risposta in sospeso erano ancora presenti. Dopo spostamento nel Cestino e ripristino sono state confrontate anche le assegnazioni e le sessioni. In una fase separata il comando di azzeramento ha terminato il processo di prova come previsto da Android (`Process crashed` nel log della richiesta). Il test successivo ha verificato il database vuoto, l’assenza del PIN e dei suoni locali e la possibilità di impostare un nuovo PIN.

## Cestino e protezione dei dati

Le quattro prove di [TrashTest](../../app/src/test/java/it/lumina/app/TrashTest.kt) usano Room con dati sintetici.

- Un’Officina bloccata rifiuta spostamento, ripristino ed eliminazione definitiva. Il repository rifiuta anche l’eliminazione definitiva di una bozza fuori dal Cestino.
- Una versione archiviata torna archiviata. Un editor aperto prima dello spostamento non può modificare o ripubblicare la bozza nel Cestino.
- Con due profili assegnati a versioni diverse, i contenuti spariscono dal catalogo e dai report. Dopo backup cifrato, ripristino del database e recupero dal Cestino, tornano assegnazioni, versioni, tentativi, progressi e una risposta in sospeso.
- L’eliminazione definitiva rimuove i dati didattici della sola avventura selezionata e la partita collegata. Sono stati controllati separatamente i premi acquisiti, il diario e l’altra avventura.

Il confronto SQLite ha applicato le istruzioni delle [migrazioni](../../app/src/main/java/it/lumina/app/data/Database.kt) agli schemi esportati, poi confrontato colonne, indici e chiavi esterne con una nuova installazione dello schema 3. I dati esistenti di prova conservano l’assegnazione e lo stato di archiviazione. La nuova data di rimozione è nulla.

## Limiti e prova manuale sul tablet

I test usano risposte preparate e dati di prova. Restano da verificare su un tablet fisico il selettore di documenti del produttore e la generazione con un assistente esterno. Per controllare l’importazione senza inviare dati a un servizio esterno si può usare [Manzoni.json](../../domain/src/test/resources/Manzoni.json).

1. In Testo AI scegli JSON rigoroso e Avventura con le quantità iniziali. Salva lo schema e rientra con il PIN.
2. Scegli il file dello schema come se fosse il materiale. Controlla che la verifica indichi un errore e che manchi il comando per salvare la bozza.
3. Apri il file su Manzoni, reinserisci il PIN e conferma la sostituzione del testo. Controlla i conteggi indicati sopra, apri l’anteprima, salva come bozza e verifica che la nuova avventura sia presente solo nell’Officina.
4. Sposta solo la bozza di prova nel Cestino e ripristinala. Controlla che tornino tutte e tre le tappe.

## Ripetere i controlli

```sh
./gradlew :domain:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
python3 -B -W error -m unittest discover -s bridge -v
```

Per la prova su emulatore, [device-test.sh](../../scripts/device-test.sh) richiede un dispositivo di prova dedicato. La procedura include un azzeramento dei dati dell’app.
