# Salvataggi, PIN e aggiornamenti

## Cosa viene conservato

Room salva profili, contenuti, assegnazioni, versioni, tentativi, premi, diario, progressi e sessioni. Le risposte sono salvate quando cambiano e il tempo viene aggiornato periodicamente; **Salva ed esci** attende la scrittura prima di lasciare la prova. Il cambio del Custode modifica soltanto creatura e, se non personalizzato, nome predefinito. Il profilo mantiene ID, livello, XP, cristalli e tutto lo storico.

Il PIN è già persistente: il verifier con salt è cifrato mediante Android Keystore e conservato in DataStore (`teacher_security`); la chiave mantiene l’alias `lumina.teacher.v1`. La versione 0.3 non cancella né ricrea queste informazioni. La 0.3 conserva lo schema 1; la 0.4 applica la migrazione non distruttiva 1→2. Il reset distruttivo è disponibile soltanto come operazione esplicita e confermata nell’Officina.

Un aggiornamento Android conserva i dati locali quando mantiene **applicationId `it.lumina.app`, certificato di firma e installazione esistente**, con un versionCode crescente. Usare l’installer Android o `adb install -r`; non disinstallare e non cancellare i dati. Questo non protegge da perdita del dispositivo, disinstallazione, cancellazione manuale dei dati o guasti: esportare il backup cifrato dall’Officina prima di aggiornamenti importanti.

## Firma stabile dalla 0.3

Gradle accetta `LUMINA_KEYSTORE` (percorso PKCS12), `LUMINA_STORE_PASSWORD` e alias `lumina`. Conservare la stessa chiave per tutte le versioni future; una chiave nuova con lo stesso nome non è equivalente. Non mettere chiavi o password nel repository. L’impronta pubblica del certificato è in `docs/SIGNING-CERTIFICATE.txt`: la pipeline confronta quella dell’APK e blocca una distribuzione con chiave diversa.

Per GitHub Actions, un amministratore deve configurare in **Settings → Secrets and variables → Actions**:

- `LUMINA_KEYSTORE_BASE64`: contenuto base64 del PKCS12 privato.
- `LUMINA_STORE_PASSWORD`: password del PKCS12.

Il proprietario ha configurato entrambi i repository secrets. La [workflow 48390845927](https://github.com/CodingCat92/Lumina/actions/runs/48390845927) ha verificato la firma stabile, i test e la conservazione di PIN e dati dopo aggiornamento. Se mancano, Actions esegue i test con una chiave temporanea e la workflow di pubblicazione **rifiuta** la distribuzione: non deve presentare come aggiornamento stabile un APK con firma casuale. Il proprietario deve conservare una copia privata e sicura del PKCS12 e della password.

## Passaggio dalla precedente alpha 0.2

L’APK pubblico 0.2 era firmato con una chiave debug del runner. La sua chiave privata non è inclusa nell’APK e non è stata conservata nei repository secrets; non è possibile ricostruirla dal certificato. Non è quindi garantibile l’aggiornamento diretto di quell’APK con la nuova firma. Android rifiuterà l’installazione con firma incompatibile, preservando l’app esistente.

Prima di un eventuale passaggio a una nuova installazione, esportare un backup completo cifrato dall’Officina, custodire file e passphrase e verificarne la leggibilità. Su nuova installazione il docente configura il PIN (può reinserire volontariamente quello conosciuto) e ripristina il backup. Il backup non trasporta il PIN o le chiavi Keystore, né consente di aggirare l’autenticazione. Non disinstallare finché non è disponibile il backup. La conservazione automatica del PIN vale per gli aggiornamenti compatibili, non per la disinstallazione.

## Test di aggiornamento

Lo script dispositivo esegue un test in due processi: configura un PIN, salva risposte, XP, nota, completamento e sessione interrotta, cambia Custode; quindi installa un APK con versionCode maggiore mediante `adb install -r`, senza cancellare dati. Il secondo processo verifica PIN corretto/errato, blocco docente, nome personalizzato, Custode, risposta, tempo, aiuti, premi e ripresa della sessione. Questo verifica la sostituzione del pacchetto con firma coerente; non dimostra compatibilità con il vecchio certificato della release 0.2.

## Audio dalla 0.6.0-alpha

L'aggiornamento mantiene il PIN e i progressi. Per evitare suoni inattesi in classe, sui profili precedenti l'audio parte spento. Dal pulsante dell'altoparlante si sceglie Cinematico o Discreto. I volumi sono inclusi nel backup cifrato di ciascun profilo. L'Officina esporta i file importati e le associazioni in un secondo archivio `.luminasound`. Conservare entrambi per il passaggio a un altro dispositivo e ripristinare per primo il backup didattico. [Manuale audio](audio/README.md).

## Dalla 0.10 alla 0.11

La 0.11 conserva lo schema Room 2, l’ID dell’app e la firma di distribuzione. Prima di aggiornare esporta un backup cifrato nell’Officina e salva separatamente i suoni personalizzati. Dalla 0.11, prima di trasferire i dati su un altro tablet, completa il progetto ChatGPT e salvalo come bozza in Percorsi. Le credenziali del servizio e il lavoro ancora in corso rimangono sul dispositivo di origine. Dopo il trasferimento riconfigura il servizio se necessario.

## Dalla 0.11 alla 0.12

Prima dell’aggiornamento salva il backup cifrato nell’Officina e conserva separatamente i suoni personalizzati. Installa la 0.12 sopra la versione esistente. La migrazione Room 2→3 aggiunge la data di rimozione. Il Cestino è inizialmente vuoto e le avventure esistenti conservano la disponibilità e lo stato di archiviazione. Le avventure già eliminate definitivamente nelle versioni precedenti non possono essere ricostruite dall’aggiornamento.

I backup cifrati della 0.12 includono il Cestino e vanno ripristinati sulla 0.12 o su una versione compatibile successiva. Gli eventuali file esportati prima di una cancellazione definitiva restano separati.

## Dalla 0.12 alla 0.13

La 0.13 conserva il pacchetto Android `it.lumina.app`, lo schema Room 3 e il formato `lumina-didattica-1`. Prima di aggiornare, esporta un backup cifrato da **Officina → Trasferimenti**, salva a parte l’archivio dei suoni personalizzati e conserva una copia degli eventuali testi da importare ancora negli appunti. Installa l’APK firmato sopra la versione precedente. Se Android segnala una firma incompatibile, conserva l’installazione e verifica l’origine dell’APK.

Dopo l’aggiornamento controlla l’accesso con il PIN esistente e la ripresa della tappa. Per proseguire un progetto iniziato in **ChatGPT**, riaprilo e copia il prompt del passaggio corrente. Se hai ricevuto solo i titoli, segui la [procedura di recupero dell’indice](TESTO-AI-JSON.md#recuperare-un-indice). La nuova versione non invia automaticamente il contenuto all’esterno.

## Dalla 0.13.0 alla 0.13.1

Conserva una copia del TXT ancora da verificare. Esporta il backup cifrato nell’Officina e salva separatamente i suoni personalizzati. Il progetto ChatGPT in lavorazione rimane nella memoria privata dell’app ed è escluso dal backup. Installa l’aggiornamento sopra la versione precedente senza disinstallare. Riapri **Officina → ChatGPT** e verifica quale tappa è richiesta prima di incollare la risposta o caricare il file. I passaggi già convalidati non richiedono un nuovo invio.

## Dalla 0.13.1 alla 0.13.2

Prima dell’aggiornamento salva il testo ancora da verificare in un file e fai il backup dall’Officina. Il backup esclude il progetto ChatGPT in lavorazione. Installa l’APK firmato sulla versione esistente, senza disinstallare né cancellare i dati. Il codice versione passa da 16 a 17. Il formato del progetto, lo schema Room e la gestione del PIN restano invariati.

Riapri **Officina → ChatGPT**, verifica la tappa richiesta e incolla anche la risposta che prima dava errore alla riga 1. La [verifica automatica delle righe](CHATGPT.md#controllare-le-righe-finali-di-una-tappa) funziona anche con le risposte generate usando il vecchio prompt. Puoi provare le attività in anteprima prima di aggiungerle al progetto.

## Dalla 0.13.2 alla 0.14.0

Esporta il backup cifrato da **Officina → Trasferimenti** e salva a parte l’archivio sonoro e le risposte ChatGPT ancora da importare. Installa la build 18 firmata con lo stesso certificato e scegli **Aggiorna**. In caso di conflitto della firma, conserva l’installazione attuale e verifica l’origine del pacchetto. Gli APK prodotti dalle pull request usano una chiave temporanea e sono destinati soltanto ai test.

La migrazione Room 3 → 4 aggiunge l’archivio immagini e lo stato degli scontri. All’apertura verifica lo sblocco con il PIN esistente, il profilo attivo e la ripresa della tappa. Le avventure precedenti restano senza Boss finché il docente decide di configurarne uno e pubblica una nuova versione. I pacchetti con immagini richiedono un lettore compatibile con il formato 3.

Per collaudare l’aggiornamento su un emulatore **vuoto e dedicato**, usa `./scripts/device-test.sh` dalla radice di un clone Git. Lo script ricostruisce anche la build 17 dal commit `9917457`, esegue la preparazione con i test associati alla vecchia versione e sostituisce entrambi gli APK con quelli nuovi. Verifica PIN e dati e infine prova il ripristino di fabbrica, che elimina i dati di prova. Non eseguire questo script sul tablet di classe.
