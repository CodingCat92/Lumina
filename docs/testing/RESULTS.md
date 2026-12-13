# Verifica 0.4.0-alpha — in corso

La versione 0.4 introduce azzeramenti, migrazione Room 1→2, importazione AI e multiplayer con ospite. Le verifiche complete di questo incremento sono in corso; la release non è ancora dichiarata pronta.

La prima compilazione Kotlin e la suite precedente sono passate localmente. Sono stati aggiunti test per importazione AI, distribuzione di quiz distinti, isolamento dell’ospite, reset protetto e isolato, conservazione dei premi nel riavvio del percorso, eliminazione delle versioni e tentativi dopo la visualizzazione della soluzione.

Il collaudo Android previsto installa prima l’APK pubblico 0.3, prepara dati e PIN, poi installa 0.4 con la stessa firma e verifica la migrazione. Infine richiede il ripristino completo e verifica la nuova configurazione in un processo distinto.

Risultati precedenti conservati in RESULTS-0.3.md. Nessun test nuovo viene dichiarato superato prima della sua esecuzione.
