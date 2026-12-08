# Report di verifica — 0.2.0-alpha

Verifiche locali eseguite il 2026-12-08. Nessuna dichiarazione di conformità completa alla specifica 1.0.

| Verifica | Esito osservato |
|---|---|
| LearningTest | 28 test superati |
| PackageTest | 9 test superati |
| MissionTest | 7 test superati |
| RepositoryTest, Room/Robolectric API 28 | 23 test superati |
| Totale JVM | **67 test, zero errori e zero fallimenti**; dettagli in jvm-results.json |
| Compilazione Kotlin dell’app | Riuscita |
| Pacchetto demo | Esportato in schema 2 e validato con JSON Schema |
| APK debug 0.2.0-alpha | Generato; firma APK v2 verificata, stesso certificato del precedente APK locale 0.1 |
| Android Lint | **0 errori, 17 avvisi** relativi a dipendenze/Gradle più recenti; nessuna soppressione |
| Manifest APK | minSdk 26, targetSdk 36, nessun permesso INTERNET |
| Test Compose, tablet emulato Android 10/API 29 | **1 scenario completo superato**, inclusi PIN, creazione manuale del percorso, missione, pubblicazione e visualizzazione nelle sezioni |

## Nuova copertura

Catalogo vuoto al primo avvio, esempio facoltativo non assegnato, nuovi profili senza assegnazioni implicite, pubblicazione e visibilità per destinatario, rinomina e cambio Regno, aggiornamento delle assegnazioni, conservazione del completamento per contenuti invariati, conservazione dello storico quando cambiano le prove, conclusione di sessioni sulla versione precedente, rimozione dell’assegnazione senza perdita dello storico, isolamento di profili e avventure, missioni disattivate, premi unici dopo rinomina e modifica della ricompensa, rollback delle pubblicazioni non valide, giorno locale nel cambio dell’ora legale, deduplicazione dei completamenti trasferiti, compatibilità dei pacchetti schema 1 e 2.

Il test Compose esteso crea manualmente dall’Officina un percorso di Lingue e una missione personalizzata, pubblica verso il profilo e verifica i nomi in Avventura, Mappa e Allenamento. Entrambi i job della [workflow 48151751098](https://github.com/CodingCat92/Lumina/actions/runs/48151751098) sono riusciti sul commit `9c1f34455f7eb3bfa20c78314cd027333934976d`. Sono quindi passati 67 test JVM/Room e 1 scenario Compose. Il [report 0.1](RESULTS-0.1.md) conserva le verifiche precedenti.

## Limiti della verifica

Non ancora collaudati tablet fisici/API 26 effettiva, audit TalkBack e tastiera, riavvio del dispositivo e crash nel mezzo di tutte le operazioni, modifica PIN/cooldown su dispositivo, import/export SAF completo, ripristino su secondo dispositivo, prestazioni con archivi grandi e verifica pedagogica professionale. Ricreare un’Activity non equivale a riavviare il tablet. Schema SQL invariato (1); nessuna migrazione distruttiva.

## Difetto individuato durante il collaudo

La prima esecuzione della 0.2 ([workflow 48150911603](https://github.com/CodingCat92/Lumina/actions/runs/48150911603)) ha superato il job JVM/build/Lint ma il test Compose è fallito al primo avvio. Il mutex della coda di salvataggio veniva inizializzato dopo il blocco `init` del ViewModel: l’avvio non raggiungeva lo stato pronto. L’inizializzazione è stata anticipata; la verifica su dispositivo è stata ripetuta con successo.

APK locale consegnato: `Lumina-0.2.0-alpha-debug.apk`, SHA-256 `8e0c4b514f354d2e5627c6e39f7a0bee193fa91cb184c54868072a3010a160de`. Gli APK ricompilati nei runner CI usano una chiave debug propria e possono avere hash e certificato diversi.
