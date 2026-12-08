# Report di verifica — 0.1.0-alpha

Stato durante lo sviluppo, 2026-12-08. Questo documento viene aggiornato con gli esiti finali prima della consegna.

- 37 test JVM di LearningTest e PackageTest eseguiti e superati nella seconda build locale.
- Compilazione Kotlin dell’app riuscita nella seconda build.
- Test Room/Robolectric: prima esecuzione interrotta dal mancato download del runtime Android (proxy non ereditato dal worker). Configurazione corretta, nuova esecuzione in corso.
- Android Lint e packaging APK: verifica finale in corso.
- Emulatore locale API 26: avvio tentato, ma rimasto offline senza accelerazione hardware; nessun test su dispositivo dichiarato superato. Processo fermato dopo la verifica della mancata disponibilità.
- Test Compose configurato in GitHub Actions su emulatore con KVM. L’esito deve essere verificato dopo il push.

Non ancora collaudati: tablet fisici, audit TalkBack, migrazioni da versioni precedenti (database iniziale v1), riavvio del dispositivo e crash nel mezzo di tutte le operazioni, ripristino SAF completo e intero curriculum manuale su tablet. La matrice dei requisiti non equivale a un report di test.
