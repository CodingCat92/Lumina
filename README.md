> APK pubblicato 0.13.1-alpha · [APK e release](https://github.com/CodingCat92/Lumina/releases/tag/v0.13.1-alpha) · [restyling cinematografico](docs/CINEMATIC-DESIGN.md) · [funzioni e modalità d’uso](docs/UPDATE-0.4.md) · [verifiche eseguite](docs/testing/RESULTS.md).

# Lumina

**Il sapere è un mondo da esplorare.**

Applicazione Android nativa con attività offline per costruire ed esplorare percorsi didattici con un Custode fantasy. Progetto in italiano, pensato per tablet e per l’uso sullo stesso dispositivo da parte di docente e alunni.

## Versione del codice sorgente 0.14.0-alpha

Questo repository contiene un incremento funzionante del progetto, **non la versione finale delle specifiche 1.0**. Il ciclo essenziale collega editor, pubblicazione, assegnazione, prove, progressi persistenti e ricompense. [ROADMAP.md](ROADMAP.md) e [matrice dei requisiti](docs/REQUIREMENTS.md) distinguono implementazione attuale, parti parziali e lavoro restante. Non usare l’alpha come unica copia di dati scolastici importanti.

[Direzione grafica cinematografica](docs/CINEMATIC-DESIGN.md) · [Conservazione dei dati, PIN e firma degli aggiornamenti](docs/UPDATES.md)

### Arena, immagini e abbinamenti

Prova [La sfida del Lupo astrale](demo/Lupo-astrale.lumina) con **Officina → Trasferimenti → Importa come nuova avventura**, poi pubblica la bozza sul profilo scelto. È una lettura illustrata con sei prove e un Boss, compatibile anche con tre quiz per giocatore.

In **Percorsi → Modifica** trovi **Boss e arena** e **Immagini**. Il **Grimorio** include il bestiario e **Allenamento** consente il recupero immediato. **ChatGPT** riunisce progetto guidato e importazione manuale.

[Guida al combattimento e al recupero](docs/ARENA.md) · [Guida del docente](docs/TEACHER.md) · [Verifiche della 0.14](docs/testing/RESULTS-0.14.md)

### Verificare una risposta prima di aggiungerla

In **Officina → ChatGPT** incolla una risposta o usa **Apri risposta da file** e scegli **Verifica e mostra anteprima**. Dalla 0.13.2 Lumina ricompone anche una tappa incollata su una sola riga. L’anteprima mostra le ultime righe, i conteggi e le correzioni. Puoi provare le attività, correggere il testo originale o confermare con **Aggiungi al progetto**.

[Recupero automatico delle righe, esempi e limiti](docs/CHATGPT.md#controllare-le-righe-finali-di-una-tappa)

### Da un indice a un’avventura completa

In **Officina → ChatGPT → Importa o incolla → JSON rigoroso**, seleziona **Avventura completa** e incolla l’indice su Verga. Tocca **Controlla e mostra anteprima**. Puoi salvare l’indice o generare il prompt per completarlo. Per provare l’intera procedura senza contattare un assistente esterno usa il file di risposta verificato.

[Indice di Verga](https://github.com/CodingCat92/Lumina/releases/download/v0.13.1-alpha/Verga-indice.txt) · [Prompt di completamento](https://github.com/CodingCat92/Lumina/releases/download/v0.13.1-alpha/Verga.prompt.txt) · [Avventura pronta](https://github.com/CodingCat92/Lumina/releases/download/v0.13.1-alpha/Verga.json)

### Importazione del testo o di un file JSON

**Officina → ChatGPT → Importa o incolla → JSON rigoroso** prepara il prompt e lo schema per l’ambito selezionato. Con **Apri file .json** scegli la risposta dell’assistente e premi **Controlla e mostra anteprima**. Solo dopo un controllo completo e una conferma, il materiale diventa una bozza modificabile in **Percorsi**. Gli errori indicano il campo da correggere o la posizione nel file.

[Guida al JSON didattico](docs/TESTO-AI-JSON.md) · [Scarica Manzoni.json](https://github.com/CodingCat92/Lumina/releases/download/v0.13.1-alpha/Manzoni.json) · [Schema con le quantità iniziali](docs/schema/lumina-didattica-1.schema.json)

### Cestino delle avventure

Nell’**Officina del docente → Percorsi**, scegli **Sposta nel cestino** e conferma. L’avventura scompare dai menu degli alunni. Le versioni e i progressi restano sul tablet. In **Cestino** puoi scegliere **Ripristina** oppure **Elimina definitivamente** per la singola avventura. La seconda azione richiede una conferma e rimuove anche i dati didattici associati. Premi, inventario e diario restano ai profili.

[Quando usare Archivia e quando usare il Cestino](docs/TEACHER.md#cestino-delle-avventure)

### Avventure con ChatGPT

In **Officina del docente → ChatGPT** scegli classe, obiettivi, capitoli, tappe, letture e quiz. Lumina prepara prima l’indice e poi ogni singola tappa, salva i passaggi convalidati e ti fa riprendere da dove eri rimasto. La pubblicazione richiede la tua conferma in Percorsi.

- **Subito, senza chiave API** · Scambia le richieste e le risposte con ChatGPT tramite copia, condivisione Android o file.
- **Automazione** · Con il [servizio privato](bridge/README.md) e una chiave OpenAI configurata sul server, scegli **Genera tutto il percorso**. L’API ha una fatturazione separata da ChatGPT. Per un GPT privato con Actions puoi invece condividere un passaggio alla volta tramite il suo identificativo.

[Guida alla prima avventura e alla ripresa](docs/CHATGPT.md) · [Pacchetto del servizio privato](https://github.com/CodingCat92/Lumina/releases/download/v0.13.1-alpha/Lumina-ponte-0.13.1-alpha.zip)

![Un progetto ripreso alla seconda tappa durante il test Android](docs/screenshots/0.13.0/app-chatgpt.webp)

### Il sentiero e le stelle

Scorri la domanda senza perdere di vista **Conferma la risposta**. Dopo un errore puoi riprovare, vedere la soluzione o proseguire. In multiplayer ogni giocatore ha la sua domanda dopo la lettura condivisa.

In **Mappa del mondo** segui il Custode da una tappa alla successiva. In **Custode** scopri la figura celeste della sua evoluzione, seleziona i quattro elementi e confronta i bonus dell’equipaggiamento. Nel **Grimorio** ritrovi i concetti già incontrati e i brani da cui provengono.

[Le 15 costellazioni](docs/screenshots/0.10.0/atlante.svg) · [Schermate della 0.10](docs/screenshots/0.10.0/README.md) · [Guida dell’esploratore](docs/STUDENT.md) · [Come funzionano le animazioni](docs/ASSETS.md)

### Le Radici dell’Eternità

In **Progressi** tocca un Regno sull’albero e segui le ramificazioni fino alle singole conoscenze. Il pannello mostra i risultati dei tentativi e la data del prossimo ripasso, quando è previsto. **Ultima scoperta** torna alla tappa più recente. Per leggere tutto senza spostare la visuale scegli **Elenco**.

In **Tesori → Collezione** trovi i dieci set illustrati. Premi **Esamina** per ingrandire un oggetto e confrontarne i bonus con l’equipaggiamento attuale. Puoi provare questa funzione anche prima di spendere cristalli.

[Guarda le schermate della 0.9](docs/screenshots/0.9.0/README.md) · [Guida all’albero](docs/STUDENT.md#esplora-lalbero-della-conoscenza)

### I Regni viventi

In **Custode → Apri il Santuario** osserva da vicino le forme sbloccate. Ogni creatura attraversa tre fasi di crescita, con corporatura, postura e magia differenti. I quindici ritratti condividono la stessa luce e lo stesso realismo cinematografico. In **Tesori** puoi provare sei forzieri, scegliere fra i premi disponibili e potenziare 120 oggetti alla Forgia. In **Officina → Economia e Custodi** il docente regola prezzi e soglie evolutive per profilo.

[Guida a Tesori e Custodi](docs/TESORI.md) · [Le 15 forme nel Santuario](docs/screenshots/0.8.0/README.md) · [La Cripta](docs/screenshots/0.9.0/app-tesori.webp)

### Lumina Script 2

Da **Officina → ChatGPT → Importa o incolla → Formati precedenti** puoi preparare un indice, sviluppare una tappa alla volta o importare un’avventura completa. Il prompt chiede testo strutturato. Il centro di validazione permette di correggere un singolo quiz prima di salvare la bozza.

[Guida e formati](docs/SCRIPT.md) · [Scarica Manzoni.txt](https://github.com/CodingCat92/Lumina/releases/download/v0.13.1-alpha/Manzoni.txt) · [Leggi l’esempio](domain/src/test/resources/Manzoni.txt)

### Musica e suoni

[Ascolta il tema originale in MP3](docs/audio/Lumina-tema-originale.mp3) · [Guida alla libreria e al backup audio](docs/audio/README.md)

L'audio parte spento per ogni profilo. Tocca l'altoparlante e scegli **Cinematico** o **Discreto**. In **Officina → Suoni e musica** il docente può ascoltare, cercare e assegnare 6 brani, 10 atmosfere e 72 effetti, importare file locali ed esportare la libreria `.luminasound`. I file personalizzati vanno salvati separatamente dal backup dei progressi.

### Funzioni presenti

- PIN docente a sei cifre, PBKDF2 con salt casuale, verifier cifrato mediante Android Keystore, attesa progressiva, blocco in background e dopo inattività, controlli nelle operazioni amministrative.
- Profili locali indipendenti, cinque Custodi con quindici ritratti cinematici, impostazioni individuali e cambio del Custode protetto nell’Officina senza perdita di progressi.
- Officina visuale per regno, avventura, capitoli, tappe, concetti, letture e quiz; bozze, duplicazione, riordinamento con pulsanti e trascinamento delle prove, annulla/ripristina, anteprima senza progressi, validazione e versioni pubblicate immutabili.
- Nuove attività: microtesti, scelta singola e multipla, vero/falso e riflessione. Le tipologie precedenti restano leggibili per compatibilità con i dati già salvati. Feedback esplicativi, aiuti, soluzioni consultabili e revisione delle risposte.
- Importazione offline da appunti o file UTF-8, con anteprima e compatibilità con il JSON precedente.
- Multiplayer locale con ospite temporaneo e quiz distinti; reset di percorsi, profili e dati dell’app protetti dal docente.
- Dieci ambientazioni cinematiche, navigazione con oggetti illustrati, temi chiaro/scuro, Focus e font ad alta leggibilità.
- Progressione lineare, recupero mirato, sessioni riprendibili, timer facoltativi che non modificano la correttezza, transazioni atomiche e premi idempotenti.
- XP, quattro caratteristiche, livelli, tre stadi estetici, cristalli, cinque traguardi, dieci incantesimi animati, mappa navigabile e albero della conoscenza esplorabile.
- Stima di padronanza, ripasso deterministico con intervalli, allenamento su contenuti incontrati, missioni facoltative create dal docente (titolo, descrizione, obiettivo, quantità, cristalli, attivazione).
- Grimorio ricavato dai concetti incontrati, diario individuale, report reali e esportazione CSV/PDF.
- Pacchetti `.lumina` testuali con verifica e importazione come copie indipendenti; backup completo cifrato, senza PIN, ripristino senza sovrascrittura silenziosa.
- Modalità Focus, testo scalabile, font Atkinson Hyperlegible e Nunito locali, tema scuro, contrasto, riduzione movimento, sintesi vocale italiana locale facoltativa.
- Esempio **facoltativo**, aggiungibile dall’Officina e interamente modificabile, di sette tappe: Scienze → Il pianeta Terra → Il mistero dei vulcani.

## Contenuti condivisi tra le sezioni

I menu **Regno** e **Avventura** di Avventura, Mappa, Allenamento, Grimorio e Progressi leggono le versioni pubblicate e assegnate al profilo. La selezione resta coerente passando da una sezione all’altra. Nomi, tappe, concetti e missioni vengono dall’Officina; la struttura visiva resta la stessa per qualsiasi disciplina.

Le bozze si salvano automaticamente. Per renderle visibili, premere **Pubblica**, scegliere i destinatari e **Pubblica e aggiorna**. Le versioni storiche e le sessioni già aperte restano conservate; rinominare o riordinare tappe invariate conserva il completamento. Le prove modificate richiedono nuove evidenze senza cancellare quelle precedenti.

Aggiornando dalla 0.1, l’esempio eventualmente già assegnato rimane per preservare i dati. Per toglierlo dal menu di un alunno: **Officina → Profili → Nascondi … a questo profilo**. Può essere riassegnato in seguito.

## Compilare

Richiede JDK 17 e Android SDK. Le versioni delle dipendenze sono fissate nei file Gradle.

```sh
git clone https://github.com/CodingCat92/Lumina.git
cd Lumina
# Configurare ANDROID_HOME oppure sdk.dir in local.properties.
sdkmanager 'platforms;android-36' 'build-tools;35.0.0' 'platform-tools'
./gradlew :domain:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`. Minimo Android 8.0 / API 26; compileSdk e targetSdk 36. Gradle Wrapper 8.13, AGP 8.13.2, Kotlin 2.2.21. Android Studio: aprire questa cartella, selezionare JDK 17 per Gradle, attendere la sincronizzazione, scegliere un tablet e avviare `app`.

Il primo build richiede Internet per scaricare gli strumenti. Gioco, editor, importazione e verifica funzionano offline. Dalla 0.11 il permesso INTERNET permette al docente di usare il servizio HTTPS facoltativo.

## Installare e aggiornare

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Su tablet: copiare l’APK, aprirlo e autorizzare l’installazione dalla fonte scelta. Al primo avvio creare il PIN, confermare l’avviso e creare il primo profilo. Il catalogo iniziale è vuoto: il docente crea un’avventura oppure aggiunge volontariamente l’esempio sui vulcani. Con **Pubblica e aggiorna** sceglie i profili destinatari.

Usare sempre lo stesso applicationId e la stessa chiave di firma per aggiornare senza perdere dati. Non disinstallare per aggirare un errore di firma: esportare prima un backup. Dalla 0.3 la pubblicazione richiede la chiave stabile di distribuzione; il vecchio APK pubblico 0.2 ha una firma diversa. Vedere [distribuzione](docs/INSTALLATION.md).

## GitHub Actions e APK

[Scarica la prerelease 0.13.1-alpha con firma stabile](https://github.com/CodingCat92/Lumina/releases/tag/v0.13.1-alpha).

La workflow `Android` compila, esegue test JVM/Room, Android Lint, compila i test Compose e avvia un job emulator. Aprire **Actions → Android → esecuzione completata → Artifacts → Lumina-debug-…**. L’artefatto resta disponibile 14 giorni. Il report dei test effettivamente eseguiti in questo incremento è in [docs/testing/RESULTS.md](docs/testing/RESULTS.md); una workflow configurata non equivale a un’esecuzione riuscita.

## Documentazione

- [Architettura](ARCHITECTURE.md), [database](docs/DATABASE.md), [privacy e sicurezza](docs/SECURITY.md).
- [Manuale docente](docs/TEACHER.md), [guida alunno](docs/STUDENT.md).
- [Punteggi](docs/REWARDS.md), [Memoria di Lumina](docs/LEARNING.md).
- [Formato pacchetti e backup](docs/PACKAGES.md), [schema dei pacchetti](docs/schema/lumina-v2.schema.json), [percorsi illustrati](docs/schema/lumina-v3.schema.json), [schema del JSON didattico](docs/schema/lumina-didattica-1.schema.json).
- [Roadmap](ROADMAP.md), [requisiti](docs/REQUIREMENTS.md), [changelog](CHANGELOG.md), [test](docs/testing/RESULTS.md).
- [Asset e licenze](docs/ASSETS.md).

Nessun PIN universale, account cloud obbligatorio, pubblicità, telemetria, classifica pubblica, acquisto reale o penalità per l’assenza. Nessuna modalità cooperativa, CAA o dimora della mascotte.
