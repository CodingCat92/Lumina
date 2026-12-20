# Asset e licenze

## Edizione cinematografica 0.5

Le immagini della tabella si trovano in `app/src/main/res/drawable-nodpi/`. Sono state generate appositamente per Lumina con lo strumento Image Generation di OpenAI il 13 dicembre 2026, su richiesta del proprietario. Sono immagini fantasy originali di progetto, senza personaggi o loghi di Dungeons & Dragons o Duolingo. Il richiamo ai manuali fantasy è una direzione d’atmosfera; non implica affiliazione o licenza di quei marchi. Non si presume esclusività delle immagini generate.

| File | Contenuto / ritaglio runtime |
| --- | --- |
| realms_one.png | 2×2: foresta, biblioteca, rovine, isole celesti |
| realms_two.png | 2×2: fuoco, regno sommerso, montagne dei cristalli, deserto |
| realms_three.png | 2×2: cittadella, giardini, diario, officina |
| world_vista.png | Panorama generale di Lumina |
| artifacts.png | 4×4: bussola, mappa, Custode, clessidra, Grimorio, medaglia, diario, albero, impostazioni, strumenti, cristalli, lucchetto, fiamma, sfera, chiave, gemma |
| lumina_emblem.png | Emblema per navigazione e icona adattiva Android |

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

Il codice del progetto disegna le icone dei 120 oggetti e gli effetti di clima, magia e Forgia. Le varianti dell’equipaggiamento condividono forme e colori per categoria e rarità.

## Caratteri e simboli funzionali

- Cinzel, Nunito e Atkinson Hyperlegible: Google Fonts, SIL Open Font License 1.1. Copie delle licenze in `docs/licenses/`.
- Icone funzionali AndroidX Material: Apache 2.0. Restano utilizzate per frecce, modifica, conferma e modalità accessibili; non sono attribuite come illustrazioni originali.

Le immagini sono fornite al proprietario per questo progetto. Non è stata scelta autonomamente una licenza open source per codice e asset. La pubblicazione su GitHub non equivale a una licenza generale di riuso. Prima di una distribuzione con licenza aperta, il proprietario dovrà esplicitare la propria scelta.

Vedere `CINEMATIC-DESIGN.md` per applicazione, accessibilità e limiti artistici.

## Audio 0.8

I sei brani, incluso il tema, le dieci atmosfere e i 72 effetti sono descritti in [audio/README.md](audio/README.md). La libreria combina composizioni originali, sintesi sonora e campioni VSCO 2 Community Edition CC0. I nove effetti dei Tesori sono sintetizzati senza campioni esterni. Provenienza, revisione e hash dei campioni sono in [audio/SAMPLES.json](audio/SAMPLES.json). La [licenza integrale](licenses/VSCO-2-CE-CC0.txt) e gli script di composizione e rendering sono versionati.
