# Creare un’avventura con ChatGPT

Entra in **Officina del docente → ChatGPT → Progetto guidato** con il PIN. Qui costruisci l’avventura in sequenza, prima l’indice e poi una tappa per risposta, usando Lumina Script 2. Puoi provare subito con il tuo ChatGPT. Per far lavorare il tablet su tutte le tappe in automatico serve un servizio privato configurato una volta.

Se vuoi ottenere tutto in un solo file, scegli invece **Officina del docente → ChatGPT → Importa o incolla → JSON rigoroso → Avventura completa** e segui la [guida al JSON didattico](TESTO-AI-JSON.md).

| Obiettivo | Come arriva il testo | Cosa preparare |
|---|---|---|
| Provare subito | Condividi o incolli una risposta per passaggio | Accesso a un assistente esterno. Nessuna chiave API in Lumina |
| Usare il tuo GPT privato | Comunichi l’ID di ogni passaggio. Il GPT deposita la risposta e tu la recuperi | [Servizio HTTPS e GPT con Actions](../bridge/README.md#collegare-il-gpt-privato) |
| Generare tutto dall’app | Dopo la conferma il tablet richiede l’indice e una tappa alla volta | [Servizio HTTPS e API OpenAI](../bridge/README.md#abilitare-lapi-openai-sul-server). Il consumo API ha una fatturazione separata da ChatGPT |

## Un primo viaggio

1. In **Argomento dell’avventura** scrivi, per esempio, *Alessandro Manzoni e I promessi sposi. Parti dal contesto storico e segui le scelte dei personaggi fino alla conclusione.*
2. Apri **Struttura e obiettivi**. Scegli Italiano, terza media e l’obiettivo *Distinguere i fatti storici dalle vicende inventate e motivare le scelte dei personaggi*. Evita i dati degli alunni.
3. Per la prima prova scegli un capitolo con una tappa, due letture da circa 100 parole e cinque quiz. Puoi scegliere fra scelta singola, scelta multipla, vero/falso e abbinamenti. In multiplayer il numero è **per giocatore**. Le letture sono comuni e le domande sono distinte.
4. Tocca **Prepara il progetto**. Questa operazione salva le impostazioni sul tablet. **Leggi richiesta** mostra il testo che puoi inviare. Scegli una delle tre modalità descritte sotto.
5. In **Indice e anteprima** apri un capitolo e prova le tappe pronte. Controlla fonti, date, accuratezza delle soluzioni e coerenza con le letture. Dopo l’ultimo passaggio scegli **Salva come bozza → Conferma**.
6. In **Percorsi** puoi correggere la bozza, pubblicarla e assegnarla ai profili desiderati. Solo il docente può farlo.

### Abbinamenti e scontri nel progetto guidato

Prima di preparare il progetto apri **Struttura e obiettivi → Scegli il numero per tipologia**. Per ottenere cinque quiz per tappa, per esempio, imposta due scelte singole, una multipla, un vero/falso e un abbinamento. Scegli **Coppie per abbinamento** e **Relazione**. Puoi richiedere parole e definizioni, sinonimi, contrari, traduzioni o rapporti di causa ed effetto. Per una traduzione specifica le lingue negli obiettivi.

Un abbinamento con quattro coppie conta come **un quiz**. In multiplayer un abbinamento a testa richiede due esercizi diversi sullo stesso concetto. L’anteprima conta anche gli abbinamenti e le singole coppie. Se l’ultima attività è un abbinamento, prima di `@FINE_TAPPA` deve comparire `@FINE_ABBINAMENTO`. Vedi l’[esempio completo](SCRIPT.md#abbinamenti-in-lumina-script-2).

In **Scontri con i boss** puoi lasciare **Nessuno scontro** oppure scegliere la fine dell’avventura, di ogni capitolo o di ogni tappa. Per più scontri puoi alternare gli avversari o sceglierne uno fisso. Lumina applica queste impostazioni sul dispositivo dopo l’approvazione dell’indice. Puoi modificarle nella bozza.

### Prova immediata con ChatGPT

- Tocca **Copia prompt per l’indice** e invia il testo nella chat. In alternativa tocca **Condividi richiesta**, scegli ChatGPT se compare fra le destinazioni Android e invia il messaggio.
- Riporta la risposta testuale completa da `@LUMINA 2` a `@FINE_LUMINA`. Se il comando Condividi di ChatGPT crea un link alla conversazione, usa **Copia** sul singolo messaggio e incolla il testo in **Risposta di ChatGPT**. Puoi anche aprire un file di testo UTF-8.
- Al rientro sblocca l’Officina. Se hai ricevuto del testo tramite condivisione o con **Apri risposta da file**, scegli **Usa per questo passaggio**. Il testo selezionato sostituisce quello nel campo di risposta.
- Premi **Verifica e mostra anteprima**. Controlla l’elenco dei capitoli e delle tappe, poi premi **Aggiungi al progetto** per confermare l’indice.
- Quando compare **Indice verificato**, usa **Copia prompt per la tappa 1 di …**. Invia la richiesta, riporta la risposta e verifica l’anteprima. Puoi provare le attività, tornare al testo o confermare questa tappa. Ripeti fino ad **Avventura completa**.

### Controllare le righe finali di una tappa

Dalla versione 0.13.2 puoi incollare anche una tappa di Lumina Script 2 che è finita su una sola riga. Avvia la verifica come al solito. Il recupero avviene sul dispositivo, anche quando la risposta arriva da file o dal servizio privato. Non richiede una nuova chiamata al modello.

L’app separa i marcatori riconosciuti, ricostruisce le opzioni in sequenza nello spazio dedicato alla domanda e ordina gli aiuti numerati del singolo quiz. In anteprima trovi i conteggi e gli interventi effettuati. Se il testo è valido puoi toccare **Prova le attività** e poi **Aggiungi al progetto**.

Per distinguere titolo e contenuto anche quando gli appunti perdono gli a capo, il prompt chiede un marcatore `@TESTO` per lettura. Ad esempio, questo è il solo blocco di lettura di una tappa.

```text
@LETTURA Il segreto delle stelle
@TESTO Il Sole è una stella. Nel nucleo avviene la fusione nucleare.
@CONCETTO Stella | Corpo celeste che produce energia attraverso la fusione nucleare.
@FINE_LETTURA
```

Le risposte precedenti restano leggibili. Se il titolo è unito al testo, Lumina cerca l’inizio della prima frase e segnala in anteprima la separazione proposta. Per un brano di più frasi senza un confine riconoscibile può usare il nome del concetto o della tappa come titolo e tenere l’intero brano. Se manca un testo riconoscibile, la tappa rimane in attesa. I capoversi interni persi nella copia non sono sempre recuperabili.

Un caso frequente durante la copia è trovare le tre chiusure sulla stessa riga.

```text
@FINE_QUIZ @FINE_TAPPA @FINE_LUMINA
```

Per le tappe guidate, Lumina riconosce le chiusure finali anche se si toccano o sono separate da spazi invisibili. L’app riconosce anche gli a capo Unicode. La verifica lavora su una copia. Nell’anteprima leggi le eventuali correzioni e fino a tre righe finali riconosciute, con la parte finale delle righe molto lunghe.

```text
@FINE_QUIZ
@FINE_TAPPA
@FINE_LUMINA
```

Per esempio, una tappa del Sistema Solare con una lettura e venti domande deve riportare **Letture 1/1 · Quiz 20/20 · Soluzioni 20/20 · Aiuti 80/80**. Il primo numero indica i marcatori trovati e il secondo quelli richiesti. Anche con i totali corretti, una soluzione inesistente o un titolo diverso da quello dell’indice bloccano l’aggiunta. **Prova le attività** apre una simulazione. Solo **Aggiungi al progetto** salva il passaggio.

| Cosa compare | Come intervenire |
|---|---|
| Chiusure separate nell’anteprima | Controlla i conteggi e le attività. Puoi confermare senza modificare il testo originale. |
| `@FINE_LUMINA` presente ma fuori posizione | Dopo la ricostruzione rimangono marcatori fuori ordine. Controlla le ultime righe riconosciute e verifica se ci sono contenuti dopo la chiusura. |
| Manca `@FINE_LUMINA` | Usa l’ultima riga e il marcatore indicati per confrontare la copia con la risposta originale. Se il modello ha interrotto la generazione, richiedi di nuovo la tappa completa. |
| Chiusura doppia o fuori ordine | Controlla la riga segnalata. Rimuovi solo eventuali duplicati e verifica la sequenza. |
| Aiuto mancante o soluzione errata | **Correggi il testo** riapre la risposta originale. Cerca il quiz indicato e correggilo prima di verificare nuovamente. |

Questa è la finestra acquisita durante la prova Android. La tappa delle tabelline usa due letture e cinque quiz. Le tre chiusure sono state incollate su una sola riga.

![Anteprima della tappa con i conteggi e le tre chiusure separate](screenshots/0.13.1/app-anteprima-tappa.webp)

Gli eventuali numeri di riga si riferiscono al testo ricomposto. Dopo un errore il progetto resta alla stessa tappa. La risposta modificabile resta in memoria durante la sessione. Conservala anche in un TXT se devi chiudere l’app o riavviare il dispositivo. La conferma richiede la stessa risposta e un’autorizzazione docente ancora valida. Dopo una modifica, riapri l’anteprima. La modalità automatica tramite il servizio privato continua a convalidare e salvare ogni passaggio senza aprire un dialogo per ciascuna risposta.

### Se ChatGPT ha restituito solo titoli

Se hai conservato solo il testo dell’indice e vuoi chiedere un file JSON con le attività, usa [il recupero dell’indice in Importa o incolla](TESTO-AI-JSON.md#recuperare-un-indice). Per riprendere la preparazione a tappe torna in **ChatGPT → Progetto guidato**.

Per esempio, per *Giovanni Verga e il Verismo* con due capitoli e tre tappe ciascuno, la prima risposta può contenere questa coppia di righe.

```text
@TAPPA La vita di Giovanni Verga
@FINE_TAPPA
```

In **Primo passaggio · Solo indice** è il risultato atteso. Incolla l’intero indice in Lumina e verificalo. Se è già stato accettato, continua direttamente con il prompt della tappa indicata. Non occorre chiedere nuovamente l’indice.

Con due letture e cinque quiz per tappa vedrai inizialmente **Tappe 0/6 · Letture 0/12 · Quiz 0/30 · Aiuti 0/120**. Dopo la prima tappa verificata i conteggi saranno **1/6, 2/12, 5/30 e 20/120**. Ogni quiz richiede anche soluzione e spiegazione. In tutto sono previste sette richieste, salvo eventuali correzioni. **Salva come bozza** diventa disponibile dopo la sesta tappa.

Se ricevi solo titoli mentre è già indicato il nome della tappa da preparare, controlla il messaggio di errore e usa il prompt di quella tappa. Le tappe convalidate rimangono salvate. Per rivederle usa **Indice e anteprima**.

### Generazione automatica

Il [pacchetto del servizio privato](https://github.com/CodingCat92/Lumina/releases/download/v0.13.1-alpha/Lumina-ponte-0.13.1-alpha.zip) comprende lo stesso codice di [bridge](../bridge/README.md). Occorrono un server HTTPS gestito da te o dalla scuola e un progetto API OpenAI. Il pacchetto contiene le istruzioni per attivare il servizio. Nessun server è preimpostato in Lumina.

1. Dopo l’installazione del servizio apri **Collegamento automatico e GPT privato**. Inserisci l’indirizzo HTTPS senza percorso e il solo valore di `DEVICE_TOKEN`. Scegli **Salva collegamento**. Questo registra la configurazione sul dispositivo. Per verificare la connessione prova il passaggio successivo.
2. Avvia **Genera solo questo passaggio** per l’indice. Controlla l’elenco, poi scegli **Genera tutto il percorso**. Puoi anche partire direttamente con l’intero percorso. Prima di ogni avvio controlla il destinatario e il numero massimo di richieste. Ogni richiesta può essere addebitata in base al modello e alla lunghezza.
3. Resta nella scheda ChatGPT. **Sospendi** mantiene l’ultimo passaggio convalidato. Anche l’uscita, il passaggio in background o il blocco dopo cinque minuti di inattività interrompono la sequenza. Riapri la scheda e scegli nuovamente **Genera tutto il percorso** per le tappe mancanti. Una richiesta già inoltrata può essere addebitata anche se interrompi l’operazione.
4. **Rimuovi collegamento** elimina le credenziali dal tablet. Per disattivare un token smarrito occorre anche cambiarlo sul server. Tieni chiavi API, password, PIN e token fuori dalla chat e dai file dei percorsi.

### GPT privato con Actions

Configura [lo schema e le istruzioni del GPT](../bridge/README.md#collegare-il-gpt-privato) con un token riservato al GPT. In Lumina configura il collegamento con il diverso token del dispositivo. Per ogni passaggio tocca **Prepara richiesta per il GPT → Conferma → Copia messaggio per il GPT**. Invia il messaggio al tuo GPT e autorizza la consegna dopo aver letto il riepilogo. Torna in Lumina e premi **Recupera risposta del GPT** entro 30 minuti. Il GPT può leggere la richiesta indicata e consegnare la risposta. La pubblicazione resta nell’Officina.

## Come gestire un corso lungo

Se scegli 6 capitoli con 5 tappe ciascuno, 2 letture e 5 quiz per tappa, il progetto avrà **30 tappe, 60 letture e 150 quiz**. Il primo ciclo completo richiede fino a 31 chiamate API, una per l’indice e una per ciascuna tappa. Ogni nuova richiesta include gli obiettivi, il titolo atteso, il contesto del capitolo e brevi estratti delle tappe recenti. Il ripasso impostato ogni 5 tappe è incluso nelle 30 tappe.

Lumina controlla i titoli, la struttura, la quantità richiesta, gli aiuti, le opzioni e i riferimenti alle soluzioni. La lunghezza delle letture è indicativa. Il controllo strutturale non garantisce la correttezza storica o scientifica. La modalità automatica si ferma al primo errore. Non effettua nuovi tentativi a pagamento di propria iniziativa.

| Situazione | Come proseguire |
|---|---|
| Il testo presenta errori | Leggi il motivo, correggi il passaggio nel campo di risposta oppure rigeneralo. Le tappe valide restano salvate. |
| La rete cade durante un invio | Riapri il progetto e riprova con lo stesso identificativo. Il servizio mantiene le richieste in memoria per 30 minuti e le perde in caso di riavvio. Fuori da questa finestra una ripetizione può costare di nuovo. |
| Richiesta scaduta o risposta in errore già memorizzata | Usa **Richiedi un nuovo identificativo** e conferma solo se intendi fare un nuovo tentativo. |
| Troppe richieste | Attendi un minuto. Il servizio consente sei nuove chiamate API al minuto. |
| Risposta troppo lunga o incompleta | Riduci la dimensione della singola tappa o suddividi il corso in più avventure. L’indice deve entrare in una sola risposta. |
| Hai scelto le impostazioni sbagliate | **Elimina progetto in corso** cancella solo il lavoro in preparazione dopo conferma. Le avventure già salvate restano in Percorsi. |

L’app conserva **un progetto in corso per installazione**. Ogni passaggio valido viene registrato nella memoria privata. Testo non convalidato, progetto in corso e impostazioni del collegamento sono esclusi dai backup di Lumina. Prima di cambiare tablet salva la bozza in Percorsi ed esporta un [backup](UPDATES.md). Il gioco, le attività, la modifica manuale e la verifica dei testi continuano a funzionare offline.
