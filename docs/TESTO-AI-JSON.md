# Da un file JSON a un’avventura

Il docente può creare un’avventura con un assistente esterno e importarla in Lumina senza configurare una chiave API. La preparazione del prompt, il controllo e il salvataggio funzionano offline. Solo il testo che scegli di condividere passa all’assistente esterno. Evita nomi degli alunni e informazioni riservate, anche nelle letture che usi come contesto.

## Prima prova con un file pronto

1. Scarica [Manzoni.json](https://github.com/CodingCat92/Lumina/releases/download/v0.12.0-alpha/Manzoni.json) sul tablet. Puoi anche leggere il [file nel repository](../domain/src/test/resources/Manzoni.json).
2. Apri **Officina del docente → Testo AI → JSON rigoroso**. Scegli **Avventura**. L’esempio usa i valori iniziali di un capitolo con tre tappe, due letture da circa cento parole e cinque quiz per tappa, quattro opzioni per le domande a scelta. Lascia disattivati multiplayer e reliquia.
3. Tocca **Apri file .json** e seleziona il documento. Reinserisci il PIN al ritorno dal selettore Android. Se c’è già un testo, conferma la sostituzione solo se desideri scartarlo.
4. Tocca **Controlla e mostra anteprima**. Per questo esempio vedrai 3 tappe, 6 letture, 15 quiz e 60 aiuti. Controlla i contenuti, le risposte corrette e le spiegazioni.
5. Con **Salva come bozza → Conferma** crei il materiale nell’Officina. Apri **Percorsi** per modificarlo, pubblicarlo e assegnarlo ai profili. L’importazione da sola non modifica i percorsi assegnati.

La schermata seguente mostra la prova con una tappa di Storia e il confronto delle quantità disattivato.

![Testo AI dopo il controllo del JSON di Storia](screenshots/0.12.0/app-testo-json.webp)

## Preparare un file nuovo

Scegli l’ambito, indica l’argomento e apri **Configura struttura e didattica**. Imposta i destinatari, gli obiettivi e le quantità. **Copia prompt** include già il JSON Schema esatto per la richiesta. Se l’assistente gestisce allegati puoi usare anche **Salva schema JSON**. Il [file di esempio con le impostazioni iniziali](schema/lumina-didattica-1.schema.json) vale per **Avventura**. Il file `lumina-didattica-1.schema.json` descrive le regole e si invia all’assistente. Il file da importare è la sua risposta `lumina.json`, con i contenuti effettivi. Puoi anche incollare direttamente l’oggetto JSON.

### Esempio per una terza media

Per vedere esattamente cosa riceve l’assistente, apri il [prompt su Manzoni](schema/Manzoni.prompt.txt). Puoi copiarlo per intero in una conversazione e confrontare il file che ottieni con [l’esempio verificato](../domain/src/test/resources/Manzoni.json). La storia e le domande possono cambiare. Lo schema richiede sempre un capitolo con tre tappe, due letture e cinque quiz per tappa. Per cambiare questi numeri genera un nuovo prompt nell’Officina. Cambiare soltanto i numeri nella consegna lascerebbe nello schema i valori precedenti.

### Scegliere quanto materiale creare

| Ambito | Campi nella radice oltre a `formato` e `ambito` | Cosa ottieni |
|---|---|---|
| Regno | `materia`, `avventure` | Più avventure nella stessa materia |
| Avventura | `materia`, `avventure` | Una sola avventura completa |
| Indice | `materia`, `avventure` | Capitoli e titoli delle tappe, da sviluppare prima di pubblicare |
| Capitolo | `capitolo` | Un capitolo da inserire o sostituire nella bozza |
| Tappa | `tappa` | Una tappa con letture e quiz |
| Letture | `letture` | Letture per la tappa selezionata |
| Quiz | `quiz` | Domande sui concetti delle letture già inserite nella tappa |

Per un corso molto lungo puoi approvare prima l’**Indice**, poi sviluppare un capitolo alla volta. Seleziona la destinazione prima di copiare il prompt per una parte del corso. Controlla la scelta fra aggiunta e sostituzione. Se la bozza cambia dopo l’anteprima, ripeti il controllo.

## Regole di lumina-didattica-1

- Il documento UTF-8 contiene un unico oggetto, con `"formato":"lumina-didattica-1"` e `ambito` esattamente come nella tabella. Niente testo esterno, blocchi Markdown, commenti, chiavi duplicate o virgole finali. Il limite è di due milioni di caratteri UTF-16. Per un file troncato chiedi l’elemento completo, eventualmente in un ambito più piccolo.
- Tutti i campi previsti sono obbligatori. Non si aggiungono ID, regole, premi, dati di profilo o campi extra. Lumina genera gli identificativi e collega le soluzioni alle alternative. Se è attiva la reliquia, servono titolo, storia e caratteristica fra quelle ammesse.
- Ogni capitolo ha un titolo, uno degli ambienti disponibili, una narrazione e le tappe. Ogni tappa completa presenta prima le letture con titolo, testo, concetto e definizione per il Grimorio, poi i quiz. Un concetto ripetuto nello stesso capitolo mantiene esattamente lo stesso nome e la stessa definizione.
- Per un quiz servono domanda, opzioni distinte, soluzioni, spiegazione, quattro aiuti diversi e progressivi, nome esatto del concetto della lettura e difficoltà intera da 1 a 3. Le posizioni nelle soluzioni partono da **1**. Scrivi `[2]` per la seconda opzione. Per due risposte, ad esempio la prima e la terza, scrivi `[1,3]`.
- `SINGOLA` prevede una sola risposta. `MULTIPLA` richiede almeno due risposte corrette e almeno una errata. `VERO_FALSO` prevede sempre `["Vero","Falso"]` in quest’ordine, con `[1]` per vero e `[2]` per falso. I quiz per due giocatori arrivano in coppie distinte sullo stesso concetto con tipo e difficoltà uguali.

**Verifica anche le quantità richieste** è attivo all’apertura. Impone i numeri per ogni elemento e, se configurata, la ripartizione tra tipi di quiz. Per un documento preparato con quantità diverse puoi modificare i valori o disattivare il confronto. Restano obbligatori i campi, i tipi, le soluzioni valide, i riferimenti e la struttura dell’ambito. La lunghezza delle letture è sempre indicativa e il testo viene conservato.

## Se il controllo si ferma

Per un errore di sintassi Lumina indica riga e colonna. Per un campo errato mostra il percorso. In `$.avventure[0].capitoli[0].tappe[2].quiz[4].soluzioni` gli indici tra parentesi partono da zero, quindi va controllata la soluzione del quinto quiz della terza tappa del primo capitolo. Usa **Copia richiesta per l’AI** nella finestra o **Copia richiesta di correzione** sotto il testo. Incollala nella stessa conversazione, importa il documento corretto e ripeti il controllo. Finché resta un errore non viene salvata alcuna parte del JSON.

Lo schema verifica la forma del documento. L’app controlla anche i riferimenti tra i campi, le quantità e le duplicazioni. Nessun prompt garantisce che l’assistente segua le istruzioni o che le informazioni siano vere. Prima della pubblicazione verifica l’accuratezza dei testi e la pertinenza delle soluzioni.

Per vecchi documenti `lumina-authoring-1` e [Lumina Script 2](SCRIPT.md) scegli **Formati precedenti**. La scheda [ChatGPT](CHATGPT.md) mantiene il proprio protocollo per la generazione a più passaggi. I [pacchetti .lumina e i backup](PACKAGES.md) restano in **Trasferimenti**.
