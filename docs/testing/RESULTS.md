# Verifica 0.6.1-alpha

La [build Android 50601698685](https://github.com/CodingCat92/Lumina/actions/runs/50601698685) del [commit 897f1c6](https://github.com/CodingCat92/Lumina/commit/897f1c6c7222d23d870d2a64d3ba85872762aacd) ha completato con successo i due lavori di verifica e collaudo su emulatore il 20 dicembre 2026. La [galleria delle schermate](../screenshots/0.6.1/) raccoglie immagini di questa esecuzione.

## Risultati

- Superati tutti i 65 test del dominio e i 34 dell'app. Nessun test JVM escluso. Android Lint riporta 0 errori e 21 avvisi relativi a dipendenze, target, plugin Gradle e uso di Kotlin.
- Sul tablet Pixel C emulato con Android 10 (API 29) sono passati quattro test strumentali. Comprendono accesso con PIN, editor, navigazione, rotazione, paesaggi, preferenze di lettura, sentiero e integrazione audio. Tutte le 79 tracce Ogg nell'APK coincidono con il catalogo verificato.
- Nel test della mappa due capitoli di dieci tappe usano la Foresta incantata e le Isole celesti. La prova verifica una sola immagine della scena attesa, lo stato dei nodi, il passaggio al secondo capitolo e il ritorno al primo. Verifica anche la rimozione dello sfondo in Focus. Le schermate mostrano il sentiero continuo. Non sono stati misurati i fotogrammi al secondo durante la dissolvenza.
- L'emulatore ha installato la versione pubblica 0.6.0-alpha e poi la nuova versione con codice 8 senza disinstallare. Sono passati i controlli su PIN corretto ed errato, profilo, Custode, sessione sospesa, risposta, tempo, aiuti, premi, diario e progressi. Il ripristino di fabbrica termina il processo Android e un processo separato verifica l'azzeramento. Le fasi seedBeforeUpdate, verifyAfterUpdate e verifyFactoryReset riportano tutte esito positivo.
- Certificato stabile SHA-256 verificato con apksigner `674fb00c327c7e7c58d9aee9038cdf9f6cd105b9a0b8160cd8de3fbf67b13071`.
- SHA-256 dell'APK di debug `1ec41d756be364ab6105a60b74e3206a4f268c9f48591d9f2f9257c338875a9c`.

Questa versione alpha è stata provata su emulatore. Il collaudo su dispositivi fisici e la verifica completa di accessibilità rimangono da eseguire.

[Risultati 0.6.0-alpha](RESULTS-0.6.md)
