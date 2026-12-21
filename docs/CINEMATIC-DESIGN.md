# Direzione artistica di Lumina · Versione 0.9

I quindici ritratti dei Custodi danno il tono alle altre illustrazioni. La luce attraversa i rami dell’Albero della conoscenza, il metallo dei forzieri riflette il colore del tesoro e le braci illuminano l’incudine della Forgia. Il gioco usa immagini locali, con effetti di luce e movimenti animati da Jetpack Compose.

## Orientarsi fra le sezioni

Il menu laterale si apre sulla Cittadella delle stelle. La posizione dell’osservatorio resta fissa durante lo scorrimento. Il sigillo di Lumina misura 80 dp, rispetto ai precedenti 64 dp. Lo sfondo trasparente lascia intravedere il paesaggio anche tra il cristallo e l’anello. Con gli effetti attivi compaiono un alone viola e un riflesso sulla pietra. La navigazione compatta lascia spazio al titolo della sezione e ai comandi del profilo.

Ogni ambiente ha una velatura che si adatta al tema chiaro o scuro. La parte superiore protegge il contrasto di menu e comandi.

| Dove | Paesaggio di fondo |
| --- | --- |
| Primo avvio | Panorama di Lumina |
| Avventura | Giardini della conoscenza |
| Custode e Progressi | Foresta incantata |
| Allenamento e multiplayer | Isole celesti |
| Grimorio e accesso con PIN | Biblioteca arcana |
| Achievement | Rovine dimenticate |
| Tesori | Montagne dei cristalli |
| Diario | Studio dell’esploratore |
| Mappa e Accessibilità | Cittadella delle stelle |
| Officina aperta | Banco di lavoro del docente |

Le scene interne possono variare. Per esempio, la Cripta dei Tesori mostra le rovine e l’esame di un oggetto richiama l’ambientazione del suo set. Il docente sceglie fra dieci ambientazioni per i capitoli. Un nome personalizzato rimane invariato anche quando il gioco deve ricorrere al panorama generale.

## L’albero esplorabile

Il modello in `KnowledgeModel.kt` ricostruisce i rami dalle assegnazioni del profilo e dai filtri attivi. Per ogni avventura riunisce i tentativi relativi alle attività presenti nel percorso e legge i completamenti della versione assegnata. I concetti compaiono dopo la prima esposizione. Foglie, fiori, frutti e cristalli rappresentano stati calcolati dai dati del profilo. Le soglie e le date dei ripassi rimangono quelle del motore didattico.

`KnowledgeScene.kt` proietta i simboli sulla stessa illustrazione a ogni livello di ingrandimento. Una traccia di luce sale dalle radici verso il punto scelto. I riflessi e tre piani di polline si muovono a velocità diverse per dare profondità. Il trascinamento manuale interrompe il movimento automatico della visuale. Su un ramo esplorato, un nuovo ramoscello si allunga fino alla gemma. I germogli, le foglie, i fiori e i frutti seguono i dati del profilo. La sagoma dipinta del tronco resta fissa.

`KnowledgeTree.kt` affianca alla scena i dettagli del ramo sui tablet larghi e li colloca sotto l’immagine negli spazi più stretti. I simboli sull’albero sono divisi in gruppi. L’elenco permette di raggiungere tutti gli elementi con i loro nomi interi. La [guida dell’esploratore](STUDENT.md#esplora-lalbero-della-conoscenza) descrive i comandi e il ripasso.

## Forzieri, Forgia e Custodi

- I sei forzieri hanno due illustrazioni ciascuno, chiuso e aperto. La sequenza avvicina la visuale, illumina la serratura e passa in dissolvenza al forziere aperto. Il premio appare con il proprio nome, livello e bonus.
- I dieci set hanno dodici oggetti ciascuno. **Esamina** apre una vista ingrandibile e un confronto dei bonus. La Forgia usa una scena dedicata con incudine, scintille e bagliori sincronizzati con i colpi.
- Le sequenze partono dopo il salvataggio dell’acquisto o del potenziamento. **Salta** modifica soltanto la presentazione del risultato.
- Ogni Custode ha tre ritratti con corporatura, postura e tratti magici distinti. Nel [Santuario](TESORI.md) si possono confrontare le forme sbloccate. Gli abiti dipinti appartengono alla forma scelta. L’equipaggiamento attivo appare in un elenco separato.
- Le Grandi Sfide mostrano il Custode, l’avversario e la magia selezionata. L’effetto dell’incantesimo accompagna la risposta corretta. La valutazione resta affidata alle regole della prova.

## Continuità della mappa

Il paesaggio riempie la porzione visibile dell’atlante. Ogni tappa disegna solo il proprio tratto di sentiero. I capitoli consecutivi con la stessa illustrazione condividono la scena. Durante lo scorrimento il paesaggio si sposta lentamente in base alla posizione delle righe, comprese quelle con titoli su più righe. Un margine di ingrandimento del 18% consente il movimento verticale. L’immagine del capitolo successivo si sovrappone gradualmente alla precedente. La transizione segue il dito in entrambe le direzioni.

**Riduci animazioni** mantiene fermo lo sfondo e cambia il panorama al passaggio del capitolo al centro dello schermo. Focus e contrasto elevato presentano le tappe su schede senza panorama.

## Lettura e accessibilità

I titoli usano Cinzel, i testi Nunito. Chi sceglie Atkinson Hyperlegible lo ritrova anche nei titoli. Le superfici richiamano pergamena, cuoio e metallo. Le letture, il Grimorio e il Diario seguono la composizione di una pagina rilegata. Il testo rimane separato dalle immagini e segue la dimensione scelta dal profilo.

Le medaglie delle missioni e le carte dell’album affiancano quantità, condizioni e date. **Modalità Focus** e **Contrasto elevato** rimuovono i paesaggi decorativi, usano icone funzionali per i menu e aprono direttamente l’elenco dei progressi. **Riduci animazioni** permette di conservare le illustrazioni senza gli spostamenti automatici dell’albero. I controlli per selezionare un ramo e ingrandire la scena sono disponibili anche senza gesti a due dita.

## Risorse locali e limiti

`CinematicArt.kt` carica gli atlanti PNG e WebP da `drawable-nodpi`. `BitmapRegionDecoder` decodifica su `Dispatchers.IO` la porzione richiesta, campionata in base alla dimensione di visualizzazione. La cache delle immagini decodificate ha un limite di 24 MiB. `Illuminations.kt` associa gli oggetti alle illustrazioni e condivide le texture fra i pannelli. `Design.kt` applica le preferenze di colore e leggibilità.

Le scene sono illustrazioni bidimensionali con movimenti della visuale, particelle e luci. Il gesto di ingrandimento esplora i dettagli disponibili nella risorsa locale. I personaggi non hanno articolazioni tridimensionali. Il gioco non genera immagini sul dispositivo e non modifica il testo delle lezioni. Per provenienza e licenze consulta [Asset e licenze](ASSETS.md).
