# Lumina Script 2 · Preparare lezioni con un assistente esterno

Lumina Script 2 è il formato di **ChatGPT → Progetto guidato**. Per importare un testo già pronto scegli **ChatGPT → Importa o incolla → Formati precedenti**. Per il formato JSON consulta la [guida al JSON didattico](TESTO-AI-JSON.md).

## Prova in pochi minuti

1. Scarica [Manzoni.txt](https://github.com/CodingCat92/Lumina/releases/download/v0.8.0-alpha/Manzoni.txt) sul tablet. Puoi anche [leggere il testo completo](../domain/src/test/resources/Manzoni.txt).
2. Apri **Officina del docente → ChatGPT → Importa o incolla → Formati precedenti** con il PIN e seleziona **Avventura completa**.
3. In **Configura struttura e didattica** indica un capitolo, due tappe, una lettura e quattro quiz per tappa. Per due giocatori attiva **Multiplayer** e indica due quiz a testa. Lascia disattivato il conteggio per tipologia perché le due tappe hanno combinazioni diverse.
4. Tocca **Apri file .txt o .json** e scegli il file. Se l’Officina si blocca dopo il passaggio al selettore Android, inserisci di nuovo il PIN. In alternativa incolla tutto il testo.
5. Premi **Controlla e mostra anteprima**. Sono attesi un’avventura, un capitolo, due tappe, due letture, otto quiz, otto soluzioni e 32 aiuti. Eventuali avvisi sulla lunghezza delle letture lasciano il testo intatto.
6. Apri l’anteprima, prova le domande ed esci. Tocca **Salva come bozza** e **Conferma**. In **Percorsi** puoi modificare la bozza, pubblicarla e assegnarla ai profili. Fino alla pubblicazione gli alunni continuano a vedere i contenuti assegnati in precedenza.

Il file è un breve esempio sul romanzo storico e le edizioni dei *Promessi sposi*. Puoi eliminarlo come qualunque altra bozza. Il catalogo iniziale rimane vuoto.

## Progettare un percorso

| Selezione | Cosa chiedi all’assistente | Dove finisce il lavoro |
| --- | --- | --- |
| Regno | Più avventure di una materia | Nuove bozze con la stessa materia |
| Avventura | Un percorso completo | Una nuova bozza |
| Indice | Soltanto struttura e titoli | Una o più bozze da completare |
| Capitolo | Un capitolo con le sue tappe | Avventura selezionata |
| Tappa | Un blocco di letture e quiz | Capitolo selezionato |
| Letture | Una o più schermate informative | Prima dei quiz della tappa selezionata |
| Quiz | Una o più domande chiuse | Nella tappa selezionata |

Indica l’argomento e apri le impostazioni. Puoi specificare classe, obiettivi, prerequisiti, difficoltà, linguaggio, operazioni cognitive, contenuti da includere o escludere, frequenza del ripasso e quantità. Ogni tappa ha un gruppo di letture seguito dal gruppo di domande. Le righe sono interruzioni esplicite nel testo. L’andata a capo automatica del tablet dipende dalla dimensione dei caratteri.

Tocca **Copia prompt** e incollalo nell’assistente scelto. Riporta in Lumina soltanto la risposta. Il controllo in **ChatGPT → Importa o incolla** funziona offline. Per la generazione in sequenza usa [ChatGPT → Progetto guidato](CHATGPT.md). Prima di incollare il prompt all’esterno, controlla il contesto didattico incluso, soprattutto le letture e le domande già presenti. Evita dati identificativi degli alunni.

### Un capitolo alla volta

Per progetti lunghi, comincia da **Solo indice**. Controlla l’elenco, scegli **Approva e salva indice** e modifica la struttura in **Percorsi**. Torna in **ChatGPT → Importa o incolla** e usa **Sviluppa per capitoli** o **Sviluppa per tappe**. Puoi sempre selezionare la destinazione manualmente. Il prompt tiene conto dei titoli e dei nuclei già presenti. Se scegli di sviluppare un capitolo ancora vuoto dell’indice, il numero di tappe e i titoli vengono da quel capitolo.

Controlla il percorso di destinazione nella conferma. **Sostituisci** rimpiazza l’intero elemento selezionato nella bozza. In modalità **Quiz** sostituisce tutti i quiz della tappa. Per correggere una sola domanda prima del salvataggio, usa il centro di validazione. Se la bozza è cambiata dopo l’anteprima, ripeti il controllo.

### Reliquia di fine avventura

Per **Regno**, **Avventura** o **Indice**, attiva **Proponi una reliquia per ogni avventura** prima di copiare il prompt. Subito dopo ciascuna riga `@AVVENTURA` e prima del primo capitolo puoi inserire una sola riga come questa.

```text
@RELIQUIA La piuma di Lucia | Ricorda il coraggio di chi difende la propria libertà. | Crescita
```

I tre campi obbligatori sono nome, breve storia e una caratteristica fra Intelligenza, Impegno, Concentrazione e Crescita. Escludi punteggi e prezzi. Controlla il risultato in **Percorsi → Struttura**, scegli rarità e illustrazione e pubblica il percorso. La [guida ai Tesori](TESORI.md) spiega quando si riceve la reliquia.

### Due giocatori

Il numero di quiz è per persona. Con tre quiz a testa, il prompt richiede sei domande diverse per tappa. Nel menu **Officina → Multiplayer** seleziona il percorso pubblicato e assegnato, le tappe, il numero per giocatore e il Custode dell’ospite. L’app ordina i quiz per difficoltà e tipo e li distribuisce alternativamente. Esclude i duplicati testuali normalizzati. Controlla che i quesiti siano comparabili e che uno non suggerisca la risposta all’altro.

## Se la risposta contiene errori

- **Testo non leggibile**. Leggi il messaggio, correggi la riga indicata quando disponibile oppure usa **Copia richiesta di correzione** nella stessa conversazione con l’assistente. Se la risposta è troncata, verifica anche l’ultima tappa.
- **Quantità diversa o aiuti incompleti**. Il riepilogo confronta richiesti e rilevati. Il centro mostra gli avvisi. Correggi o accetta lo scostamento prima della pubblicazione.
- **Soluzione assente, scelta inesistente o domanda duplicata**. Apri **Centro di validazione → Modifica o ripara quiz**. Correggi nell’editor oppure scegli **Ripara con AI → Copia prompt di riparazione**. Al ritorno, incolla soltanto il quiz dello stesso tipo, premi **Verifica la correzione**, controlla le risposte e scegli **Applica correzione**. L’app conserva gli altri elementi. Ripetere il controllo mantiene le correzioni applicate.
- **Salvataggio parziale**. Puoi salvare le attività valide quando la struttura è leggibile e non stai sostituendo contenuti. Le attività errate restano fuori dalla bozza. **Copia originale con attività escluse** recupera il testo originale dell’ultimo salvataggio parziale finché rimane in memoria. Se mancano intere tappe, completale prima di pubblicare.

Conserva una copia del file originale. Testo in lavorazione e correzioni in memoria possono andare persi se Android termina il processo. Cambiare ambito o tornare al testo originale annulla le correzioni locali. Solo il salvataggio della bozza rende il lavoro persistente.

## Formato di scambio

Il prompt chiede un marcatore per riga. Dalla 0.13.2 il lettore ricompone anche marcatori e alternative uniti dagli appunti. Il nuovo marcatore `@TESTO` distingue il testo dal titolo della lettura. Restano leggibili le letture precedenti con il titolo e il corpo su righe diverse. [Esempio e limiti del recupero](CHATGPT.md#controllare-le-righe-finali-di-una-tappa).

Per un quiz singolo, seleziona **Quiz** e una tappa contenente la lettura di riferimento. Una risposta completa può essere

```text
@LUMINA 2
@QUIZ In quale città nacque Alessandro Manzoni?
A) Roma
B) Milano
C) Firenze
D) Napoli
@SOLUZIONE B
@SPIEGAZIONE Alessandro Manzoni nacque a Milano nel 1785.
@AIUTO 1 Cerca la frase sulla nascita.
@AIUTO 2 La città si trova in Lombardia.
@AIUTO 3 Individua il nome della città vicino alla data 1785.
@AIUTO 4 La biografia indica Milano come città natale.
@CONCETTO Biografia
@DIFFICOLTA 1
@FINE_QUIZ
@FINE_LUMINA
```

Per una scelta multipla usa `@QUIZ_MULTIPLO` e almeno due risposte, come `@SOLUZIONE A,C`. Per `@VERO_FALSO` ometti le opzioni e usa `@SOLUZIONE VERO` oppure `@SOLUZIONE FALSO`. Difficoltà da 1 a 3. Una lettura comincia con `@LETTURA titolo`, prosegue con il corpo dalla riga successiva e termina con `@FINE_LETTURA`. Un concetto può avere la forma `@CONCETTO nome | definizione`. Per la gerarchia completa consulta il [file di esempio](../domain/src/test/resources/Manzoni.txt).

Lumina riconosce anche il JSON precedente `lumina-authoring-1`. I pacchetti di trasferimento e i backup si aprono con gli [strumenti dedicati](PACKAGES.md). Per i file di testo usa UTF-8 e al massimo due milioni di caratteri. Per testi lunghi, preferisci il file agli appunti.

Il controllo recupera alcune differenze di formattazione e chiusure mancanti. Una soluzione parziale non viene completata per ipotesi. La validazione verifica i riferimenti e la struttura. Il docente verifica i fatti, il significato delle soluzioni e la coerenza con le letture.

## Proposte di immagini

Per accompagnare una lettura inserisci questo blocco dopo i concetti e prima di `@FINE_LETTURA`.

```text
@IMMAGINE
@TITOLO Il ciclo dell’acqua
@TIPO Schema illustrato
@POSIZIONE SOTTO
@DESCRIZIONE Mostra il mare, le nuvole, la montagna e un fiume. Usa frecce distinte per evaporazione, condensazione, precipitazioni e ritorno al mare.
@FINE_IMMAGINE
```

Per una mappa finale sposta il blocco subito prima di `@FINE_TAPPA`, fuori dall’ultimo quiz, e scegli `@POSIZIONE RIEPILOGO`. Per avventure, capitoli e tappe puoi indicare `SOPRA`, `SOTTO` oppure `MAPPA`. Per le letture puoi indicare anche `GRIMORIO`. In un quiz inserisci il blocco dopo la difficoltà e prima di `@FINE_QUIZ` o `@FINE_ABBINAMENTO`. Usa `SOPRA` o `SOTTO`. Solo se il quesito richiede di osservare la figura aggiungi `@NECESSARIA SI`.

Le righe facoltative `@DIDASCALIA` e `@ALT` preparano la didascalia e il testo alternativo. Evita ID, URL e dati binari. [Associa i file locali nella bozza](TEACHER.md#immagini-e-mappe). Le proposte facoltative non assegnate non appaiono agli alunni. Una figura necessaria al quiz va completata prima di pubblicare.

## Abbinamenti in Lumina Script 2

Per provare questo esempio seleziona **Quiz** e una tappa con una lettura che introduce il concetto *Capitale*. Chiedi un solo abbinamento con due coppie. Nel progetto guidato inserisci il blocco da `@ABBINAMENTO` a `@FINE_ABBINAMENTO` dopo le letture, dentro la tappa richiesta.

```text
@LUMINA 2
@ABBINAMENTO Collega ogni paese alla sua capitale.
@COPPIA Italia | Roma
@COPPIA Francia | Parigi
@SPIEGAZIONE Il governo italiano ha sede a Roma. Quello francese ha sede a Parigi.
@AIUTO 1 Cerca nella lettura le città in cui hanno sede i governi.
@AIUTO 2 La capitale italiana è attraversata dal Tevere.
@AIUTO 3 Parigi si trova sulla Senna, in Francia.
@AIUTO 4 Abbina Italia a Roma e Francia a Parigi.
@CONCETTO Capitale
@DIFFICOLTA 1
@FINE_ABBINAMENTO
@FINE_LUMINA
```

Ogni riga `@COPPIA` contiene una relazione corretta. Separa i due elementi con una sola barra verticale e usa ogni termine una sola volta nella sua colonna. Le coppie forniscono già la soluzione, quindi ometti `@SOLUZIONE`. Chiudi l’attività con `@FINE_ABBINAMENTO`. In anteprima l’intero blocco vale un quiz, una soluzione e quattro aiuti.

Per due giocatori prepara due blocchi consecutivi sullo stesso concetto, con la stessa difficoltà e coppie diverse. Puoi riutilizzare la consegna. Cambiare soltanto l’ordine delle coppie o il testo della consegna produce un duplicato.
