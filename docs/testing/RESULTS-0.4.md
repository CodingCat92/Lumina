# Verifica 0.4.0-alpha

Verifiche del 2026-12-13. Questa versione rimane un’alpha e non completa l’intera specifica originale di Lumina.

| Verifica | Esito effettivo |
|---|---|
| Domain JVM | 50 test superati: apprendimento, pacchetti, missioni, contenuti storici legacy, authoring AI e suddivisione quiz |
| Repository Room/Robolectric | 29 test superati |
| Totale JVM | 79, zero fallimenti |
| Android Lint | Zero errori, 17 avvisi sulle dipendenze |
| Build | APK debug e APK di test Android compilati |
| Compose, tablet emulato API 29 | Scenario onboarding/editor/pubblicazione/sezioni e assenza cambio Custode studente superato |
| Aggiornamento reale | APK pubblico 0.3 (database 1, versionCode 3) sostituito con 0.4 (database 2, versionCode 4) senza disinstallare: dati, PIN e sessione conservati |
| Ripristino totale | PIN errato rifiutato; cancellazione Android richiesta con PIN corretto; in un nuovo processo verificati database e configurazione vuoti, configurazione nuovo PIN e rifiuto del vecchio |

La [workflow 49101098337](https://github.com/CodingCat92/Lumina/actions/runs/49101098337), commit df68daa, ha superato entrambi i job. Le tre fasi separate seedBeforeUpdate, verifyAfterUpdate e verifyFactoryReset riportano ciascuna OK (1 test). La richiesta di clearApplicationUserData termina intenzionalmente il processo di test: l’esito si verifica nel processo successivo, non ignorando il codice di uscita.

Le successive correzioni di contesto letture nei prompt e controllo dei duplicati multiplayer tra tappe hanno superato compilazione Kotlin e 29 test repository locali. Anche la [workflow finale 49101627291](https://github.com/CodingCat92/Lumina/actions/runs/49101627291), sul commit `c5c0e2d024d59ad1819fd073e81c8de65c6d7ea9`, ha superato entrambi i job, lo scenario Compose e tutte e tre le fasi separate. Il certificato SHA-256 dell’APK coincide con quello stabile: `674fb00c327c7e7c58d9aee9038cdf9f6cd105b9a0b8160cd8de3fbf67b13071`.

## Nuova copertura

Reset profilo autorizzato e isolato con conservazione delle assegnazioni; nuova scelta Custode protetta; riavvio del percorso che conserva il registro premi; eliminazione delle versioni; mantenimento dell’errore originale dopo un secondo tentativo; esposizione della soluzione che impedisce premi autonomi; quiz multiplayer disgiunti; risposte ospite separate dallo storico e cancellate alla fine; importazione AI con nuovi ID e senza limite rigido alla lunghezza; rifiuto delle tipologie AI non ammesse.

## Limiti del collaudo

Non eseguiti test su tablet fisici, audit TalkBack completo, revisione pedagogica dei contenuti generati, stress test di grandi importazioni e collaudo Compose completo di ogni dialogo AI/multiplayer. Le regole di authoring e multiplayer hanno test JVM/Room; lo scenario Compose esistente non copre ogni schermata nuova. Il controllo dei duplicati è testuale, non semantico. Quantità e accuratezza del materiale AI restano da revisionare nell’anteprima.

Gli APK pubblici precedenti alla firma stabile (0.2) non sono compatibili con l’aggiornamento diretto. Il test eseguito usa l’APK pubblico 0.3 con la firma stabile.

Il primo controllo durante lo sviluppo ha rilevato un test che assumeva ancora la soglia di padronanza come default: ora il test di tale modalità la richiede esplicitamente. Una compilazione avviata prima dell’aggiunta dei campi di bozza multiplayer è stata rieseguita dopo l’allineamento dei moduli. Nessuno dei tentativi falliti è dichiarato superato.

Risultati precedenti: RESULTS-0.3.md. Conteggi locali: jvm-results-0.4.json.
