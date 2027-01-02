# Asset e licenze

## Bestiario · 0.14.0-alpha

`app/src/main/res/drawable-nodpi/boss_atlas.png` è un’illustrazione originale realizzata con Image Generation di OpenAI per Lumina. I dodici ritratti sono disposti su quattro colonne e tre righe di 362 × 362 pixel. L’ordine è quello del bestiario in `Duel.kt`. Le illustrazioni degli avversari restano ancorate alle loro posizioni mentre il motore Compose anima luci, incantesimi, difese e impatti. I Custodi riusano gli atlanti e le pose del sentiero. La sfida facoltativa del Lupo astrale include una copia di `observatory.webp`.

## Sentiero e costellazioni · 0.10.0-alpha

I due sfondi sono illustrazioni originali create per Lumina con Image Generation di OpenAI. Il gioco li legge offline da `app/src/main/res/drawable-nodpi/`, dove si trovano anche gli atlanti di movimento dei Custodi.

| File | Dimensioni in pixel | Uso |
| --- | --- | --- |
| `pilgrim_road.webp` | 1586 × 992 | Strada dipinta nella Mappa del mondo. Le curve e le porte di riferimento sono definite in `MapRoad.kt`. |
| `observatory.webp` | 1672 × 941 | Sfondo del cielo interattivo e della Figura celeste. |
| `walk_<specie>_<forma>.webp` | 1920 × 1920 ciascuno | 15 atlanti trasparenti, uno per ciascuna combinazione di specie e forma. |

### Come sono animati i Custodi

`scripts/motion/guardians.cpp` definisce i modelli tridimensionali originali e il rig di movimento, cioè le articolazioni che coordinano corpo, zampe, coda e ali. Il programma calcola le pose e l’illuminazione prima della distribuzione. I ritratti del Santuario restano risorse indipendenti.

I nomi dei file combinano `fenn`, `drako`, `nyx`, `milo` o `nami` con il numero di forma da 1 a 3. Ogni atlante ha una griglia di 10 × 10 celle da 192 × 192 pixel. Si legge per righe, da sinistra a destra. Le quattro angolazioni occupano 25 celle ciascuna, con 20 fotogrammi in movimento e 5 a riposo. In totale sono 1.500 fotogrammi.

Per rigenerare i 15 atlanti su Linux, dalla radice del progetto esegui `bash scripts/motion/rebuild.sh`. Servono Bash, g++ con C++17 e `libwebp.so.7`. Lo script compila il programma in una cartella temporanea e riscrive i file `walk_*.webp` nelle risorse Android. Gli sfondi e i ritratti restano invariati. L’app usa direttamente i WebP già inclusi.

### Disegni realizzati in codice

`AstralAtlas.kt` definisce le stelle e i tracciati originali di volpe, drago, gufo, cervo e lontra nelle tre forme. `AstralFigure.kt` disegna queste figure sul cielo dell’osservatorio. Gli elementi della costellazione riusano le immagini degli incantesimi, dei Tesori e delle reliquie. `ManuscriptBook.kt` disegna le vignette del libro e della penna con calamaio. `ManuscriptPaper.kt` aggiunge bordi, ombre e ornamenti alla trama della pergamena.

## Risorse illustrate della versione 0.9

Le nuove illustrazioni sono state generate appositamente per Lumina con Image Generation di OpenAI. Le risorse Android in `app/src/main/res/drawable-nodpi/` sono state codificate in WebP con ImageMagick. Un atlante riunisce più illustrazioni in una singola immagine. Nella tabella, le dimensioni indicano colonne × righe.

| File | Contenuto e uso |
| --- | --- |
| `sigil.webp` | Emblema trasparente per la navigazione e l’introduzione, ricavato da `lumina_emblem.png` |
| `regalia.webp` | 4 × 4 simboli trasparenti per i comandi e i menu, a partire da `artifacts.png` |
| `materials.webp` | 2 × 2 campioni di pergamena, cuoio blu, cuoio viola e oro per pannelli e pulsanti |
| `tree_world.webp` | Albero della conoscenza con radici, ramificazioni e sentiero |
| `sprigs.webp` | 2 × 2 germogli, foglie, fiori e frutti trasparenti sui rami in crescita |
| `tree_gems.webp` | 3 × 2 simboli dell’albero. Seme, germoglio e foglia nella prima fila. Fiore, frutto e cristallo nella seconda |
| `treasury_0.webp` … `treasury_9.webp` | Dieci atlanti da 4 × 3 pezzi, uno per ciascuna ambientazione |
| `open_vault.webp` | 3 × 2 forzieri aperti, generati prendendo come riferimento le prime due file di `crypt.png` |
| `forge_world.webp` | Scena della Forgia con incudine, fornace e cristalli |
| `incantations.webp` | 4 × 3 illustrazioni di magie, di cui le prime dieci corrispondono agli incantesimi del catalogo |
| `medallions.webp` | 4 × 3 medaglioni per l’album, le missioni e il percorso |

I dieci atlanti dei Tesori seguono l’ordine delle ambientazioni, dalla Foresta incantata ai Giardini della conoscenza. La prima riga di ciascuno mostra corona, veste, mantello e amuleto. La seconda raccoglie bracciali, clessidra, cuore e velo. L’ultima contiene diadema, corazza, ali e sigillo. La posizione di un’immagine nell’atlante è distinta dall’identificativo persistente dell’oggetto.

Il gioco riutilizza le illustrazioni dei forzieri chiusi e degli avversari in `crypt.png`. I movimenti di camera, i bagliori, le particelle e le dissolvenze sono realizzati con Jetpack Compose.

## Edizione cinematografica 0.5

Le immagini della tabella si trovano in `app/src/main/res/drawable-nodpi/`. Sono state generate appositamente per Lumina con lo strumento Image Generation di OpenAI il 13 dicembre 2026, su richiesta del proprietario. Sono immagini fantasy originali di progetto, senza personaggi o loghi di Dungeons & Dragons o Duolingo. Il richiamo ai manuali fantasy indica l’atmosfera ricercata e non implica affiliazione o licenza di quei marchi. Non si presume esclusività delle immagini generate.

| File | Contenuto / ritaglio runtime |
| --- | --- |
| realms_one.png | 2 × 2 · foresta, biblioteca, rovine, isole celesti |
| realms_two.png | 2 × 2 · fuoco, regno sommerso, montagne dei cristalli, deserto |
| realms_three.png | 2 × 2 · cittadella, giardini, diario, officina |
| world_vista.png | Panorama generale di Lumina |
| artifacts.png | 4 × 4 · bussola, mappa, Custode, clessidra, Grimorio, medaglia, diario, albero, impostazioni, strumenti, cristalli, lucchetto, fiamma, sfera, chiave, gemma |
| lumina_emblem.png | Emblema originale per l’icona adattiva Android |

Il catalogo Kotlin definisce i ritagli delle immagini, disponibili offline. Il simbolo monocromatico Android è una geometria originale.

## Custodi e Santuario 0.8

I cinque trittici dei Custodi sono stati ridisegnati per Lumina il 20 dicembre 2026 con Image Generation di OpenAI. Le quindici illustrazioni fantasy adottano un realismo cinematografico. Le tre colonne di ciascun trittico corrispondono, da sinistra a destra, alle forme Novizio, Esploratore e Custode.

| Risorsa Android | Soggetto |
| --- | --- |
| `guardian_fenn` | Volpe arcana |
| `guardian_drako` | Drago dei cristalli |
| `guardian_nyx` | Gufo delle stelle |
| `guardian_milo` | Spirito della foresta |
| `guardian_nami` | Spirito delle acque |

Il Santuario consente di ingrandire i ritratti delle forme sbloccate e di interagire con gli effetti atmosferici. L’equipaggiamento compare in una sezione separata. Il ritratto conserva l’aspetto originale di ogni forma.

## Tesori 0.8

L’immagine `app/src/main/res/drawable-nodpi/crypt.png`, generata per Lumina con Image Generation di OpenAI il 20 dicembre 2026, contiene sei forzieri nelle prime due righe e tre avversari nell’ultima. `ArtBitmaps` ritaglia le nove illustrazioni al momento dell’uso.

Nella versione 0.8 il gioco disegnava le icone dell’equipaggiamento direttamente con codice. Dalla 0.9 ogni pezzo ha un’illustrazione nel proprio atlante.

## Caratteri e simboli funzionali

- Cinzel, Nunito e Atkinson Hyperlegible provengono da Google Fonts e sono distribuiti con la SIL Open Font License 1.1. Copie delle licenze in `docs/licenses/`.
- Le icone funzionali AndroidX Material sono distribuite con licenza Apache 2.0. Sono usate per frecce, modifica, conferma e modalità accessibili.

Le immagini sono fornite al proprietario per questo progetto. Non è stata scelta autonomamente una licenza open source per codice e asset. La pubblicazione su GitHub non equivale a una licenza generale di riuso. Prima di una distribuzione con licenza aperta, il proprietario dovrà esplicitare la propria scelta.

La [guida alla direzione artistica](CINEMATIC-DESIGN.md) descrive le scelte di composizione, l’accessibilità e i limiti delle illustrazioni.

## Audio 0.8

I sei brani, incluso il tema, le dieci atmosfere e i 72 effetti sono descritti in [audio/README.md](audio/README.md). La libreria combina composizioni originali, sintesi sonora e campioni VSCO 2 Community Edition CC0. I nove effetti dei Tesori sono sintetizzati senza campioni esterni. Provenienza, revisione e hash dei campioni sono in [audio/SAMPLES.json](audio/SAMPLES.json). La [licenza integrale](licenses/VSCO-2-CE-CC0.txt) e gli script di composizione e rendering sono versionati.
