# Verifica di Lumina 0.11.0-alpha

[Build Android 52559946069](https://github.com/CodingCat92/Lumina/actions/runs/52559946069) · [Codice verificato 136fc82](https://github.com/CodingCat92/Lumina/commit/136fc820e71d8a4ea4bb528b6c8634a670f08dab) · [Risultati della 0.10](RESULTS-0.10.md)

| Controllo | Esito |
|---|---|
| Dominio Kotlin | 86 test superati |
| App, JVM e Robolectric | 59 test superati |
| Emulatore Pixel C, Android 10 API 29, x86_64 | 15 test superati, nessuno saltato |
| Servizio Python | 17 test superati senza rete esterna |
| Android Lint | 0 errori e 24 avvisi riguardanti versioni, API target e uso di KTX |
| Aggiornamento dalla 0.10.0-alpha pubblicata | Preparazione, verifica dopo installazione e controllo dell’azzeramento superati |
| APK di debug | Firma stabile verificata, versione 13, Android 8 o successivo, target 36 |

## Officina e avventure lunghe

La prova [OnboardingTest](../../app/src/androidTest/java/it/lumina/app/OnboardingTest.kt) ha inserito nella scheda ChatGPT un indice e tre tappe, ciascuna con due letture e cinque quiz. Ha riaperto il progetto dalla seconda tappa dopo un cambio di scheda, controllato l’anteprima della terza e salvato la bozza in Percorsi. Le risposte sono testi di prova predefiniti. [Schermata dell’emulatore](../screenshots/0.11.0/app-chatgpt.webp).

[AdventureWorkTest](../../app/src/test/java/it/lumina/app/AdventureWorkTest.kt) ha controllato interruzioni, ripresa, risposte malformate, conservazione della richiesta in attesa, cambio della sessione docente e conflitti di scrittura. La prova Room ha scritto e riletto bozze e versioni con JSON oltre 2 MiB e ha verificato la lettura del vecchio formato.

Una [prova locale aggiuntiva](LongAdventure.kt) ha assemblato 12 capitoli da 15 tappe, con **360 letture e 900 quiz**. Il programma ha serializzato e ricaricato il piano dopo ciascuna delle 180 tappe, verificato gli identificativi e la validazione finale e confrontato l’avventura con quella riesportata e reimportata. L’avventura JSON ha occupato 1.802.798 byte e la richiesta di tappa più lunga 4.888 byte. Esecuzione JVM con JDK 17 e Kotlin 2.2.21, usando i sorgenti di `domain` e Kotlinx Serialization 1.9.0. Questi dati sintetici verificano la gestione del volume. La prova non misura la qualità delle risposte di un modello.

## Collegamento privato

- [BridgeVaultTest](../../app/src/androidTest/java/it/lumina/app/BridgeVaultTest.kt) ha salvato una configurazione sintetica usando Android Keystore sull’emulatore. Ha controllato la riapertura, il blocco e la cancellazione.
- [Client](../../app/src/test/java/it/lumina/app/data/AuthorBridgeTest.kt) e [servizio](../../bridge/test_server.py) hanno test separati. Per ripetere i test Python usa `python3 -B -W error -m unittest discover -s bridge -v`. Verificata anche la sintassi di Compose con configurazione di prova.
- Una prova locale HTTPS aggiuntiva ha usato il client Kotlin con memoria delle credenziali simulata, un certificato di prova limitato al client e il server Python su 127.0.0.1. Solo il fornitore a monte è stato sostituito nella chiamata di generazione. Verificati la risposta UTF-8, il riuso dello stesso ID senza seconda chiamata, il conflitto 409, la separazione dei token, l’attesa 202, il rifiuto del testo malformato, la consegna via endpoint Actions e il recupero. Testate richieste da 64.000 byte e risposte da 512.000 byte.

## Firma, dati e upgrade

Gli hash dei tre archivi di Actions corrispondono ai digest di GitHub. Verificati i 37 WebP, gli 88 Ogg e il catalogo nell’APK. `apksigner` conferma il [certificato di distribuzione](../SIGNING-CERTIFICATE.txt). SHA-256 dell’APK `d333e926b44e032888b062e572f2abe002afe33afd30ff0f4a807d0d2f3b3d70`.

Il [test di sostituzione del pacchetto](../../scripts/device-test.sh) ha installato la versione precedente e poi la nuova con `adb install -r`. Ha controllato PIN corretto ed errato, profilo, Custode, inventario, ricompense, progressi, diario, preferenze e ripresa della sessione. Con dati sintetici l’azzeramento richiesto ha interrotto il processo di strumentazione come previsto. Il messaggio `Process crashed` di quella fase è seguito da una verifica indipendente riuscita, che ha confermato la cancellazione dei dati e la creazione di un nuovo PIN.

## Limiti

Non sono stati attivati domini, certificati pubblici, GPT reali o richieste a pagamento. L’integrazione con l’app ChatGPT installata e le sue opzioni di condivisione, la generazione con il modello scelto e le prestazioni su tablet fisici restano da verificare. Durante il collaudo Android le animazioni di sistema erano disattivate. Il progetto in corso resta sul singolo dispositivo. La generazione richiede la scheda aperta e una sessione docente valida. Vedi la [guida alle interruzioni](../CHATGPT.md) e la [matrice dei requisiti](../REQUIREMENTS.md).
