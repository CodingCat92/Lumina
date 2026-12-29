# Lumina · Ponte privato per ChatGPT

Il ponte è facoltativo e serve **un solo docente**. Occorrono un server sotto il tuo controllo e un dominio HTTPS. Il progetto non pubblica un servizio. Se preferisci evitare questa configurazione, in **Officina → ChatGPT** puoi scambiare i testi manualmente.

| Modalità | Come funziona | Cosa occorre |
|---|---|---|
| GPT privato con Actions | Lumina condivide la richiesta di un passaggio. Comunichi l’ID al GPT, confermi la consegna e recuperi la risposta sull’app. | Un GPT privato con Actions, un dominio raggiungibile da ChatGPT e due token distinti |
| Generazione dall’app | Per ogni passaggio il ponte chiama una volta l’API OpenAI Responses. L’app può proseguire con altre tappe dopo la verifica. | Una chiave API OpenAI **solo sul server**. L’uso dell’API può comportare addebiti, anche se hai un abbonamento ChatGPT. |

Il ponte riceve il prompt e l’ID, senza accesso al database del telefono. Il testo può includere titoli, obiettivi e brani delle lezioni precedenti. Rivedi sempre ciò che condividi. Evita nomi degli alunni e dati sensibili. Lumina controlla la struttura della risposta. Spetta al docente verificare fatti, soluzioni e adeguatezza didattica prima della pubblicazione.

## Configurazione con Docker e HTTPS

Su una macchina Linux con Python 3.11 o successivo e Docker Compose v2, fai puntare il dominio al server. Apri le porte TCP 80 e 443 per Caddy e lascia privata la porta 8000. Se hai già un proxy, usa [l’avvio manuale](#avvio-manuale). Dalla cartella `bridge` sostituisci il dominio di esempio con il tuo.

```sh
python3 -B prepare.py bridge.example.invalid
docker compose --env-file secrets/bridge.env config --quiet
docker compose --env-file secrets/bridge.env up -d --build
```

[prepare.py](prepare.py) crea la cartella privata `secrets` con permessi 0700. Un secondo avvio lascia invariati i file. Il primo avvio configura le sole Actions. [Caddy](Caddyfile) richiede e rinnova il certificato se il DNS è corretto e le porte sono raggiungibili. Il proxy termina HTTPS e inoltra le richieste al processo Python sulla rete interna di Compose.

- In `secrets/bridge.env` trovi il dominio e due token casuali indipendenti. Apri il file localmente usando un editor sicuro. Inserisci nel collegamento dell’app l’origine `https://tuo-dominio` e il solo valore di `DEVICE_TOKEN`. Il campo richiede il token senza il prefisso `Bearer`.
- Usa il valore di `GPT_TOKEN` solo nell’autenticazione dell’Action privata. Il file `secrets/azioni.json` contiene lo schema già configurato per il dominio, privo dei token.
- La cartella è esclusa da Git e dall’immagine Docker. Proteggila anche nei backup. Le credenziali sono variabili d’ambiente del contenitore Python, visibili agli amministratori Docker. Evita di condividere output di ispezioni o configurazioni estese. Usa `config --quiet` per il controllo.
- Per arrestare il servizio esegui `docker compose --env-file secrets/bridge.env down`. Il riavvio azzera le richieste in memoria. I volumi mantengono i certificati.

### Collegare il GPT privato

1. Crea un GPT accessibile solo a te. Copia [le istruzioni](ISTRUZIONI-GPT.txt) nelle istruzioni del GPT. Nella sezione Actions importa il contenuto di `secrets/azioni.json`. Per l’installazione manuale personalizza `servers[0].url` in una copia di [openapi.json](openapi.json).
2. Scegli autenticazione con chiave API di tipo **Bearer**. Inserisci solo il valore di `GPT_TOKEN`. Tieni i token fuori dalle istruzioni e dalla chat.
3. In **Officina → ChatGPT** crea un piccolo progetto di prova, ad esempio un capitolo con una tappa sulle orbite dei pianeti. Controlla la richiesta, inviala al GPT tramite il ponte e copia nella chat privata il messaggio con l’ID della richiesta.
4. Il GPT legge solo quell’ID con `leggiRichiesta`. Verifica il riepilogo, autorizza `consegnaScript`, poi recupera la risposta in Lumina. Ripeti per ogni passaggio. Se una richiesta è scaduta, genera un nuovo ID e condividi di nuovo. Il GPT non può elencare le richieste né attivare la generazione a pagamento.

### Abilitare l’API OpenAI sul server

Crea una chiave per un progetto API dedicato con limiti di spesa adeguati. In un editor sicuro sul server aggiungi a `secrets/bridge.env` la variabile `OPENAI_API_KEY` con il suo valore. Per cambiare modello imposta anche `OPENAI_MODEL`. Il valore predefinito è `gpt-4.1-mini`. Scegli un modello disponibile nel tuo progetto che supporti [Responses](https://platform.openai.com/docs/api-reference/responses/create) e il formato testuale. Per usare solo l’API puoi rimuovere la riga `GPT_TOKEN`.

```sh
docker compose --env-file secrets/bridge.env up -d --force-recreate bridge
```

Configura lo stesso collegamento del dispositivo ed esegui prima un passaggio. Controlla poi la stima del numero di invii prima di avviare un percorso lungo. Il ponte limita ogni risposta API a 16.384 token, usa `store: false` e rifiuta output incompleti. Il fornitore applica le proprie condizioni di trattamento dei dati. Anche le richieste troncate o interrotte possono essere fatturate. Per disattivare la generazione, rimuovi la chiave, mantieni un token GPT e ricrea il contenitore. Revoca la chiave inutilizzata nel progetto API.

## Avvio manuale

Il servizio usa la libreria standard di Python. Da `bridge` imposta le variabili tramite il gestore di segreti del sistema ed esegui `python3 -IB server.py`. Usa un processo unico. Ogni replica avrebbe una memoria separata.

| Variabile | Uso |
|---|---|
| `DEVICE_TOKEN` | Obbligatorio e riservato al dispositivo |
| `GPT_TOKEN` | Abilita lo scambio con Actions |
| `OPENAI_API_KEY` | Abilita l’invio diretto a OpenAI |
| `OPENAI_MODEL` | Modello API facoltativo |
| `BRIDGE_HOST` | Host esatto che il proxy inoltra, consigliato per verificare l’intestazione Host |
| `BRIDGE_BIND` | Indirizzo di ascolto, predefinito `127.0.0.1`, porta 8000 |

Abilita almeno una modalità. Usa credenziali distinte. I token del dispositivo e del GPT devono essere casuali, di 32–256 caratteri in `A-Za-z0-9._~-`, senza prefisso `sk-`. [prepare.py](prepare.py) genera i token anche senza Docker.

Pubblica soltanto l’origine HTTPS, senza prefissi di percorso. Configura TLS con certificato attendibile. Il proxy deve inoltrare Host e Authorization, consegnare JSON con Content-Length esplicita, consentire corpi fino a 4 MB e attendere almeno 135 secondi per la generazione. Disabilita cache e log che includano percorsi, intestazioni o corpi. Limita le richieste per IP sul perimetro di rete. Il processo Python accetta fino a 16 connessioni contemporanee, rifiuta intestazioni Origin e omette i log di accesso.

## Contratto HTTP

Tutte le chiamate richiedono `Authorization: Bearer <token>`. I POST usano `Content-Type: application/json` e un oggetto JSON UTF-8. Il campo `id` è un UUID in minuscolo con trattini, nuovo per ogni passaggio. L’app verifica l’ID restituito.

| Ruolo | Metodo e percorso | Campi del corpo | Campi della risposta 200 |
|---|---|---|---|
| Dispositivo | `POST /v1/generate` | `id`, `prompt` | `id`, `text` |
| Dispositivo | `POST /v1/requests` | `id`, `prompt` | `id` |
| Dispositivo | `GET /v1/requests/{id}` | — | `id`, `text`. In attesa restituisce 202 con `id` |
| GPT | `GET /v1/actions/{id}` | — | `id`, `prompt` |
| GPT | `POST /v1/actions/{id}` | `text` | `id` |

- Massimo 64.000 byte UTF-8 per il prompt e 512.000 per il testo decodificato. Il ponte verifica le righe iniziale `@LUMINA 2` e finale `@FINE_LUMINA`. L’app convalida il [formato completo](../docs/SCRIPT.md).
- Fino a 256 ID in RAM e sei nuove chiamate a OpenAI ogni 60 secondi. Il ponte conserva gli ID per trenta minuti dal primo invio. La lettura non rinnova la scadenza. Il prompt condiviso con il GPT viene rimosso dopo la consegna. Per l’API diretta viene conservata solo un’impronta del prompt.
- A parità di ID, testo e modalità il ponte restituisce la stessa ricevuta o lo stesso esito. Durante una generazione in corso risponde 409. Anche gli errori del fornitore rimangono in memoria per evitare doppi addebiti. Una risposta GPT già consegnata può essere ripetuta soltanto se identica.
- **Dopo scadenza o riavvio la protezione dai duplicati termina.** Un nuovo invio può essere addebitato. Annullare nell’app non ritira una richiesta già ricevuta dal server. Eliminare dati locali o riavviare il ponte non cancella le copie già condivise con altri servizi.

Gli errori del ponte usano un campo `error` con codice breve. Il 400 indica formato non valido, 401 credenziali errate, 403 origine o host vietati, 404 richiesta assente o scaduta, 409 conflitto, 413 dimensione eccessiva, 415 formato diverso da JSON e 429 limite raggiunto. Il 502 segnala un errore del fornitore o una risposta inutilizzabile, 503 modalità disattivata e 504 tempo esaurito.

## Test locali

Dalla radice del progetto esegui

```sh
python3 -B -m unittest discover -s bridge -v
```

Le prove simulano il fornitore e scambiano messaggi HTTP su socket locali anonimi. Non richiedono credenziali, rete esterna o Docker. Coprono ruoli, schema Actions, scadenze, tentativi simultanei, errori, limiti UTF-8, configurazione privata e un corso di 180 passaggi con orologio simulato.
