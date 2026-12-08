# Report di verifica — 0.1.0-alpha

Verifiche realmente eseguite il 2026-12-08. Nessuna dichiarazione di conformità completa alla specifica 1.0.

| Verifica | Esito osservato |
|---|---|
| LearningTest | 28 test superati, 0 errori |
| PackageTest | 9 test superati, 0 errori |
| RepositoryTest (Room/Robolectric, API 28) | 12 test superati, 0 errori |
| Totale JVM | **49 test superati**; riepilogo macchina in jvm-results.json |
| Build Kotlin/Java Android | Riuscita |
| APK debug | Generato; firma APK v2 verificata con apksigner |
| Manifest APK | minSdk 26, targetSdk 36, nessun permesso INTERNET |
| Android Lint, verifica finale locale | **0 errori, 17 avvisi**, tutti relativi a versioni più recenti di dipendenze/Gradle; nessun avviso soppresso |
| OnboardingTest su GitHub, tablet emulato Android 10/API 29 | **1 test Compose superato**: PIN confermato, creazione profilo, persistenza dopo ricreazione Activity, rifiuto PIN errato, sblocco e blocco Officina |
| Pacchetto demo | Esportato e riletto; manifest conforme allo schema JSON; sette tappe |

Il test su dispositivo è verificato dai log del [job device-test](https://github.com/CodingCat92/Lumina/actions/runs/48082147660/job/147532811430), terminato con BUILD SUCCESSFUL alle 14:35 UTC. La prima esecuzione complessiva della workflow è fallita nel job verify per un problema di setup SDK (`tools` rimosso); la configurazione è stata corretta. Non confondere il risultato del singolo job con quello dell’intera workflow. La successiva workflow [48083580791](https://github.com/CodingCat92/Lumina/actions/runs/48083580791) ha completato con successo entrambi i job per la 0.1.

## Problemi incontrati e risolti

- Errore di compilazione Kotlin: smart cast di una proprietà nullable di un altro modulo; confronto booleano reso esplicito.
- Primo test Robolectric fermo prima dei casi: worker senza proxy per il download del runtime; propagazione delle impostazioni JVM corretta.
- Avvio locale emulatore API 26 tentato senza KVM, rimasto offline; processo fermato. Nessun test locale su dispositivo dichiarato superato.
- Cache incrementale delle risorse dopo spostamento icona: merge delle risorse rieseguito; la risorsa è stata ritrovata.
- Salvataggio diario e apertura di una nota corretti durante revisione del codice.

## Copertura significativa

Normalizzazione configurabile, set di scelte e ordine, risposte aperte non valutate, concetti mai verificati, evidenza dopo aiuto 4, pluralità di attività per consolidamento, pesi temporali, intervalli di ripasso, esclusione dei concetti non incontrati, curve XP, soglie, copie e ID, validazione demo, integrità e limiti dei pacchetti, PIN KDF, autenticità dei backup, blocco delle operazioni amministrative, isolamento dei profili, premi unici, cascata selettiva, progressione, recupero mirato e checkpoint obsoleti.

## Non ancora verificato

Tablet fisici/API 26 effettiva, audit TalkBack e tastiera, migrazioni da versioni precedenti (database iniziale v1), riavvio del dispositivo e crash nel mezzo di tutte le operazioni, modifica PIN/cooldown su dispositivo, import/export SAF completo, ripristino su secondo dispositivo, prestazioni con archivi grandi e verifica pedagogica professionale. Ricreare un’Activity non equivale a riavviare il tablet. Non dichiarare questi punti superati.
