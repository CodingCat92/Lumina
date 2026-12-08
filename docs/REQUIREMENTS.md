# Tracciabilità delle specifiche funzionali 1.0

Stati: **presente** = comportamento implementato nell’incremento, con evidenze di test da leggere separatamente; **parziale** = una parte implementata; **pianificato** = non implementato. Nessuno stato implica validazione professionale o test su tutti i tablet. Le 49 sezioni originali restano il riferimento del prodotto finale.

| Sezione | Stato dell’incremento | Evidenza / lavoro residuo |
|---|---|---|
| 1 Missione | Parziale | App nativa e Officina reali; ecosistema finale ancora in sviluppo |
| 2 Filosofia | Presente nei flussi attuali | Nessuna perdita premi/pressione, scelta del ritmo |
| 3 Fondamenti pedagogici | Parziale | Aiuti, retrieval, ripasso, soglia e riflessione; fading/interleaving automatici mancanti |
| 4 Gerarchia | Parziale | Cinque livelli nel documento, UUID, copie, riordino per pulsanti e drag delle prove; CRUD/archivio e drag a ogni livello da completare |
| 5 Grafica | Parziale | Palette, font, illustrazioni iniziali; scenari definitivi e grafica professionale da completare |
| 6 Onboarding | Parziale | PIN confermato, avviso, profilo, Custode; wizard grafico e accessibilità prima del primo profilo da ampliare |
| 7 Officina protetta | Presente | Gate interno, KDF, Keystore, cooldown, blocco; test lifecycle/Keystore reali da verificare nel report |
| 8 Profili | Parziale | CRUD e dati separati; codice individuale, avatar e inventario avanzato mancanti |
| 9 Navigazione | Presente | Rail tablet, barra compatta e menu; tutte le sezioni attuali raggiungibili |
| 10 Custodi | Parziale | Cinque creature originali e tre stadi estetici; dialoghi/espressioni/guardaroba finali mancanti |
| 11 RPG | Parziale | Quattro caratteristiche, livello, radar e valori; storico grafico e rinomina mancanti |
| 12 Ricompense | Parziale | Ledger idempotente e XP cumulativi; configurazione completa, negozio e alcuni eventi mancanti |
| 13 Progressione | Parziale | Sequenza, soglia, recupero mirato, sblocco docente; criteri per profilo da completare |
| 14 Mappa | Parziale | Sentiero illustrato navigabile e nodi reali; territori/scenari/trasformazioni complesse mancanti |
| 15 Anatomia tappa | Parziale | Prove ordinabili e riflessione; editor di fasi e modelli 7 fasi mancanti |
| 16 Microattività | Parziale | 10 famiglie eseguibili con editor; tipi multimediali, puzzle, hotspot, dialoghi e altri mancanti |
| 17 Aiuti | Presente | Quattro livelli, massimo persistito, soluzione esclusa dalla padronanza, nessuna perdita punti |
| 18 Timer | Parziale | Quattro modalità, pausa, preferenza profilo, bonus corretto; durata individuale e chiusura fase opzionale mancanti |
| 19 Memoria di Lumina | Parziale | Motore deterministico, evidenze, intervalli, materiali preparati; composizione adattiva e UI parametri incomplete |
| 20 Specchio | Parziale | Tre scelte e testo riflessivo, premio indipendente dal contenuto; editor domande/Likert/materiali mancanti |
| 21 Achievement | Parziale | Cinque regole e album persistente; carte definitive, rarità e editor visuale mancanti |
| 22 Grimorio | Parziale | Concetti incontrati, definizioni, ricerca, stato; schede avanzate, filtri, preferiti, collegamenti mancanti |
| 23 Incantesimi | Parziale | Tre sblocchi simbolici descrittivi; animazioni e editor requisiti mancanti |
| 24 Albero | Parziale | Stato reale dei nuclei con simboli; grafo di prerequisiti e albero esplorabile mancanti |
| 25 Grande Sfida | Parziale | Tappa demo finale su contenuti precedenti; builder narrativo dedicato e configurazioni avanzate mancanti |
| 26 Narrativa | Parziale | Introduzione capitolo; scene, transizioni e ramificazioni mancanti |
| 27 Dialoghi | Pianificato | Editor a nodi, ritratti, ramificazioni, cicli e anteprima da sviluppare |
| 28 Missioni | Parziale | Editor missioni per avventura, sei obiettivi, premi idempotenti, calendario locale e isolamento; suggerimenti automatici di missioni e regole avanzate da completare |
| 29 Diario | Parziale | Profilo, titolo/testo/data, ricerca, autosave e cancellazione; tag, immagini, formattazione e collegamenti mancanti |
| 30 Multimedia | Pianificato | Media3/Coil e SAF allegati, hotspot normalizzati da implementare |
| 31 Officina | Parziale | Editor, pannelli, anteprima, versioni, validazione, copie; modelli, attività condivise, drag, media e editor avanzati mancanti |
| 32 Report | Parziale | Dati reali, aiuti, tempi, risposte, CSV/PDF; filtri e confronti completi mancanti |
| 33 Accessibilità | Parziale | Font, testo, contrasto, tema, focus, voce locale, timer; audit TalkBack/tastiera e personalizzazioni complete mancanti |
| 34 Tecnologia | Presente per le feature attuali | Kotlin/Compose/Room/StateFlow/DataStore/Hilt/SAF/Keystore; media/Lottie da integrare quando usati |
| 35 Architettura | Presente con espansione pianificata | Domain puro + app per responsabilità; moduli feature successivi |
| 36 Database | Parziale | 11 tabelle relazionali, snapshot gerarchia e schema Room; normalizzazione di tutte le entità finali mancante |
| 37 Offline | Presente | Nessun permesso INTERNET; font, contenuti e logica locali |
| 38 Pacchetti/backup | Parziale | Pacchetto testuale validato, copia indipendente, backup cifrato senza PIN; media/conflitti avanzati mancanti |
| 39 Tablet UX | Parziale | Pannelli e navigazione adattivi, touch e bottoni accessibili; collaudo tablet ampio necessario |
| 40 Asset | Parziale | Arte originale iniziale; non dichiarata asset finale di release |
| 41 Sicurezza/privacy | Parziale | Misure locali e documentazione; audit indipendente e collaudo release necessari |
| 42 Esclusioni | Rispettate | Nessuna funzione esplicitamente esclusa introdotta |
| 43 Roadmap | Presente | Cinque fasi conservate, nessuna fase finale dichiarata completa |
| 44 Demo | Parziale | Sette tappe, microtesti/quiz/TF/completamento/match/ordine/aiuti/riflessione; media, hotspot e puzzle avanzati mancanti |
| 45 QA | In corso | Test domain, Room e sorgenti Compose; report separa eseguiti e non eseguiti |
| 46 Accettazione | Non raggiunta | Alpha verificabile, non prodotto finale completo |
| 47 GitHub | Configurato | Sorgenti, wrapper, CI, documenti; pubblicazione ed esito riportati dopo verifica |
| 48 Consegne | Parziale | Codice, documenti e APK solo se compilato; asset/funzionalità finali ancora da completare |
| 49 Incrementi | Presente | Limiti espliciti, codice reale, test e roadmap preservata |

## Priorità del prossimo incremento

Prima aumentare la copertura di sicurezza/lifecycle e completare la configurazione dei parametri; poi introdurre editor di fasi e attività multimediali, mantenendo versioni storiche. Prima di ogni feature definire responsabilità, dipendenze, modelli, stati, regole, casi limite e test come nella tabella architetturale.
