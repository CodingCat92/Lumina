# Verifica di Lumina 0.14.0-alpha · build 18

## Risultati

| Controllo | Esito |
| --- | --- |
| Test del modulo didattico | 143 superati, 0 errori, 0 saltati |
| Test locali dell’app, inclusi quelli con Room e Robolectric | 73 superati, 0 errori, 0 saltati |
| Test offline del servizio di collegamento a ChatGPT | 17 superati |
| APK dell’app e APK dei test strumentali | Compilati |
| Firma Android | Valida secondo APK Signature Scheme v2, certificato di distribuzione corrispondente alla 0.13.2-alpha |
| Pacchetto Android | `it.lumina.app`, codice versione da 17 a 18, Android minimo 8.0 |
| Trasferimento | Richieste HTTP locali con stato 200 per pagina, APK, ZIP e percorso. Confronto delle impronte riuscito. L’APK estratto dallo ZIP è identico all’originale. |

Il comando Gradle finale ha completato le attività `:domain:test :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest` con JDK 17, Gradle 8.13 e SDK Android 36. Compilazione offline in una copia di lavoro. I sorgenti della copia compilata sono stati confrontati con quelli del repository. Le chiavi sono esterne al progetto. Il file APK di debug firmato ha impronta SHA-256 `51dd4ba9bb0137ca3d4d587e5d18e96614b35e29965e0a1830d09f6efda5be0e`.

## Casi verificati

- Migrazione di un database creato dallo schema 3 tramite il costruttore Room dell’app, con profilo, bozza di risposta, tentativo e sessione conservati, nessun duello retroattivo e archivio immagini inizialmente vuoto.
- Tutti i 12 Boss alle tre difficoltà, sessioni da 1 a 40 turni su cinque lunghezze campione, risposte tutte corrette o tutte sbagliate, scudo minimo, carica, priorità dei finali e disattivazione.
- Ripresa della sessione dal database, protezione dalla doppia conferma, recupero immediato per profilo, esclusione delle prove non ripassabili, corretta crescita della vita massima e unicità del premio anche ripetendo la tappa.
- Ultimo turno cooperativo dell’ospite, assegnazione della vittoria alla squadra, conservazione dei soli tentativi personali e cancellazione della partita.
- Abbinamenti in JSON e Script, coppie ambigue e ripristino storico, immagini condivise o mancanti, suggerimenti conservati in bozza ed esclusi dalla pubblicazione.
- Verifica separata di `demo/Lupo-astrale.lumina` con il lettore e lo scrittore di Lumina, tutte le sei soluzioni, ripartizione delle prove 3+3, un’immagine, un Boss e convalida del manifest con JSON Schema 2020-12.

Durante la verifica del recupero, un test ipotizzava un massimo fisso di 100 punti vita. Il test finale verifica il massimo calcolato tenendo conto della crescita e che lo scudo recuperi l’intero valore.

## Da verificare sul dispositivo

I test Compose e il trasferimento di immagini sul dispositivo sono stati compilati. In questa sessione non sono stati eseguiti su emulatore o tablet fisico. Rimangono da provare installazione sopra la 0.13.2, sblocco con il PIN esistente, rotazione, resa e fluidità dell’arena, TalkBack, selettore file del dispositivo e una sessione completa con il servizio ChatGPT esterno. Il controllo di firma e la migrazione automatizzata coprono solo una parte dell’aggiornamento.

Per ripetere le prove su un emulatore vuoto e dedicato usa [lo script di collaudo](../UPDATES.md#dalla-0132-alla-0140), che include il test distruttivo di ripristino di fabbrica. Esegui il backup prima di aggiornare un tablet con dati reali. Su quel tablet mantieni installata la versione precedente e scegli **Aggiorna**.
