# Tracciabilità delle specifiche funzionali 1.0

Stati: **presente** = comportamento implementato nell’incremento, con evidenze di test da leggere separatamente; **parziale** = una parte implementata; **pianificato** = non implementato. Nessuno stato implica validazione professionale o test su tutti i tablet. Le 49 sezioni originali restano il riferimento del prodotto finale.

| Sezione | Stato dell’incremento | Evidenza / lavoro residuo |
|---|---|---|
| 1 Missione | Parziale | App nativa e Officina reali; ecosistema finale ancora in sviluppo |
| 2 Filosofia | Presente nei flussi attuali | Nessuna perdita premi/pressione, scelta del ritmo |
| 3 Fondamenti pedagogici | Parziale | Aiuti, retrieval, ripasso, soglia e riflessione; fading/interleaving automatici mancanti |
| 4 Gerarchia | Parziale | Cinque livelli nel documento, UUID, copie, riordino per pulsanti e drag delle prove; Cestino, ripristino ed eliminazione definitiva delle avventure. Archivio e trascinamento a ogni livello da completare |
| 5 Grafica | Parziale | Paesaggi, carte, pergamene, figure celesti e 120 oggetti illustrati. Restano da verificare leggibilità e prestazioni su più tablet fisici. |
| 6 Onboarding | Parziale | PIN confermato, avviso, profilo, Custode; wizard grafico e accessibilità prima del primo profilo da ampliare |
| 7 Officina protetta | Presente | Gate interno, KDF, Keystore, cooldown, blocco; test lifecycle/Keystore reali da verificare nel report |
| 8 Profili | Parziale | Profili indipendenti con guardaroba, saldo e preferenze. Restano codici individuali e avatar dedicati. |
| 9 Navigazione | Presente | Rail tablet, barra compatta e menu; tutte le sezioni attuali raggiungibili |
| 10 Custodi | Parziale | Cinque creature, 15 forme illustrate con movimenti sul sentiero, figure celesti, interazioni e rituali. Restano dialoghi contestuali e animazioni specifiche per ogni evento. |
| 11 RPG | Parziale | Costellazione con caratteristiche, bonus, potere e livello. Storico degli incrementi per elemento e simulazione dei cambi di equipaggiamento. Resta la rinomina. |
| 12 Ricompense | Parziale | Registro dei premi e delle spese, XP cumulativi, sei forzieri, 120 oggetti, set e Forgia. Configurazione per profilo. Restano premi per rarità delle carte. |
| 13 Progressione | Parziale | Completamento delle prove obbligatorie anche in caso di errori, revisione, sblocco docente e ripresa. |
| 14 Mappa | Parziale | Sentiero dipinto, schede di tappa e viaggio del Custode tra tappe adiacenti accessibili. Restano trasformazioni permanenti del territorio. |
| 15 Anatomia tappa | Parziale | Prove ordinabili e riflessione; editor di fasi e modelli 7 fasi mancanti |
| 16 Microattività | Parziale | L’editor propone letture, scelte singole e multiple, vero/falso e riflessione. I formati precedenti rimangono leggibili. |
| 17 Aiuti | Presente | Quattro livelli, massimo persistito, soluzione esclusa dalla padronanza, nessuna perdita punti |
| 18 Timer | Parziale | Quattro modalità, pausa, preferenza profilo, bonus corretto; durata individuale e chiusura fase opzionale mancanti |
| 19 Memoria di Lumina | Parziale | Motore deterministico, evidenze, intervalli, materiali preparati; composizione adattiva e UI parametri incomplete |
| 20 Specchio | Parziale | Tre scelte di autovalutazione con lo stesso premio. Manca un editor di questionari e scale di valutazione. |
| 21 Achievement | Parziale | Cinque traguardi con carte illustrate e album persistente. Restano da aggiungere rarità ed editor visuale. |
| 22 Grimorio | Parziale | Pagine singole o affiancate, definizioni, ricerca, stima di padronanza e note a margine. Restano preferiti e collegamenti tra concetti. |
| 23 Incantesimi | Parziale | Dieci magie animate in base al potere. Manca la personalizzazione dei requisiti per incantesimo. |
| 24 Albero | Parziale | Albero con zoom, spostamenti, rami per contenuto assegnato, statistiche e ripassi dovuti. Vista a elenco accessibile. Manca un grafo dei prerequisiti. |
| 25 Grande Sfida | Parziale | Tre creature per la sfida narrativa nella tappa finale con quiz. Manca un editor dedicato della sfida. |
| 26 Narrativa | Parziale | Introduzione capitolo; scene, transizioni e ramificazioni mancanti |
| 27 Dialoghi | Pianificato | Editor a nodi, ritratti, ramificazioni, cicli e anteprima da sviluppare |
| 28 Missioni | Parziale | Editor missioni per avventura, sei obiettivi, premi idempotenti, calendario locale e isolamento; suggerimenti automatici di missioni e regole avanzate da completare |
| 29 Diario | Parziale | Profilo, titolo/testo/data, ricerca, autosave e cancellazione; tag, immagini, formattazione e collegamenti mancanti |
| 30 Multimedia | Pianificato | Media3/Coil e SAF allegati, hotspot normalizzati da implementare |
| 31 Officina | Parziale | Editor, pannelli, anteprima, versioni, copie, Cestino e [JSON rigoroso](TESTO-AI-JSON.md). Restano da realizzare modelli, attività condivise, drag, media e editor avanzati. |
| 32 Report | Parziale | Dati reali, aiuti, tempi, risposte, CSV/PDF; filtri e confronti completi mancanti |
| 33 Accessibilità | Parziale | Font, testo, contrasto, tema, Focus, voce locale, timer, comandi di pagina e vista testuale della costellazione. Restano da verificare TalkBack e tastiera. |
| 34 Tecnologia | Presente per le feature attuali | Kotlin/Compose/Room/StateFlow/DataStore/Hilt/SAF/Keystore; media/Lottie da integrare quando usati |
| 35 Architettura | Presente con espansione pianificata | Domain puro + app per responsabilità; moduli feature successivi |
| 36 Database | Parziale | 12 tabelle relazionali, versioni salvate della gerarchia e schema Room 3 con migrazioni 1→2→3. Manca la normalizzazione di tutte le entità finali. |
| 37 Offline | Presente | Font, lezioni, editor, controlli e progressi locali. INTERNET per il solo servizio opzionale del docente |
| 38 Pacchetti/backup | Parziale | Pacchetto testuale validato, copia indipendente, backup cifrato senza PIN; media/conflitti avanzati mancanti |
| 39 Tablet UX | Parziale | Pannelli e navigazione adattivi, touch e bottoni accessibili; collaudo tablet ampio necessario |
| 40 Asset | Parziale | Ritratti, 15 atlanti di movimento, ambientazioni, forzieri e avversari illustrati. I 120 oggetti hanno illustrazioni dedicate. Gli effetti sono animati in Compose. |
| 41 Sicurezza/privacy | Parziale | Misure locali e documentazione; audit indipendente e collaudo release necessari |
| 42 Esclusioni | Aggiornate | Le richieste successive ammettono il multiplayer locale con ospite, i bonus ludici degli oggetti e la creazione di avventure con ChatGPT. Il docente può attivare il servizio esterno. Nessun acquisto in gioco. |
| 43 Roadmap | Presente | Cinque fasi conservate, nessuna fase finale dichiarata completa |
| 44 Demo | Parziale | Sette tappe, microtesti/quiz/TF/completamento/match/ordine/aiuti/riflessione; media, hotspot e puzzle avanzati mancanti |
| 45 QA | In corso | Test domain, Room e sorgenti Compose; report separa eseguiti e non eseguiti |
| 46 Accettazione | Non raggiunta | Alpha verificabile, non prodotto finale completo |
| 47 GitHub | Configurato | Sorgenti, wrapper, CI, documenti; pubblicazione ed esito riportati dopo verifica |
| 48 Consegne | Parziale | Codice, documenti e APK solo se compilato; asset/funzionalità finali ancora da completare |
| 49 Incrementi | Presente | Limiti espliciti, codice reale, test e roadmap preservata |

## Priorità del prossimo incremento

Prima aumentare la copertura di sicurezza/lifecycle e completare la configurazione dei parametri; poi introdurre editor di fasi e attività multimediali, mantenendo versioni storiche. Prima di ogni feature definire responsabilità, dipendenze, modelli, stati, regole, casi limite e test come nella tabella architetturale.
