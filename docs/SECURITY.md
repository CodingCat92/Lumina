# Sicurezza e privacy

## Dati e finalità

L’app conserva localmente pseudonimi, avatar/Custode, preferenze, assegnazioni, risposte, aiuti, tempi, progressi, punti, diario e autovalutazioni. Servono a personalizzare le attività e mostrare il percorso didattico. Il gioco locale non richiede data di nascita, email, nome reale, account o rete. Non ci sono pubblicità né telemetria.

I dati sono nel sandbox Android. Nessun permesso di archiviazione generale, fotocamera o microfono; i trasferimenti passano dal Storage Access Framework. `allowBackup=false` e `dataExtractionRules` con esclusioni complete impediscono backup cloud e trasferimenti automatici di PIN e dati; i trasferimenti supportati passano dai backup cifrati dell’Officina. Il docente può cancellare un profilo con conferma; disinstallazione/azzeramento dati elimina il database, salvo copie esportate.

## PIN

PIN di sei cifre, confermato al primo avvio. PBKDF2-HMAC-SHA256, 600.000 iterazioni, salt casuale 32 byte, verifier 256 bit. Salt e verifier vengono cifrati con AES-GCM; la chiave è nel Keystore Android. Il PIN non è salvato in chiaro e non è esportato. Confronto constant-time mediante MessageDigest.isEqual. Non esistono credenziali universali né recovery interno.

Dopo il terzo errore: attesa 1, 2, 4… secondi, fino al limite previsto dall’implementazione. Contatore e scadenza sono in DataStore. La scadenza usa l’orologio del dispositivo: un ambiente offline non dispone di una fonte temporale affidabile contro un amministratore del sistema.

La sessione docente è una capability volatile con generazione. Uscita, background, chiusura del processo o cinque minuti di inattività la invalidano. I repository verificano l’autorizzazione, anche dopo elaborazioni asincrone. Il cambio del PIN richiede sempre il precedente. Non è un sistema resistente a root, debug o controllo completo del sistema operativo: la release deve essere non debuggable e il tablet va protetto dal proprietario.

## Backup e pacchetti

Backup AES-256-GCM, passphrase di almeno 12 caratteri, PBKDF2-HMAC-SHA256 con 600.000 iterazioni, salt nuovo e IV nuovo. Le credenziali docente sono escluse. Su nuovo dispositivo occorre configurare un PIN locale e autenticarsi per ripristinare. I conflitti non sovrascrivono silenziosamente dati esistenti.

ZIP di contenuti: whitelist di un unico `manifest.json`, massimo 8 MiB compresso e decompresso, niente estrazione su filesystem, rifiuto di percorsi o file inattesi, schema e riferimenti validati. Backup massimo 32 MiB. Questi limiti proteggono la memoria nell’importazione e non limitano il numero di attività nell’editor.

I report CSV/PDF sono esportazioni in chiaro: la UI avverte il docente. Il CSV quota i campi e neutralizza i prefissi di formule. Non conservare esportazioni di studenti nel repository.

## Verifica e limiti

I test verificano KDF, autenticità dei backup, ZIP traversal, isolamento e vincoli transazionali. La verifica su dispositivi del Keystore, cooldown, rotazione e ciclo di vita va distinta dai test JVM; consultare il report reale. È necessaria una revisione di sicurezza prima della release scolastica. Il codice individuale facoltativo per i profili non è ancora implementato: sullo stesso tablet gli alunni possono cambiare profilo dal menu previsto.

## ChatGPT e rete facoltativa

La 0.11 dichiara `INTERNET` e disabilita il traffico HTTP in chiaro. La condivisione Android passa il testo all’app scelta. Anche gli appunti possono essere visibili ad altre app secondo le regole del sistema. Il rientro tramite `ACTION_SEND` tratta come non attendibile il testo ricevuto. L’app blocca l’Officina, non segue URL e non importa allegati in automatico. Servono il PIN, la scelta del docente e una verifica del contenuto.

Il collegamento facoltativo invia al servizio HTTPS scelto l’identificativo della richiesta e le istruzioni didattiche. Possono contenere ciò che il docente ha digitato, titoli, scene, concetti ed estratti delle tappe recenti. Escludi dati personali. Il generatore non legge i profili, il diario, i risultati o il PIN per creare le richieste. Si applicano anche le condizioni del gestore del servizio e del fornitore esterno. Il parametro `store: false` riguarda Responses e non costituisce una garanzia di assenza di registri del fornitore.

Il tablet usa una chiave AES/GCM di Android Keystore con alias `lumina.author.bridge.v1` per proteggere origine e token in `noBackupFilesDir/author-bridge.v1`. Il PIN ha una chiave diversa. Il client blocca i reindirizzamenti. **Rimuovi collegamento** elimina i dati di connessione locali. Per la revoca effettiva ruota il token sul servizio. **Elimina progetto in corso** cancella il progetto di lavoro locale. Le copie già condivise restano soggette alle procedure dei rispettivi destinatari.

Il [servizio](../bridge/README.md) è per un solo docente. Conserva fino a 256 richieste in RAM con scadenza a 30 minuti. Il riavvio azzera anche la protezione dai duplicati. Usa un GPT privato, limita le spese API lato fornitore e controlla i log dell’eventuale proxy aggiuntivo.

## Cancellazione delle avventure

Solo un docente autenticato può spostare un’avventura nel Cestino, ripristinarla o confermarne l’eliminazione definitiva. Il Cestino mantiene la bozza e i dati associati sul tablet e nel backup cifrato. Non è previsto un termine di conservazione automatico. Per rimuovere i dati didattici dal database locale occorre confermare **Elimina definitivamente**. I dati dei profili, il diario e i premi restano disponibili. Le copie e i report esportati sono gestiti dal docente nelle rispettive destinazioni.

## Importazione JSON da Testo AI

Il contenuto esterno viene trattato come dati. Il lettore rifiuta input oltre due milioni di caratteri UTF-16, più di 48 livelli di annidamento, stringhe Unicode malformate e proprietà duplicate, anche se codificate con escape differenti. Per i file si controlla anche la decodifica UTF-8. Il documento non può definire uno schema, riferimenti remoti, codice da eseguire, profili, punteggi o identificativi interni. I concetti didattici e le opzioni sono risolti localmente.

La funzione di copia usa gli appunti di sistema. Nel caso di un frammento, il prompt può contenere titoli, concetti e letture del percorso selezionato. Rimuovi eventuali informazioni personali prima di condividerlo. La validazione controlla la forma e i collegamenti del materiale. L’autore resta responsabile della correttezza e dell’adeguatezza didattica.
