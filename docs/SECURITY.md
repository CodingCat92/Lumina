# Sicurezza e privacy

## Dati e finalità

L’app conserva localmente pseudonimi, avatar/Custode, preferenze, assegnazioni, risposte, aiuti, tempi, progressi, punti, diario e autovalutazioni. Servono a personalizzare le attività e mostrare il percorso didattico. Non richiede data di nascita, email, nome reale, account, rete, pubblicità o telemetria.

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
