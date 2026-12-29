# Roadmap di sviluppo

La specifica funzionale 1.0 resta l’obiettivo finale. Questa roadmap non elimina requisiti e non dichiara conclusa alcuna fase completa.

## Officina e ChatGPT · 0.11

La creazione guidata e la generazione dal servizio privato sono disponibili. Resta da verificare la qualità di corsi completi con modelli reali e su tablet fisici, in particolare la continuità didattica e la frequenza dei tentativi da correggere. Sono possibili miglioramenti alla gestione di più progetti contemporanei e alla suddivisione di indici molto lunghi.

## Fase I — Core: implementazione iniziale, da consolidare

Presente: build nativa, Room, PIN, profili, navigazione adattiva, editor manuale, gerarchia in documenti versionati, prove essenziali, feedback, aiuti, timer, riflessione, salvataggio, recupero mirato.

Restano: CRUD completo e riordino drag and drop a ogni livello, modelli di fasi configurabili, codici facoltativi dei profili, gestione completa dei parametri e soglie individuali, migrazioni future, maggiore copertura di interruzioni e rotazione. L’editor attuale usa pulsanti di spostamento e trascinamento delle prove e non impone un limite al numero di elementi.

## Fase II — Adventure

La [versione 0.10](docs/RELEASE-0.10.0-alpha.md) aggiunge il sentiero percorso dal Custode, le costellazioni delle quindici forme, i quattro elementi, i collegamenti con l’equipaggiamento e le pergamene del Grimorio. I cicli animati sono precalcolati. Restano da verificare la fluidità sui tablet meno potenti e la leggibilità con TalkBack.

La [versione 0.9](docs/CINEMATIC-DESIGN.md) aggiunge illustrazioni individuali, dettagli ingrandibili, animazioni di apertura e potenziamento e superfici ispirate alla pergamena e al cuoio. La regia degli incantesimi riprende i dieci soggetti visibili nella sezione Custode.

La [versione 0.8](docs/TESORI.md) include quindici ritratti evolutivi, Santuario interattivo, rituali, premi, inventario, Forgia, sei forzieri, dieci set, reliquie, dieci incantesimi, effetti sonori e atmosfera animata. Il docente configura economia ed evoluzioni per profilo. La mappa accompagna il passaggio fra le tappe.

Restano da affinare la resa delle creature e degli accessori, le espressioni, i dialoghi contestuali, i filmati specifici di ciascuna specie, le trasformazioni permanenti della mappa e le carte collezionabili.

## Fase III — Mind: motori iniziali presenti

L’albero segue le assegnazioni del profilo e i filtri. Permette di spostarsi tra i rami, seguire i progressi per tappa, rivedere le conoscenze e avviare i ripassi in scadenza. Il motore comprende nuclei, padronanza ponderata, evidenze autonome/assistite, memoria dei tentativi, intervalli 1/3/7/14/30, recupero mirato, ripassi autorizzati, missioni giornaliere configurabili per avventura con sei tipi di obiettivo, catalogo condiviso con filtri Regno/Avventura e pubblicazione verso profili scelti, statistiche e report CSV/PDF.

Restano: composizione adattiva delle tappe nelle proporzioni previste, scaffolding automatico/fading, generazione automatica di suggerimenti per missioni e regole avanzate, collegamenti fra prerequisiti nell’albero, report filtrabili completi e confronto autovalutazione/prestazione, configurazione completa degli algoritmi dal docente. Le formule sono già configurabili nel modello e testate; il relativo pannello amministrativo non è completo.

## Fase IV — Worlds: prime funzioni presenti

Presente: Grimorio dai concetti incontrati, diario con ricerca, trama introduttiva per capitolo, backup cifrato, pacchetti di contenuto testuale, anteprima e versionamento.

Restano: editor autonomo e completo del Grimorio, preferiti e collegamenti, diario con immagini/tag/formattazione, editor a grafo dei dialoghi e validazione dei cicli, media locali/Media3/Coil, immagini interattive con coordinate normalizzate, puzzle/memory/carte/mappe e tutte le 34 tipologie, editor Achievement a regole, versioni condivise di attività, pacchetti con media, conflitti guidati e ripristino avanzato.

## Fase V — Release: non raggiunta

Necessari: completare i punti precedenti, rifinitura artistica professionale, revisione pedagogica dei contenuti, test TalkBack e tastiera su dispositivi reali, test tablet API 26–36 e aggiornamenti, verifica di sicurezza dedicata, prestazioni con archivi grandi, migrazioni, firma release stabile, documentazione finale e accettazione di tutti i requisiti.

Non presentare questa alpha come prodotto scolastico completo. Le schermate esistenti operano sui dati reali; le funzionalità future non sono simulate con pulsanti senza effetto.
