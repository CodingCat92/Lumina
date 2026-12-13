# Report di verifica — 0.3.0-alpha

Verifiche del 2026-12-09. Questa alpha non completa tutte le specifiche funzionali originali.

| Verifica | Esito |
|---|---|
| LearningTest | 28 test superati |
| PackageTest | 9 test superati |
| MissionTest | 7 test superati |
| HistoryTest | 2 test superati |
| RepositoryTest, Room/Robolectric | 25 test superati |
| Totale JVM | **71 test, zero fallimenti** |
| APK locale 0.3.0-alpha | Compilato, versionCode 3, minSdk 26, targetSdk 36, firma v2 verificata con certificato stabile Lumina Distribution |
| Android Lint | 0 errori, 17 avvisi sulle versioni delle dipendenze |
| Test Compose, tablet emulato API 29 | Scenario completo superato, incluso cambio Custode dalla sua sezione e durante una prova |
| Aggiornamento in-place, API 29 | Entrambe le fasi superate: preparazione dati, installazione con versionCode 3 → 4, verifica PIN e dati nel nuovo processo |

## Nuova copertura

Due avventure distinte nello stesso Regno, 15 tappe ciascuna, tutte le dieci famiglie di attività, soluzioni delle prove valutabili, quattro aiuti, ripasso cumulativo senza anticipazioni, esportazione/importazione, copie indipendenti e riferimenti concettuali fra capitoli. Cambio del Custode senza alterare sessione, risposte o contabilità e senza modificare gli altri profili.

Lo scenario Compose comprende il cambio del Custode nella sua sezione e durante una prova. Il test di aggiornamento installa in successione due APK con versionCode crescente e firma uguale, senza disinstallare, e verifica i dati nel secondo processo. La [workflow 48379764567](https://github.com/CodingCat92/Lumina/actions/runs/48379764567) è terminata con successo in entrambi i job sul commit `58ed4b3c253f9b6c07a961d2d530106a75c43f6e`. Il test dopo la sostituzione del pacchetto verifica esplicitamente versionCode 4, PIN corretto e rifiuto di quello errato, protezione del cambio PIN, Custode Nami con nome personalizzato, sessione al cursore 2, risposta, due aiuti, tempo di 7000 ms, due tentativi, XP, nota e completamento. Sono passati 71 test JVM/Room, uno scenario Compose e le due fasi del test di aggiornamento. Dopo la configurazione dei secrets, anche la [workflow 48390845927](https://github.com/CodingCat92/Lumina/actions/runs/48390845927), sul commit `0615b2d77b88e04bb1074de26d354efd8e9910ef`, ha superato entrambi i job: test JVM/Room, Lint, scenario Compose e aggiornamento 3 → 4. In questa esecuzione gli APK usano la chiave stabile dei repository secrets; la verifica del certificato conferma l’impronta pubblica prevista. Il job verify è passato al secondo tentativo, dopo un HTTP 429 del server Maven durante il download Robolectric nel primo tentativo.

## Limiti

La firma del vecchio APK pubblico 0.2 non coincide con quella stabile predisposta per gli aggiornamenti futuri: il test non dimostra l’aggiornabilità diretta di quell’APK. Il proprietario ha configurato i due repository secrets; firma stabile e distribuzione sono abilitate e verificate dalla workflow 48390845927. Chiavi e password non sono nel repository.

Non eseguiti collaudo su tablet fisici, audit TalkBack completo, perdita di alimentazione durante ogni operazione, ripristino su secondo dispositivo e revisione pedagogica professionale. I test sui contenuti non sono una certificazione dell’accuratezza storica. Le sintesi e le chiavi di correzione sono consultabili in docs/HISTORY-CONTENT.md.

Le verifiche precedenti sono conservate in RESULTS-0.2.md e RESULTS-0.1.md.

## Artefatto locale

`Lumina-0.3.0-alpha.apk`: SHA-256 `143283bb6b88298f635dcce591d2d0bacc7cf5e007a72355a1ebeb6d2e0a1241`. Certificato stabile SHA-256 `674fb00c327c7e7c58d9aee9038cdf9f6cd105b9a0b8160cd8de3fbf67b13071`. Verificati firma APK v2, versionCode 3, minSdk 26, targetSdk 36, assenza del permesso INTERNET e presenza effettiva dei due percorsi nell’APK. Pacchetti `.lumina` validati contro lo schema JSON 2.

## Problemi incontrati nel collaudo

Due esecuzioni precedenti si fermavano nello script di lettura dell’esito, prima della sostituzione dell’APK: comando `rg` assente sul runner e successiva interpretazione errata delle parentesi con `grep`. Il controllo è ora letterale (`grep -Fq`) e il flusso completo è stato rieseguito con successo. La compilazione locale è stata ripetuta sequenzialmente dopo una collisione fra due compilatori avviati insieme. Nessuno di questi tentativi falliti viene dichiarato superato.
