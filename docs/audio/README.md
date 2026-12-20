# Il suono di Lumina — 0.8.0-alpha

[Ascolta il tema in MP3](Lumina-tema-originale.mp3)

Il tema **Lumina · Il sapere è un mondo da esplorare** è una composizione originale di circa 76 secondi, scritta per questo progetto. Il motivo Re–La–Sol–Fa–Mi–Re attraversa una prima esposizione raccolta, un'apertura orchestrale e un ritorno più disteso. Un coro sintetico senza parole accompagna il passaggio centrale. La partitura usa campioni orchestrali VSCO 2 Community Edition, distribuiti sotto CC0, con orchestrazione, dinamiche, panorama stereo e riverbero elaborati offline.

## Libreria distribuita

- 6 brani: tema di Lumina, Tra le pagine del cielo, L'officina delle costellazioni, Il respiro dei Custodi, Oltre il portale, La luce delle scoperte.
- 10 atmosfere, una per ciascuna ambientazione grafica. Sono paesaggi sonori costruiti con rumore filtrato, risonanze e dettagli campionati; non registrazioni sul campo.
- 72 effetti in 24 famiglie da tre varianti. Comprendono le cinque firme dei Custodi, feedback, aiuti, pagine, portali, incantesimi e traguardi. La versione 0.8 aggiunge nove suoni sintetizzati in stereo per i forzieri, la Forgia e gli incantesimi della Grande Sfida.

Il catalogo completo è in `app/src/main/assets/audio/catalog.json`. Gli Ogg Vorbis stereo sono inclusi nell'APK, senza rete o servizi remoti. La libreria occupa circa 16 MiB. I contenuti musicali sono originali per il progetto; i singoli campioni strumentali sono di terzi e accreditati in [SAMPLES.json](SAMPLES.json) e nella [licenza CC0](../licenses/VSCO-2-CE-CC0.txt). Non si rivendica un'esecuzione dal vivo o una garanzia di esclusività su sequenze musicali elementari.

## Uso

L'audio parte **disattivato**, anche per i profili già esistenti: aprire il pulsante dell'altoparlante nella barra superiore oppure Accessibilità e scegliere **Cinematico** o **Discreto**. **Silenzioso** interrompe musica, ambienti, effetti e lettura vocale. I volumi sono personali e persistono per profilo; il volume hardware del dispositivo continua ad avere effetto.

Musica, ambienti, effetti e voce hanno regolazioni separate. In Focus le basi sono spente e gli effetti essenziali sono facoltativi. Durante una lettura vocale locale le basi scendono al 15% del volume configurato. La voce si interrompe uscendo dalla schermata o passando in background.

In multiplayer il passaggio del tablet usa un effetto neutro, senza segnalare la correttezza all'altro partecipante. Gli effetti non modificano punteggi, soglie o progressione.

## Officina → Suoni e musica

- **Libreria:** ricerca, filtro per categoria, durata, provenienza, anteprima e arresto. Le anteprime hanno volume moderato al 65% del volume multimediale; la musica di fondo viene silenziata temporaneamente.
- **Associazioni:** scegliere tutta Lumina, un Custode, un'ambientazione, un capitolo o una tappa, poi l'evento. Per gli effetti si possono selezionare più varianti; per le basi una traccia. La precedenza è tappa → capitolo → ambientazione → Custode → globale → automatico. Una scelta vuota significa silenzio esplicito; ripristinare l'automatico rimuove l'override.
- **Importa e conserva:** importazione locale di audio compatibile con Android, massimo 20 MB e 3 minuti per file. Titolo e provenienza/licenza obbligatori. Il file viene copiato nello spazio privato dell'app, senza conservare dipendenze dal documento esterno. Il PIN viene richiesto nuovamente al ritorno dal selettore Android, come per gli altri trasferimenti.
- **Volumi:** preferenze del profilo attivo.

Tutte le modifiche alla libreria e alle associazioni sono controllate anche nel repository mediante la sessione docente. L'alunno può regolare o spegnere l'audio ma non modificare i contenuti sonori. La cancellazione di un file importato richiede conferma e rimuove i suoi collegamenti. Le associazioni senza altre varianti tornano automatiche.

Le scelte sonore sono personalizzazioni dell'installazione applicate subito. Non cambiano la versione dei contenuti didattici. Le associazioni a tappe e capitoli usano i loro ID persistenti: rinominare non le rompe; una copia indipendente con nuovi ID richiede nuove associazioni.

## Conservazione e aggiornamenti

Gli aggiornamenti con lo stesso applicationId e certificato preservano preferenze, file privati e PIN. Il ripristino totale elimina anche i suoni importati e le associazioni.

Il backup cifrato didattico conserva i volumi nei profili. **Per conservare i file audio importati e le associazioni esportare anche il pacchetto `.luminasound`** dal pannello audio. Questo archivio separato non contiene PIN, credenziali o progressi; non è cifrato. Non inserirvi registrazioni personali se si intende condividerlo pubblicamente.

Il pacchetto ZIP contiene `library.json` (schema 1) e file `custom_<sha256>.audio`. All'importazione vengono controllati schema, nomi, duplicati, hash, categorie, durata e tracce effettivamente audio. Limiti di espansione: 20 MiB per file, 2 MiB per manifest, 82 MiB complessivi e 1024 voci per trasferimento. I conflitti di associazione vengono rifiutati prima di cambiare la configurazione; le associazioni identiche si possono reimportare. Per un ripristino su un altro tablet ripristinare prima il backup didattico, così che gli ID dei capitoli e delle tappe restino gli stessi, poi la libreria sonora.

## Architettura e casi limite

`domain/Audio.kt` contiene modelli, precedenze e regole di guadagno, testabili senza Android. `SoundRepository` conserva la configurazione con AtomicFile e copia i file in uno spazio privato; nessun cambiamento dello schema Room o delle credenziali. Il PIN non viene esportato.

`LuminaAudio` usa Android Media3: due voci per ciascuna base per transizioni graduali, una voce per gli effetti e una per l'anteprima. Il mixer riserva margine per la somma delle tracce, anche con tutti i cursori al massimo. Le varianti evitano ripetizioni consecutive; gli eventi ravvicinati vengono limitati e i suoni secondari non interrompono un traguardo. Le celebrazioni concorrenti vengono sintetizzate privilegiando evoluzione, livello, Achievement e completamento, senza impilarle.

La perdita di audio focus mette in pausa o abbassa il mix secondo la richiesta Android. Background e pausa didattica fermano la riproduzione; scollegare le cuffie sospende l'audio fino alla riattivazione esplicita. Le risorse native vengono rilasciate alla distruzione definitiva del ViewModel. Un file non riproducibile produce un messaggio e non impedisce di proseguire le attività.

Non sono introdotti servizi in background, accesso al microfono, download audio durante l'uso o generazione musicale nell'app. I file audio didattici multimediali generici rimangono soggetti alle limitazioni funzionali dell'alpha; il volume voce e l'attenuazione sono collegati alla sintesi vocale locale disponibile.

## Riproducibilità

1. Installare Python 3 con NumPy/SciPy e FFmpeg con encoder libvorbis.
2. Eseguire `python3 scripts/audio/fetch_samples.py`: scarica solo i campioni indicati dalla revisione VSCO fissata nel manifest, con la licenza.
3. Eseguire `python3 scripts/audio/render_library.py`: genera partiture eseguibili, effetti, atmosfere, catalogo e misure dei render.
4. Eseguire `python3 scripts/audio/render_treasures.py` per generare i nove effetti dei Tesori e aggiungerli al catalogo.
5. Eseguire `python3 scripts/audio/check_library.py` per ricontrollare gli Ogg con FFmpeg.
6. Per creare la versione da ascolto con dissolvenza finale, eseguire `ffmpeg -i app/src/main/assets/audio/music_lumina.ogg -af 'afade=t=in:d=0.4,afade=t=out:st=72.7:d=3' -c:a libmp3lame -b:a 192k docs/audio/Lumina-tema-originale.mp3`.
7. Eseguire i controlli documentati nel report dei test. I campioni sorgente e i WAV intermedi sono esclusi da Git; gli Ogg sono versionati per rendere la build Android indipendente dagli strumenti musicali.

Gli aggiornamenti del motore non cambiano la composizione già distribuita. Le prove su un emulatore non sostituiscono l'ascolto su diversi tablet e cuffie.
