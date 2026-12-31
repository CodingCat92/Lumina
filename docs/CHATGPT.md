# Creare un’avventura con ChatGPT

Entra in **Officina del docente → ChatGPT** con il PIN. Qui costruisci l’avventura in sequenza, prima l’indice e poi una tappa per risposta, usando Lumina Script 2. Puoi provare subito con il tuo ChatGPT. Per far lavorare il tablet su tutte le tappe in automatico serve un servizio privato configurato una volta.

Se vuoi ottenere tutto in un solo file, scegli invece **Officina del docente → Testo AI → JSON rigoroso → Avventura completa** e segui la [guida al JSON didattico](TESTO-AI-JSON.md).

| Obiettivo | Come arriva il testo | Cosa preparare |
|---|---|---|
| Provare subito | Condividi o incolli una risposta per passaggio | Accesso a un assistente esterno. Nessuna chiave API in Lumina |
| Usare il tuo GPT privato | Comunichi l’ID di ogni passaggio. Il GPT deposita la risposta e tu la recuperi | [Servizio HTTPS e GPT con Actions](../bridge/README.md#collegare-il-gpt-privato) |
| Generare tutto dall’app | Dopo la conferma il tablet richiede l’indice e una tappa alla volta | [Servizio HTTPS e API OpenAI](../bridge/README.md#abilitare-lapi-openai-sul-server). Il consumo API ha una fatturazione separata da ChatGPT |

## Un primo viaggio

1. In **Argomento dell’avventura** scrivi, per esempio, *Alessandro Manzoni e I promessi sposi. Parti dal contesto storico e segui le scelte dei personaggi fino alla conclusione.*
2. Apri **Struttura e obiettivi**. Scegli Italiano, terza media e l’obiettivo *Distinguere i fatti storici dalle vicende inventate e motivare le scelte dei personaggi*. Evita i dati degli alunni.
3. Per la prima prova scegli un capitolo con una tappa, due letture da circa 100 parole e cinque quiz. Puoi specificare singola scelta, più risposte corrette e vero/falso. In multiplayer il numero è **per giocatore**. Le letture sono comuni e le domande sono distinte.
4. Tocca **Prepara il progetto**. Questa operazione salva le impostazioni sul tablet. **Leggi richiesta** mostra il testo che puoi inviare. Scegli una delle tre modalità descritte sotto.
5. In **Indice e anteprima** apri un capitolo e prova le tappe pronte. Controlla fonti, date, accuratezza delle soluzioni e coerenza con le letture. Dopo l’ultimo passaggio scegli **Salva come bozza → Conferma**.
6. In **Percorsi** puoi correggere la bozza, pubblicarla e assegnarla ai profili desiderati. Solo il docente può farlo.

### Prova immediata con ChatGPT

- Tocca **Copia prompt per l’indice** e invia il testo nella chat. In alternativa tocca **Condividi richiesta**, scegli ChatGPT se compare fra le destinazioni Android e invia il messaggio.
- Riporta la risposta testuale completa da `@LUMINA 2` a `@FINE_LUMINA`. Se il comando Condividi di ChatGPT crea un link alla conversazione, usa **Copia** sul singolo messaggio e incolla il testo in **Risposta di ChatGPT**. Puoi anche aprire un file di testo UTF-8.
- Al rientro sblocca l’Officina. Se hai condiviso direttamente del testo, seleziona **Usa per questo passaggio**. Controllalo e premi **Verifica e aggiungi al progetto**.
- Quando compare **Indice verificato**, usa **Copia prompt per la tappa 1 di …**. Il nuovo testo include il titolo esatto e le istruzioni per creare le letture e i quiz. Invia la richiesta, riporta la risposta e premi **Verifica e aggiungi al progetto**. Ripeti con il prompt successivo fino a **Avventura completa**.

### Se ChatGPT ha restituito solo titoli

Se hai conservato solo il testo dell’indice e vuoi chiedere un file JSON con le attività, usa [il recupero dell’indice in Testo AI](TESTO-AI-JSON.md#recuperare-un-indice). La scheda ChatGPT è invece pensata per i progetti a più passaggi.

Per esempio, per *Giovanni Verga e il Verismo* con due capitoli e tre tappe ciascuno, la prima risposta può contenere questa coppia di righe.

```text
@TAPPA La vita di Giovanni Verga
@FINE_TAPPA
```

In **Primo passaggio · Solo indice** è il risultato atteso. Incolla l’intero indice in Lumina e verificalo. Se è già stato accettato, continua direttamente con il prompt della tappa indicata. Non occorre chiedere nuovamente l’indice.

Con due letture e cinque quiz per tappa vedrai inizialmente **Tappe 0/6 · Letture 0/12 · Quiz 0/30 · Aiuti 0/120**. Dopo la prima tappa verificata i conteggi saranno **1/6, 2/12, 5/30 e 20/120**. Ogni quiz richiede anche soluzione e spiegazione. In tutto sono previste sette richieste, salvo eventuali correzioni. **Salva come bozza** diventa disponibile dopo la sesta tappa.

Se ricevi solo titoli mentre è già indicato il nome della tappa da preparare, controlla il messaggio di errore e usa il prompt di quella tappa. Le tappe convalidate rimangono salvate. Per rivederle usa **Indice e anteprima**.

### Generazione automatica

Il [pacchetto del servizio privato](https://github.com/CodingCat92/Lumina/releases/download/v0.13.0-alpha/Lumina-ponte-0.13.0-alpha.zip) comprende lo stesso codice di [bridge](../bridge/README.md). Occorrono un server HTTPS gestito da te o dalla scuola e un progetto API OpenAI. Il pacchetto contiene le istruzioni per attivare il servizio. Nessun server è preimpostato in Lumina.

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
