# Architettura

## Confini attuali

`domain` è Kotlin/JVM puro: modelli serializzabili, valutazione, progressione, padronanza, ripetizione dilazionata, validazione, formato pacchetti, crittografia dei backup, contenuto demo. Non dipende da Android.

`app` è organizzato in `ui`, `data`, `security`. Jetpack Compose e Material 3 visualizzano snapshot immutabili; ViewModel e StateFlow osservano Room. Hilt costruisce database, repository e gate docente. Coroutines separa I/O, crittografia e UI. Navigation Compose gestisce le sezioni; una sessione didattica aperta occupa la schermata intera.

La modularizzazione per singola feature è rimandata finché le feature hanno confini stabili: creare decine di moduli vuoti non aggiungerebbe isolamento. Vedere la matrice requisiti per ciò che non è ancora implementato.

## Contratti di responsabilità

| Componente | Dati e dipendenze | Stati e regole | Casi limite e verifica |
|---|---|---|---|
| TeacherGate | DataStore, Keystore, KDF | Non configurato / bloccato / autorizzato; capability solo in memoria | Vecchio PIN sempre richiesto; cooldown persistente; chiusura e timeout invalidano la capability |
| LuminaRepository | Room, TeacherGate, motori domain | Tutte le scritture amministrative verificano il gate; sessioni e premi in transazione | Doppio tap, profilo errato, processo interrotto, sessione su vecchia versione |
| Evaluator | Activity immutabile | Risposte testuali normalizzabili; risposte aperte non valutate | Accenti, set esatto, ordine, alternative equivalenti |
| MemoryEngine | Evidenze, configurazione | Nessun punteggio se non verificato; almeno tre evidenze su più attività | Soluzione completa esclusa; ripasso su concetti già incontrati |
| Progression | Tappa, tentativi e regole | Completamento obbligatorio e soglia configurabile | Informazioni e riflessioni fuori dal denominatore; recupero mirato |
| Editor | Bozza Adventure, stato selezione | Salvataggio, undo/redo di sessione, anteprima isolata, pubblicazione validata | ID persistenti; copia indipendente rimappa i nuclei; storico non cancellato |
| TransferHost | SAF, piano in memoria, gate | Selezione file → blocco → nuova autenticazione → trasferimento | Annullamento, file grande, ZIP traversal, schema ignoto, conflitti, passphrase errata |

## Persistenza e versioni

La gerarchia di contenuto è attualmente un documento Kotlinx Serialization dentro una riga Room; il database relazionale conserva i confini di versioni, profili, assegnazioni, sessioni, tentativi e premi. È una scelta esplicita per l’alpha, non lo schema relazionale finale a tutte le entità richiesto dalle specifiche. Gli ID di capitoli, tappe e prove sono UUID persistenti; l’esempio facoltativo usa ID leggibili all’origine e viene copiato con nuovi UUID quando il docente lo aggiunge.

Pubblicare inserisce una `VersionRow` e non modifica versioni precedenti. Ogni sessione conserva `versionId` e la lista delle attività scelta all’avvio. Una nuova assegnazione non interrompe le sessioni già iniziate. La UI non modifica le tabelle direttamente. Le risposte sono append-only e riferite alla versione.

## Commit didattico

Invio risposta: verificare proprietario e cursore → valutare → inserire tentativo unico `(sessionId,cursor)` → registrare premi con chiave unica → aggiornare ripassi → salvare feedback. Tutto nella stessa transazione Room. Un riavvio mostra il feedback salvato. `advance` verifica il cursore prima di passare alla prova successiva. I checkpoint conservano risposta, aiuto massimo e tempo; un checkpoint vecchio non può contaminare il cursore successivo.

## Scelte di piattaforma

API minima 26, JDK 17, compile/target 36. Font e asset inclusi localmente. Il database esporta lo schema Room v3 con migrazioni 1→2→3. La rete è facoltativa e riservata al servizio ChatGPT del docente.

Il riordino drag and drop, i media e i dialoghi a grafo verranno introdotti con test specifici e migrazioni additive, mantenendo i documenti pubblicati. Non esistono endpoint remoti o servizi generativi.

## Catalogo e missioni (0.2)

`AppData.catalog` deriva i percorsi dalle assegnazioni e dalle versioni immutabili. `scoped` filtra tutte le versioni storiche dei percorsi scelti, sessioni e tentativi del profilo; i menu sono unici in Root e condividono la selezione via ViewModel. Custode, ricompense cumulative, Achievement e diario restano personali e trasversali alle discipline.

`publish` valida e crea una versione, poi aggiorna i destinatari nella stessa transazione Room. `VersionPolicy.compatibleUnits` confronta gli ID e le prove (ignorando i titoli interni) e trasferisce soltanto completamenti compatibili; non modifica tentativi, premi o snapshot esistenti. Cambiare il contenuto o l’ordine delle prove invalida il trasferimento della tappa. Cambiare il nome o l’ordine delle tappe no. Le operazioni UI sono serializzate: una pubblicazione non sorpassa i salvataggi della bozza in coda.

`MissionDefinition` è parte dello snapshot dell’avventura. `missionEvents` è una proiezione condivisa da UI e repository per evitare conteggi diversi; `MissionEngine` applica giorno locale e deduplicazione. I premi hanno chiave avventura/missione/giorno e sono registrati nella stessa transazione della risposta o del completamento. Nessun contenuto è inizializzato automaticamente.

## Creazione delle avventure con ChatGPT

- `AdventureStudio` espone l’indice, il passo corrente, l’anteprima e le conferme. `StudioController` vive quanto la scheda. L’uscita cancella il lavoro. `MainActivity` può ricevere testo semplice ma blocca la sessione docente prima di consegnarlo all’Officina.
- `AdventurePlan` costruisce una richiesta per l’indice e una per ciascuna tappa. `LuminaScript` controlla il formato, `ScriptReviewEngine` i vincoli didattici della richiesta e `Validator` l’avventura assemblata. Il contesto riprende brani limitati degli ultimi tre passaggi.
- `AdventureRunner` connette il piano al canale selezionato. Dopo ogni avanzamento `AdventureStore` sostituisce il file di lavoro in modo atomico. La sessione docente e l’identificativo del passaggio proteggono da scritture obsolete. Alla conferma finale `LuminaRepository.saveAuthoring` inserisce una nuova bozza in Room. I profili non ricevono assegnazioni automatiche.
- `AuthorBridge` usa il token dispositivo e una sola origine HTTPS configurata esplicitamente. Il [servizio privato](bridge/README.md) separa l’accesso del dispositivo da quello del GPT e mantiene le richieste in memoria per 30 minuti. Il protocollo trasporta testo e identificativi. La chiave OpenAI rimane sul servizio.

## Testo AI dalla versione 0.12

1. `DidacticJson.prompt` serializza il contesto didattico come dati e allega un JSON Schema 2020-12. `DidacticSchema` descrive in Kotlin sia la verifica strutturale sia lo schema esportato. [Lo schema di riferimento](docs/schema/lumina-didattica-1.schema.json) usa i valori iniziali di Avventura. L’app genera quello richiesto a partire da `ScriptSpec`.
2. `TransferHost` usa il selettore Android per l’apertura di un documento o per il salvataggio dello schema. Alla ripresa verifica di nuovo l’autorizzazione del docente. La selezione in memoria sopravvive alla rotazione. `readAuthoringText` decodifica l’input UTF-8 senza sostituzione di byte malformati.
3. `StrictJsonReader` legge un solo oggetto controllando i nomi duplicati prima della costruzione della mappa di proprietà. `DidacticImport` collega le posizioni delle risposte a ID locali e controlla i riferimenti tra letture e quiz. `mergeDidactic` verifica il risultato dell’inserimento in una bozza esistente. `ScriptReviewEngine` fornisce i conteggi e gli avvisi didattici.
4. Qualsiasi modifica a testo, ambito, modalità, destinazione o parametri invalida il risultato precedente. `saveAuthoring` verifica il PIN attraverso la sessione autorizzata, controlla il documento di destinazione e salva l’intero insieme in una transazione. La pubblicazione è separata.
5. Il flusso JSON rigoroso non richiama l’adattatore di compatibilità. I file precedenti passano da **Formati precedenti**. La generazione a tappe nel servizio privato di ChatGPT mantiene il contratto già in uso.
