# Verifica 0.5.0-alpha — 2026-12-14

La [workflow Android 49232812776](https://github.com/CodingCat92/Lumina/actions/runs/49232812776), commit `8cb9ea26e39aff10442481832943d74f8e02ea89`, ha superato entrambi i job: `verify` e `device-test`. L'APK distribuito proviene direttamente da questa esecuzione; le successive modifiche sono esclusivamente documentali.

## Compilazione, logica e firma

- 57 test domain e 29 test repository: **86 test JVM/Room superati**, nessun fallimento nei report scaricati.
- Compilazione APK debug e APK di test Android riuscita.
- Android Lint: **0 errori, 19 avvisi**. Diciotto riguardano aggiornamenti di target/dipendenze; uno segnala l'accesso a Resources tramite LocalContext nel caricatore degli asset nodpi. Gli avvisi non sono presentati come risolti.
- Certificato stabile SHA-256 confermato sull'APK: `674fb00c327c7e7c58d9aee9038cdf9f6cd105b9a0b8160cd8de3fbf67b13071`.
- Versione `0.5.0-alpha`, versionCode 6; schema Room invariato alla versione 2.

## Test Android eseguiti

Emulatore tablet Pixel C, Android API 29, GitHub Actions con KVM. I due scenari Compose sono terminati senza fallimenti:

1. `OnboardingTest`: configurazione del PIN, rifiuto del PIN errato, profilo, editor e pubblicazione, importazione AI con errore visibile per JSON non valido e anteprima/salvataggio di letture lunghe; rotazione verticale/orizzontale e navigazione compatta/laterale.
2. `CinematicDesignTest`: decodifica delle 45 regioni grafiche distribuite, visualizzazione dei cinque Custodi nei tre stadi, attesa del ritratto effettivamente aggiornato, letture chiare/scure, verifica del contrasto dei colori di testo selezionati (almeno 4,5:1), modalità Focus con font leggibile e testo al 160%, sentiero con nodo bloccato non attivabile.

Tredici schermate PNG sono disponibili nell'artefatto dei test Android, cartella `device-screenshots`. Sono stati controllati visivamente i layout principali durante lo sviluppo; sulle catture finali sono stati ricontrollati la navigazione verticale, i cinque ritratti allo stadio 3 e il sentiero con stati distinti. Le gallerie dei Custodi e il sentiero di test sono fixture di verifica, non contenuti didattici aggiunti all'installazione.

## Aggiornamento e ripristino

Installazione dell'APK pubblico 0.3, creazione di dati e PIN, sostituzione con l'APK versionCode 6 senza disinstallare: dati e PIN conservati. Le tre fasi `seedBeforeUpdate`, `verifyAfterUpdate` e `verifyFactoryReset` riportano ciascuna `OK (1 test)`. Il ripristino totale chiude intenzionalmente l'app; un processo distinto verifica l'azzeramento e la nuova configurazione.

## Limiti e cronologia

Nessun test su tablet fisico in questo incremento. Le verifiche di contrasto e Focus non costituiscono una certificazione completa di accessibilità. Le illustrazioni sono statiche: non sono modelli 3D o animazioni articolate. Questo restyling non completa tutte le funzionalità del master prompt.

La prima pipeline del restyling (49170678616) aveva superato i test su dispositivo ma fallito Lint per l'uso intenzionale di risorse PNG drawable con openRawResource. È stata aggiunta una soppressione locale motivata, mantenendo l'annotazione DrawableRes e la prova di decodifica su Android. La pipeline intermedia 49232259259 è stata annullata da un aggiornamento successivo e non viene dichiarata interamente superata. La pipeline finale indicata sopra è completata con successo.

Risultati precedenti: [0.4.1-alpha](RESULTS-0.4.1.md). Questa rimane una versione alpha.
