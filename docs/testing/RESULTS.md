# Verifica 0.6.0-alpha — 20 dicembre 2026

[Build Android 50598401770](https://github.com/CodingCat92/Lumina/actions/runs/50598401770) sul [commit a7c6784](https://github.com/CodingCat92/Lumina/commit/a7c6784a2688a5a1edf579c5f6a398a9a0c8354a). L'APK di debug ha versione 0.6.0-alpha e codice 7.

## Compilazione e firma

- Nei report di Gradle risultano superati 65 test del dominio e 34 dell'app, per un totale di **99 test JVM**, senza fallimenti o esclusioni. I cinque test del repository audio comprendono persistenza, autorizzazioni, esportazione e reimportazione, conflitti, percorsi non sicuri e assegnazioni non valide.
- Compilati l'APK dell'app e quello dei test Android. Android Lint riporta **0 errori e 21 avvisi** relativi a versioni, target Android e uso delle estensioni Kotlin.
- Verificato con `apksigner` il certificato stabile SHA-256 `674fb00c327c7e7c58d9aee9038cdf9f6cd105b9a0b8160cd8de3fbf67b13071`.
- SHA-256 dell'APK scaricato dagli artefatti della build `8181f7d746ecfa7837612d30e796058214afc3b53f1fb6c9ff20ac43a84b3dab`.

## Suono offline

FFmpeg ha decodificato i 79 Ogg con durate entro 0,1 secondi dal valore di catalogo. Nessun file silenzioso o con campioni saturi. Il picco assoluto massimo misurato nei singoli file è 0,84993. I 79 hash distinti nell'APK coincidono con le [misure per traccia](../audio/DECODE-CHECKS.json). Il catalogo nell'APK coincide con quello versionato. Il tema per l'ascolto separato è un MP3 con dissolvenza finale, mentre la traccia Ogg integrata è predisposta per la ripetizione.

## Prove Android

Sul tablet Pixel C emulato, Android 10 (API 29), sono passati tutti e tre gli scenari strumentali.

1. `OnboardingTest` verifica il PIN, la rotazione, la pubblicazione, l'apertura e la sospensione della tappa, la gestione del testo AI e l'accesso all'Officina. Nella sezione Suoni e musica cerca il tema, silenzia un evento e ripristina la selezione automatica.
2. `CinematicDesignTest` controlla la grafica su Android.
3. `SoundIntegrationTest` verifica gli asset con MediaExtractor, l'importazione locale, il trasferimento della libreria, il rifiuto di modifiche senza autorizzazione e la riproduzione con Media3. Controlla l'avanzamento delle due basi, Focus, anteprima, background, ripresa e silenzio.

### Aggiornamento e ripristino

L'emulatore ha installato l'APK pubblico 0.3.0-alpha, creato PIN e dati e installato l'aggiornamento con `adb install -r`. Sono rimasti disponibili PIN, Custode, sessione sospesa, risposta, aiuti, tempo, tentativi, progressi, premi e diario. L'audio del profilo aggiornato parte disattivato. La prova verifica anche il rifiuto del PIN errato.

Le fasi `seedBeforeUpdate`, `verifyAfterUpdate` e `verifyFactoryReset` riportano ciascuna `OK (1 test)`. La cancellazione dei dati termina intenzionalmente il processo Android. Un processo successivo ha verificato l'assenza dei dati e del manifest audio, la riconfigurazione del PIN e il rifiuto del vecchio PIN.

### Limiti e cronologia

Due esecuzioni intermedie hanno fallito in punti diversi di OnboardingTest. Per la [prima](https://github.com/CodingCat92/Lumina/actions/runs/50597341691) è stata aggiunta l'attesa dell'apertura asincrona della tappa. Per la [seconda](https://github.com/CodingCat92/Lumina/actions/runs/50597844208) la prova ora scorre l'elenco dell'Officina fino ai comandi fuori schermo. Entrambi i passaggi sono riusciti nell'esecuzione finale.

Le prove tecniche non comprendono l'ascolto su altoparlanti o cuffie reali, il collaudo di tutti i dispositivi e delle voci TTS, né una certificazione di accessibilità. L'aggiornamento è stato provato dalla versione indicata. Non sono state provate tutte le versioni intermedie.

[Manuale audio](../audio/README.md) · [Risultati 0.5.0-alpha](RESULTS-0.5.md)
