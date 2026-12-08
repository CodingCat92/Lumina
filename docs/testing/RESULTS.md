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
| Build APK e Lint | Verifica finale in corso; report aggiornato dopo l’esito |
| Test Compose su tablet emulato | Scenario ampliato e compilato; esecuzione della 0.2 ancora da verificare |

## Nuova copertura

Catalogo vuoto al primo avvio, esempio facoltativo non assegnato, nuovi profili senza assegnazioni implicite, pubblicazione e visibilità per destinatario, rinomina e cambio Regno, aggiornamento delle assegnazioni, conservazione del completamento per contenuti invariati, conservazione dello storico quando cambiano le prove, conclusione di sessioni sulla versione precedente, rimozione dell’assegnazione senza perdita dello storico, isolamento di profili e avventure, missioni disattivate, premi unici dopo rinomina e modifica della ricompensa, rollback delle pubblicazioni non valide, giorno locale nel cambio dell’ora legale, deduplicazione dei completamenti trasferiti, compatibilità dei pacchetti schema 1 e 2.

Il test Compose esteso crea manualmente dall’Officina un percorso di Lingue e una missione personalizzata, pubblica verso il profilo e verifica i nomi in Avventura, Mappa e Allenamento. L’esito del test precedente sul PIN è documentato nel [report 0.1](RESULTS-0.1.md) e non sostituisce l’esecuzione di questo nuovo scenario.

## Limiti della verifica

Non ancora collaudati tablet fisici/API 26 effettiva, audit TalkBack e tastiera, riavvio del dispositivo e crash nel mezzo di tutte le operazioni, modifica PIN/cooldown su dispositivo, import/export SAF completo, ripristino su secondo dispositivo, prestazioni con archivi grandi e verifica pedagogica professionale. Ricreare un’Activity non equivale a riavviare il tablet. Schema SQL invariato (1); nessuna migrazione distruttiva.
