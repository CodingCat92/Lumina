# Verifica di Lumina 0.13.0-alpha

[Codice Android e088cea](https://github.com/CodingCat92/Lumina/commit/e088cea1360402e3bf8efcd2e2ee491f1137114c) · [GitHub Actions](https://github.com/CodingCat92/Lumina/actions/runs/53019148162) · [Verifiche della 0.12](RESULTS-0.12.md)

## Compilazione e verifiche

| Controllo | Esito |
|---|---|
| Dominio Kotlin | 119 test superati, nessuno saltato |
| App, JVM e Robolectric | 67 test superati, nessuno saltato |
| Servizio Python | 17 test superati senza contattare servizi esterni |
| Android Lint | 0 errori e 24 avvisi relativi a dipendenze, API target e uso di KTX |
| APK di debug | Firma di distribuzione verificata, codice versione 15, SDK minimo 26 e target 36 |
| Emulatore Pixel C con Android 10, API 29, x86_64 | 15 test superati, nessuno saltato |
| Aggiornamento dalla 0.12.0-alpha | Superate le verifiche di preparazione, persistenza dopo aggiornamento e stato dopo azzeramento |

I report di Gradle su GitHub Actions e sul computer di sviluppo confermano gli stessi risultati per i 119 test del dominio e i 67 test dell’app, con compilazione dell’APK per i test Android. Il comando `python3 -B -W error -m unittest discover -s bridge` è stato eseguito anche sul computer di sviluppo.

## Dall’indice alle attività

- [OutlineRecoveryTest](../../domain/src/test/kotlin/it/lumina/domain/OutlineRecoveryTest.kt) verifica l’[indice di Verga](../../domain/src/test/resources/Verga-indice.txt) scritto su una riga e con gli a capo. I casi negativi includono indici troncati e attività danneggiate che il recupero non deve nascondere.
- [AuthoringGoalsTest](../../domain/src/test/kotlin/it/lumina/domain/AuthoringGoalsTest.kt) controlla consegne, conteggi, multiplayer e distinzione fra indice e sviluppo delle tappe. Il lettore Kotlin accetta [Verga.json](../../domain/src/test/resources/Verga.json) sia come nuova avventura sia come risposta alla richiesta di completamento. Sono presenti 2 capitoli, 6 tappe, 12 letture di 100 parole, 18 domande singole, 6 multiple, 6 vero/falso e 120 aiuti.
- [CourseCompletionTest](../../domain/src/test/kotlin/it/lumina/domain/CourseCompletionTest.kt) verifica lo sviluppo in un solo file e per singola tappa, la conservazione di identificativi, attività e concetti locali e il rifiuto dell’intero completamento se un titolo cambia o l’ultima tappa è incompleta.
- [DidacticFileTest](../../app/src/test/java/it/lumina/app/DidacticFileTest.kt) verifica l’accesso dall’Officina, il passaggio da file a bozza, la conservazione dell’indice durante il cambio di testo e l’annullamento delle anteprime obsolete.
- Una verifica locale indipendente con `Draft202012Validator` ha convalidato i due schemi inclusi nei prompt di [Verga](../schema/Verga.prompt.txt) e [Manzoni](../schema/Manzoni.prompt.txt) e i rispettivi esempi. Per ciascun documento sono state respinte quattro varianti, una con l’elenco delle letture vuoto nell’ultima tappa e tre senza soluzioni, spiegazione o aiuti nell’ultimo quiz.

## Pacchetto

Confrontati i digest degli artefatti di compilazione con quelli di GitHub. `apksigner` ha verificato il [certificato di distribuzione](../SIGNING-CERTIFICATE.txt), `aapt` l’identificativo `it.lumina.app` e la versione. Controllati anche 37 WebP, 88 Ogg e il catalogo nell’APK. SHA-256 dell’APK `0669840f9c01f4608afc4b505938900bfea4d2a83c81d76df46cdfcf4b28c28b`.

## Avventura lunga

Sul computer di sviluppo abbiamo replicato venti volte i due capitoli di Verga in un documento di prova, numerando titoli e domande. Per l’indice di 40 capitoli il prompt richiedeva 120 tappe, 240 letture, 600 quiz e 2.400 aiuti. Il codice Kotlin ha accettato il documento da 661.035 caratteri e convalidato l’avventura risultante. Eliminando le soluzioni dell’ultimo quiz ha segnalato `$.avventure[0].capitoli[39].tappe[2].quiz[4].soluzioni`. L’indice di partenza è rimasto a 0/120 tappe complete. La prova misura la capacità di elaborare una risposta esistente. Per ottenere materiale lungo da un assistente esterno è disponibile lo sviluppo progressivo.

## Verifiche su Android

[OnboardingTest](../../app/src/androidTest/java/it/lumina/app/OnboardingTest.kt) ha verificato l’importazione di un JSON didattico, il passaggio ai formati precedenti, lo sviluppo progressivo in ChatGPT e il recupero di un indice sintetico di Verga su una riga. Ha controllato i conteggi iniziali di 0/6 tappe e 0/120 aiuti, attivato la copia del prompt, salvato l’indice con conferma e verificato la selezione della bozza salvata in Completa avventura. Per il documento integrale di Verga e la sua unione con l’indice sono stati eseguiti i test Kotlin descritti sopra.

[Schermata ChatGPT durante la seconda tappa](../screenshots/0.13.0/app-chatgpt.webp) · [Controllo di un JSON di storia](../screenshots/0.13.0/app-testo-json.webp) · [Esecuzione su emulatore](https://github.com/CodingCat92/Lumina/actions/runs/53019148162/job/164167737283)

[UpgradePersistenceTest](../../app/src/androidTest/java/it/lumina/app/UpgradePersistenceTest.kt) e [lo script di prova](../../scripts/device-test.sh) hanno installato la versione 0.12 pubblicata, preparato dati locali e aggiornato il pacchetto con `adb install -r`. Sono stati verificati il PIN impostato in precedenza, il rifiuto di un PIN errato, profilo, Custode, diario, progressi, sessione sospesa, assegnazioni, forziere, equipaggiamento e ripristino dal Cestino.

Durante la successiva richiesta esplicita di azzeramento dei dati, Android termina l’app e l’instrumentation riporta `Process crashed`. Questa chiamata non viene conteggiata fra i test superati. Una nuova esecuzione indipendente ha controllato la rimozione dei dati e del vecchio PIN, poi la creazione e la verifica di un PIN diverso.

## Limiti

Le risposte dell’assistente nei test sono documenti predisposti. Nessuna chiamata a un modello esterno. Il controllo automatico riguarda struttura e coerenza dei dati. La correttezza storica e didattica delle risposte richiede la revisione del docente. Non sono stati verificati un tablet fisico, l’interazione manuale con il selettore di file per il salvataggio del prompt, tutti i fornitori di documenti Android o la generazione autonoma di un corso lungo mediante un servizio esterno.
