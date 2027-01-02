## 0.14.0-alpha — Arena del Custode

- Il progetto guidato e l’importazione di JSON, Script e testo condividono la scheda ChatGPT.
- Abbinamenti di parole con tocco e trascinamento, validazione e creazione guidata. Archivio locale per immagini e mappe, con proposte di collocazione nel progetto guidato.
- Combattimenti automatici facoltativi, 12 Boss, quattro tecniche, tre fasi, mosse speciali, scudo recuperabile, modalità cooperativa a turni e bestiario. [Guida e percorso di prova](docs/ARENA.md).
- Codice versione 18. Migrazione Room 3 → 4 per immagini e stato dei duelli. Le vecchie sessioni conservano la versione e le risposte precedenti.

## 0.13.2-alpha — Recupero delle righe di Lumina Script 2

- La verifica riconosce le tappe incollate su una sola riga, ricompone le opzioni e mostra gli interventi in anteprima. Le stesse regole valgono per i file e per la risposta del servizio privato.
- I nuovi prompt usano `@TESTO` per separare la lettura dal titolo. Il lettore riconosce anche le risposte precedenti. [Guida e limiti](docs/CHATGPT.md#controllare-le-righe-finali-di-una-tappa).
- Resta attivo il controllo delle quantità, delle soluzioni e degli aiuti. Codice versione 17, schema Room invariato.

## 0.13.1-alpha — Verifica delle risposte guidate

- Le tappe guidate di Lumina Script 2 riconoscono le chiusure finali unite, gli spazi invisibili fra marcatori e i separatori Unicode.
- La [verifica manuale](docs/CHATGPT.md#controllare-le-righe-finali-di-una-tappa) mostra conteggi, ultime righe e correzioni prima di salvare il passaggio. È possibile provare le attività o tornare al testo originale.
- Nuove indicazioni per risposte troncate, chiusure fuori posizione o ripetute e numeri degli aiuti mancanti.
- Codice versione 16, schema Room invariato. [Verifiche della 0.13.1](docs/testing/RESULTS.md).

## 0.13.0-alpha — Completamento delle avventure

- I prompt di Testo AI distinguono il materiale completo dall’indice, includono un riepilogo delle quantità e si possono salvare in formato testo.
- Il docente può recuperare un indice, generare il materiale mancante, verificare la risposta e riempire solo le tappe vuote. Disponibile anche una richiesta di ripasso sulle letture della tappa.
- La scheda ChatGPT mostra il passaggio corrente, il prossimo prompt e i conteggi cumulativi. Il protocollo del servizio rimane Lumina Script 2.
- Aggiunti [indice](domain/src/test/resources/Verga-indice.txt), [prompt](docs/schema/Verga.prompt.txt) e [avventura completa su Giovanni Verga](domain/src/test/resources/Verga.json) per la terza media.
- Codice versione del pacchetto 15, schema Room invariato. [Verifiche della 0.13.0](docs/testing/RESULTS-0.13.0.md).

## 0.12.0-alpha — Testo AI in JSON e Cestino delle avventure

- Nuovo formato [lumina-didattica-1](docs/TESTO-AI-JSON.md) con prompt, schema esportabile e importazione da file o appunti senza correzioni implicite. Disponibili sette ambiti, controlli per tappa e conferma della bozza completa.
- Aggiunta [avventura su Manzoni](domain/src/test/resources/Manzoni.json). I file Script 2 e lumina-authoring-1 si aprono con **Formati precedenti**.
- Il confronto fra domande conserva operatori matematici e separatori decimali.

- In Percorsi il docente può spostare nel Cestino bozze e avventure pubblicate o archiviate. Il Cestino permette di ripristinare ogni avventura o confermarne l’eliminazione definitiva.
- Il comando di cancellazione diretta in Azzeramenti è stato sostituito da un collegamento al Cestino. Sessioni e assegnazioni dei percorsi rimossi restano sospese fino al ripristino.
- Migrazione Room 2→3 e salvataggio dello stato del Cestino nel backup cifrato. [Guida per il docente](docs/TEACHER.md#cestino-delle-avventure) e [verifiche della 0.12](docs/testing/RESULTS-0.12.md).

## 0.11.0-alpha — Avventure con ChatGPT

- L’Officina riceve testo condiviso tramite Android, chiede il PIN e lascia al docente la decisione di verificarlo e salvarlo.
- Progetto persistente con indice, tappe in sequenza, ripresa, anteprima e salvataggio in bozza. Compressione trasparente delle avventure grandi in Room.
- [Servizio HTTPS facoltativo](bridge/README.md) per GPT Actions e per la generazione automatica con OpenAI Responses. Token del dispositivo protetto da Android Keystore.
- [Guida ChatGPT](docs/CHATGPT.md) e [verifiche della 0.11](docs/testing/RESULTS-0.11.md).

## 0.10.0-alpha — Il sentiero e le stelle

- Quiz singoli e multiplayer con azione principale fissa, messaggi scorrevoli e ripresa della risposta registrata. Controlli sulle vecchie sessioni e sulle opzioni di ordinamento.
- Quindici forme animate sul sentiero, con movimento della visuale, pulsante per saltare la sequenza e accesso diretto alle tappe disponibili.
- Costellazioni figurative, quattro elementi, storico degli XP e confronto dei bonus dell’equipaggiamento. Il riepilogo della tappa si collega alla crescita del Custode.
- Pergamene, Grimorio sfogliabile con ricerca e note, preferenze per ridurre movimento e stimoli.
- [Galleria](docs/screenshots/0.10.0/README.md) e [controlli sulla build](docs/testing/RESULTS-0.10.md).

## 0.9.0-alpha — Le Radici dell’Eternità

- Albero della conoscenza esplorabile per profilo, con ingrandimento, movimento fra i rami, nuovi germogli, date dei ripassi e vista a elenco.
- Dieci collezioni da dodici illustrazioni, anteprima dei bonus, Forgia e aperture animate. Le scelte, i prezzi e gli identificativi dell’inventario restano quelli della versione precedente.
- Sigillo trasparente da 80 dp nella barra laterale. Paesaggi e materiali condivisi fra esplorazione, letture, quiz, allenamento, diario, multiplayer e Officina.
- Nuove immagini per gli incantesimi, le carte dei traguardi, la bussola del Custode e le missioni.
- [Guida illustrata](docs/screenshots/0.9.0/README.md) e [controlli sulla build](docs/testing/RESULTS-0.9.md).

## 0.8.0-alpha — I Regni viventi

- Sei forzieri con scelta visibile prima della spesa, 120 oggetti, dieci set, otto spazi, Forgia e reliquie per avventura.
- Custodi con tre forme, rituali rivedibili, Santuario con confronto dei ritratti e zoom e dieci incantesimi.
- Introduzione saltabile, effetti atmosferici, medaglione in viaggio sul sentiero, turni multiplayer animati e sfide narrative. Albero interattivo in Progressi.
- Costi e regole per profilo nell’Officina. Lumina Script 2 riconosce il marcatore facoltativo `@RELIQUIA`.
- Nove effetti sonori aggiunti. Il catalogo offline comprende ora 88 tracce.
- [Guida a Tesori e Custodi](docs/TESORI.md).

## 0.7.0-alpha — Lumina Script 2

- Il docente può chiedere un indice, un Regno, un’avventura, un capitolo, una tappa, letture o quiz con obiettivi, quantità, livelli e indicazioni per due giocatori.
- Importazione di testo UTF-8 da file o appunti. Il formato di scambio usa marcatori leggibili e mantiene la compatibilità con il JSON precedente.
- Anteprima, confronto tra quantità richieste e rilevate, correzione di singole attività, richiesta di riparazione per un quiz e salvataggio parziale con conferma.
- Salvataggio delle bozze con controllo del PIN e dei conflitti. Restano separate dalle versioni pubblicate.
- [Guida e percorso di prova su Manzoni](docs/SCRIPT.md).

## 0.6.1-alpha — Paesaggi di Lumina

- I Giardini della conoscenza fanno da sfondo ad Avventura. La Biblioteca arcana accompagna l'inserimento del PIN docente.
- Sul tablet in orizzontale, la Cittadella delle stelle rimane ferma dietro le voci del menu laterale.
- La mappa ha un panorama continuo dietro il sentiero, con movimento lento e dissolvenza reversibile tra ambientazioni.
- La velatura si adatta al tema. Focus e contrasto elevato mantengono lo sfondo uniforme.

## 0.6.0-alpha — Libreria sonora

- Il tema di Lumina riprende il motivo Re–La–Sol–Fa–Mi–Re con archi, flauto, arpa, corni, timpani e coro sintetico senza parole.
- La libreria offline offre 6 brani, 10 atmosfere e 63 effetti. L'Officina consente ricerca, anteprima, importazione e scelta dei suoni per tappa, capitolo, ambientazione, Custode ed evento.
- I profili conservano i volumi di musica, ambienti, effetti e voce. L'audio parte spento. La modalità Focus e la lettura vocale riducono le distrazioni.
- L'archivio separato `.luminasound` include associazioni e file personali. Il [manuale](docs/audio/README.md) descrive importazione e ripristino.

## 0.5.0-alpha — 2026-12-14

- Direzione cinematografica comune a tutte le sezioni, con nuovi pannelli, pulsanti, icone, colori e titoli.
- Cinque Custodi con tre stadi illustrati, dieci ambientazioni, sedici oggetti e nuovo emblema Android.
- Ambientazioni collegate alle impostazioni dei capitoli; mappa con elementi lazy per percorsi lunghi.
- Decodifica asincrona delle regioni degli atlanti, campionamento e cache limitata, funzionamento offline.
- Preferenze di accessibilità conservate; schermate di lettura uniformi e decorazioni ridotte in Focus/contrasto elevato.
- Scenari di verifica grafica per ritratti, lettura chiara/scura e testo al 160%; acquisizioni delle schermate reali in CI.

## 0.4.1-alpha — 2026-12-13

- Importazione AI: compatibilità con escape Markdown degli array e nuclei espressi per nome, con avvisi sulle definizioni mancanti.
- Analisi fuori dal thread UI, campo di incollaggio limitato in altezza e risultato in una finestra esplicita.
- Prompt con JSON Schema, contratto rigoroso e un esempio completo di riferimenti concettuali.
- Regressioni su formato Manzoni, conservazione dei testi, errori strutturali e anteprima/salvataggio UI con lettura lunga.

## 0.4.0-alpha — 2026-12-13

- Officina: reset di percorso/profilo, ripristino Android completo, eliminazione dei percorsi e cambio Custode protetto.
- Soluzioni consultabili, revisione, nuovi tentativi conservati e avanzamento per completamento.
- Prompt e importazione AI offline a livelli multipli, letture con obiettivo flessibile di lunghezza.
- Multiplayer con ospite temporaneo, quiz distinti, turni, riepilogo e sessione persistente.
- Rimosse le proposte iniziali delle guerre mondiali. Dati preesistenti conservati.
- Migrazione database 1→2 senza reset dei dati.

# Changelog

## 0.3.0-alpha — 2026-12-09

- Due avventure nel Regno Storia: Prima guerra mondiale; dopoguerra e Seconda guerra mondiale. Tutte le dieci famiglie di attività, 30 tappe, ripassi cumulativi, nuclei, aiuti e missioni.
- Libreria dei percorsi nell’Officina e pacchetti importabili; ogni inserimento crea una bozza indipendente.
- Cambio del Custode dalla sua sezione e durante le prove, con pausa e conservazione di nome personalizzato, dati e premi.
- Salva ed esci attende la scrittura; riferimenti concettuali fra capitoli supportati anche dall’editor.
- Configurazione di firma stabile, blocco della pubblicazione CI senza secrets e test di aggiornamento in-place. I limiti del passaggio dalla vecchia firma debug sono espliciti in docs/UPDATES.md.

## 0.2.0-alpha — 2026-12-08

- Catalogo iniziale vuoto; demo sui vulcani facoltativa e modificabile dall’Officina.
- Menu condivisi Regno/Avventura in Avventura, Mappa, Allenamento, Grimorio e Progressi.
- Pubblicazione con scelta dei profili e aggiornamento atomico delle assegnazioni; bozze separate e storico conservato.
- Trasferimento dei completamenti per tappe invariate dopo rinomina e riordino; sessioni avviate coerenti con la propria versione.
- Editor missioni con titoli, descrizioni, sei obiettivi, quantità, cristalli, duplicazione e attivazione. Contatori per profilo/percorso e premi giornalieri unici.
- Rimozione delle assegnazioni dall’Officina senza cancellare progressi; nessun percorso assegnato implicitamente ai nuovi profili.
- Formato `.lumina` schema 2 con importazione retrocompatibile dello schema 1. Database SQL invariato.

## 0.1.0-alpha — 2026-12-08

Primo incremento nativo Android: ciclo editor/pubblicazione/assegnazione/apprendimento, PIN locale, profili, versioni, dieci famiglie di attività, transazioni, primi sistemi adattivi e RPG, sette tappe demo. Asset originali vettoriali iniziali, documentazione e pipeline GitHub Actions.

Questa versione non completa la specifica funzionale 1.0. Il registro delle funzionalità mancanti è in ROADMAP.md e docs/REQUIREMENTS.md.
