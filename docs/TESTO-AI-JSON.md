# Da un file JSON a un’avventura

Il docente può creare un’avventura con un assistente esterno e importarla in Lumina senza configurare una chiave API. La preparazione del prompt, il controllo e il salvataggio funzionano offline. Solo il testo che scegli di condividere passa all’assistente esterno. Evita nomi degli alunni e informazioni riservate, anche nelle letture che usi come contesto.

| Se vuoi… | Scegli nell’Officina |
|---|---|
| Ricevere da subito lezioni e quiz in un solo file | **ChatGPT → Importa o incolla → JSON rigoroso → Avventura completa** |
| Prima decidere i titoli delle tappe | **ChatGPT → Importa o incolla → JSON rigoroso → Solo indice** |
| Riempire le tappe vuote di una bozza salvata | **ChatGPT → Importa o incolla → JSON rigoroso → Completa avventura** |
| Aggiungere domande sulle letture di una tappa | **ChatGPT → Importa o incolla → JSON rigoroso → Genera ripasso** |
| Sviluppare un progetto lungo in più scambi e riprenderlo in seguito | [**ChatGPT → Progetto guidato**](CHATGPT.md) |

## Recuperare un indice

Se il testo contiene una serie di `@TAPPA` immediatamente seguite da `@FINE_TAPPA`, mancano le attività. La stessa situazione può presentarsi in JSON quando una tappa contiene soltanto un titolo o i due elenchi vuoti. Puoi provare l’intera procedura con i file di esempio.

1. In **Officina del docente → ChatGPT → Importa o incolla → JSON rigoroso** seleziona **Avventura completa**. Per questa prova usa due letture, cinque quiz e quattro alternative per domanda a scelta. Lascia disattivati multiplayer e reliquia.
2. Incolla [l’indice di Verga](../domain/src/test/resources/Verga-indice.txt) e tocca **Controlla e mostra anteprima**. Anche se l’indice è tutto su una riga, Lumina riconosce due capitoli e sei tappe. La finestra mostra 0/6 tappe complete, 0/12 letture, 0/30 quiz e 0/120 aiuti. Le quantità sono calcolate sulle tappe trovate.
3. **Genera prompt di completamento** copia la richiesta e prepara il campo per la risposta. In alternativa, **Salva come indice → Conferma** conserva la struttura in Percorsi. Per riprenderla vai in **Completa avventura**, scegli la bozza e genera il prompt. Salva prima di chiudere l’app se vuoi conservare il lavoro.
4. Invia [il prompt](schema/Verga.prompt.txt) all’assistente. Se preferisci un allegato, usa **Salva prompt .txt** e reinserisci il PIN al ritorno dal selettore Android. Puoi saltare l’invio e usare direttamente la [risposta di esempio Verga.json](https://github.com/CodingCat92/Lumina/releases/download/v0.13.0-alpha/Verga.json).
5. Carica la risposta con **Apri file .json**, reinserisci il PIN e tocca **Controlla e mostra anteprima**. Verifica le nuove attività. Con **Salva completamento → Conferma** le tappe vuote ricevono le lezioni, mantenendo identificativi e ordine. Per pubblicare serve un’azione separata in Percorsi.

Se vuoi importare direttamente **Verga.json** come avventura nuova scegli **Avventura completa** e imposta **2 capitoli**, **3 tappe per capitolo**, **2 letture da 100 parole** e **5 quiz per tappa**. Per tappa ci sono tre domande a scelta singola, una a scelta multipla e una vero/falso.

### Completamento e ripasso

- Il recupero automatico riguarda una singola avventura in Lumina Script 2 o JSON didattico con tappe vuote. Lo script su una riga deve essere un indice puro e avere tutte le chiusure. Un campo errato o una soluzione mancante in una tappa con attività richiedono la correzione del documento. Le bozze parziali recuperabili conservano il materiale valido, senza scartare attività errate in silenzio.
- Per una bozza esistente scegli **Completa avventura**. La richiesta include solamente i capitoli con tappe vuote e richiede i titoli esatti. Se resta una sola tappa o i capitoli hanno numeri diversi di tappe vuote, Lumina chiede una tappa alla volta. Puoi scegliere questa modalità anche per limitare la lunghezza della risposta. Dopo la conferma di ciascuna tappa chiedi il prompt successivo.
- Per una tappa già iniziata scegli **Letture** o **Quiz** e indica la destinazione. **Genera ripasso** richiede nuovi quiz basati sulle letture della tappa scelta. Serve almeno una lettura associata a un concetto. I quiz vengono aggiunti nella bozza. Il controllo segnala le domande ripetute con lo stesso testo normalizzato. Per gli abbinamenti confronta le coppie anche se cambia la consegna. Verifica personalmente eventuali parafrasi.
- I prompt possono includere letture, narrazione e concetti. Controlla cosa condividi. Il file di prompt e lo schema sono destinati all’assistente. Il file JSON con i contenuti è destinato a Lumina.

## Prima prova con un file pronto

1. Scarica [Manzoni.json](https://github.com/CodingCat92/Lumina/releases/download/v0.13.0-alpha/Manzoni.json) sul tablet. Puoi anche leggere il [file nel repository](../domain/src/test/resources/Manzoni.json).
2. Apri **Officina del docente → ChatGPT → Importa o incolla → JSON rigoroso**. Scegli **Avventura completa**. L’esempio usa i valori iniziali di un capitolo con tre tappe, due letture da circa cento parole e cinque quiz per tappa, quattro opzioni per le domande a scelta. Lascia disattivati multiplayer e reliquia.
3. Tocca **Apri file .json** e seleziona il documento. Reinserisci il PIN al ritorno dal selettore Android. Se c’è già un testo, conferma la sostituzione solo se desideri scartarlo.
4. Tocca **Controlla e mostra anteprima**. Per questo esempio vedrai 3 tappe, 6 letture, 15 quiz e 60 aiuti. Controlla i contenuti, le risposte corrette e le spiegazioni.
5. Con **Salva come bozza → Conferma** crei il materiale nell’Officina. Apri **Percorsi** per modificarlo, pubblicarlo e assegnarlo ai profili. L’importazione da sola non modifica i percorsi assegnati.

La schermata seguente mostra la prova con una tappa di Storia e il confronto delle quantità disattivato.

![Verifica del JSON di Storia nella versione 0.13.0](screenshots/0.13.0/app-testo-json.webp)

## Preparare un file nuovo

Scegli l’ambito, indica l’argomento e apri **Configura struttura e didattica**. Imposta i destinatari, gli obiettivi e le quantità. **Copia prompt** e **Salva prompt .txt** includono già il JSON Schema esatto per la richiesta. Se l’assistente gestisce allegati puoi usare anche **Salva schema JSON**. Il [file di esempio con le impostazioni iniziali](schema/lumina-didattica-1.schema.json) vale per **Avventura**. Il file `lumina-didattica-1.schema.json` descrive le regole e si invia all’assistente. Il file da importare è la sua risposta `lumina.json`, con i contenuti effettivi. Puoi anche incollare direttamente l’oggetto JSON.

### Che cosa chiedere all’assistente

Per esempio, per una nuova avventura puoi scrivere in **Argomenti e obiettivi** *Giovanni Verga e il Verismo. Nel primo capitolo accompagna la classe dalla vita dell’autore alla scoperta del narratore verista. Nel secondo fai applicare queste idee a Rosso Malpelo, I Malavoglia e Mastro-don Gesualdo.*

In **Obiettivi** indica un’azione osservabile, come *Distinguere, in una breve scena, il pregiudizio dei personaggi dai fatti narrati*. In **Da includere** puoi chiedere *Un esempio ricavato da ciascuna opera e almeno una domanda che richieda di motivare una scelta attraverso le alternative*. In **Da escludere** puoi indicare *Citazioni non verificate e informazioni necessarie al quiz che mancano nella lettura*. Imposta le quantità nei campi dedicati, così il prompt e lo schema usano gli stessi numeri.

### Esempio per una terza media

Per vedere esattamente cosa riceve l’assistente, apri il [prompt su Manzoni](schema/Manzoni.prompt.txt). Puoi copiarlo per intero in una conversazione e confrontare il file che ottieni con [l’esempio verificato](../domain/src/test/resources/Manzoni.json). La storia e le domande possono cambiare. Lo schema richiede sempre un capitolo con tre tappe, due letture e cinque quiz per tappa. Per cambiare questi numeri genera un nuovo prompt nell’Officina. Cambiare soltanto i numeri nella consegna lascerebbe nello schema i valori precedenti.

### Scegliere quanto materiale creare

| Pulsante | Valore JSON di `ambito` | Altri campi oltre a `formato` e `ambito` | Cosa ottieni |
|---|---|---|---|
| Regno | `Regno` | `materia`, `avventure` | Più avventure nella stessa materia |
| Avventura completa | `Avventura` | `materia`, `avventure` | Una sola avventura completa |
| Solo indice | `Indice` | `materia`, `avventure` | Capitoli e titoli delle tappe, da sviluppare prima di pubblicare |
| Capitolo completo | `Capitolo` | `capitolo` | Un capitolo da inserire o sostituire nella bozza |
| Tappa completa | `Tappa` | `tappa` | Una tappa con letture e quiz |
| Letture | `Letture` | `letture` | Letture per la tappa selezionata |
| Quiz | `Quiz` | `quiz` | Domande sui concetti delle letture già inserite nella tappa |

Per un corso molto lungo puoi approvare prima **Solo indice**, poi sviluppare un capitolo alla volta. Seleziona la destinazione prima di copiare il prompt per una parte del corso. Controlla la scelta fra aggiunta e sostituzione. Se la bozza cambia dopo l’anteprima, ripeti il controllo.

## Regole di lumina-didattica-1

- Il documento UTF-8 contiene un unico oggetto, con `"formato":"lumina-didattica-1"` e `ambito` esattamente come nella tabella. Niente testo esterno, blocchi Markdown, commenti, chiavi duplicate o virgole finali. Il limite è di due milioni di caratteri UTF-16. Per un file troncato chiedi l’elemento completo, eventualmente in un ambito più piccolo.
- Tutti i campi previsti sono obbligatori. Non si aggiungono ID, regole, premi, dati di profilo o campi extra. Lumina genera gli identificativi e collega le soluzioni alle alternative. Se è attiva la reliquia, servono titolo, storia e caratteristica fra quelle ammesse.
- Ogni capitolo ha un titolo, uno degli ambienti disponibili, una narrazione e le tappe. Ogni tappa completa presenta prima le letture con titolo, testo, concetto e definizione per il Grimorio, poi i quiz. Un concetto ripetuto nello stesso capitolo mantiene esattamente lo stesso nome e la stessa definizione.
- Per ogni quiz servono domanda, spiegazione, quattro aiuti diversi e progressivi, nome esatto del concetto della lettura e difficoltà intera da 1 a 3. Per le scelte e il vero/falso aggiungi opzioni distinte e soluzioni. Le posizioni nelle soluzioni partono da **1**. Scrivi `[2]` per la seconda opzione. Per due risposte, ad esempio la prima e la terza, scrivi `[1,3]`.
- `SINGOLA` prevede una sola risposta. `MULTIPLA` richiede almeno due risposte corrette e almeno una errata. `VERO_FALSO` prevede sempre `["Vero","Falso"]` in quest’ordine, con `[1]` per vero e `[2]` per falso. I quiz per due giocatori arrivano in coppie distinte sullo stesso concetto con tipo e difficoltà uguali.

**Verifica anche le quantità richieste** è attivo all’apertura. Impone i numeri per ogni elemento e, se configurata, la ripartizione tra tipi di quiz. Per un documento preparato con quantità diverse puoi modificare i valori o disattivare il confronto. In **Completa avventura** il controllo delle quantità, dei titoli e dell’ordine è sempre attivo. Restano obbligatori i campi, i tipi, le soluzioni valide, i riferimenti e la struttura dell’ambito. La lunghezza delle letture è sempre indicativa e il testo viene conservato.

### Un abbinamento in JSON

Per `ABBINAMENTO` aggiungi `coppie` e ometti `opzioni` e `soluzioni`. Ciascuna coppia contiene due testi, `termine` e `associato`, già collegati correttamente. Usa almeno due coppie senza duplicati in ciascuna colonna.

Questo esempio è un elemento dell’elenco `quiz` per una tappa con il concetto *Capitale*. Imposta due coppie per abbinamento.

```json
{
  "tipo": "ABBINAMENTO",
  "domanda": "Collega ogni paese alla sua capitale.",
  "coppie": [
    {"termine": "Italia", "associato": "Roma"},
    {"termine": "Francia", "associato": "Parigi"}
  ],
  "spiegazione": "Il governo italiano ha sede a Roma e quello francese a Parigi.",
  "aiuti": [
    "Cerca le sedi dei governi.",
    "La capitale italiana è sul Tevere.",
    "La Senna attraversa Parigi, in Francia.",
    "Abbina Italia a Roma e Francia a Parigi."
  ],
  "concetto": "Capitale",
  "difficolta": 1
}
```

## Se il controllo si ferma

Per un errore di sintassi Lumina indica riga e colonna. Per un campo errato mostra il percorso. In `$.avventure[0].capitoli[0].tappe[2].quiz[4].soluzioni` gli indici tra parentesi partono da zero, quindi va controllata la soluzione del quinto quiz della terza tappa del primo capitolo. Usa **Copia richiesta per l’AI** nella finestra o **Copia richiesta di correzione** sotto il testo. Incollala nella stessa conversazione, importa il documento corretto e ripeti il controllo. Finché resta un errore non viene salvata alcuna parte del JSON.

Lo schema verifica la forma del documento. L’app controlla anche i riferimenti tra i campi, le quantità e le duplicazioni. Nessun prompt garantisce che l’assistente segua le istruzioni o che le informazioni siano vere. Prima della pubblicazione verifica l’accuratezza dei testi e la pertinenza delle soluzioni.

Per vecchi documenti `lumina-authoring-1` e [Lumina Script 2](SCRIPT.md) scegli **Formati precedenti**. Per procedere a tappe scegli [ChatGPT → Progetto guidato](CHATGPT.md). I [pacchetti .lumina e i backup](PACKAGES.md) restano in **Trasferimenti**.
