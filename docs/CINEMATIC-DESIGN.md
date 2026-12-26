# Direzione artistica di Lumina · Versione 0.10.0-alpha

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

## Il sentiero e il Custode

La Mappa del mondo affianca al sentiero dipinto le schede delle tappe. In verticale le schede scorrono dall’alto in basso. Nella vista panoramica orizzontale scorrono da sinistra a destra. Il capitolo selezionato determina il paesaggio intorno alla strada. Per i capitoli con più di tre tappe, o quando lo spazio è ridotto, la scena mostra solo l’etichetta della tappa corrente. L’elenco mantiene tutte le tappe e i loro stati.

`MapRoad.kt` segue il selciato dell’illustrazione con curve di Bézier. La distanza percorsa sulla curva determina la posizione e la cadenza. La direzione locale determina l’angolazione del Custode e la profondità modifica la sua dimensione. `MapPanorama.kt` applica la stessa inquadratura alla strada e alla creatura, così l’ombra resta sul selciato anche durante lo zoom.

`MapTrail.kt` permette il viaggio fra tappe consecutive accessibili della stessa versione. Al cambio di capitolo una dissolvenza raccorda l’uscita alla nuova entrata. **Salta** porta alla scheda di destinazione. Con **Riduci animazioni** il passaggio è immediato. Focus, contrasto elevato, testo molto grande o poca altezza disponibile lasciano spazio alle sole schede.

## Il cielo del Custode

Il centro della costellazione mostra il potere. I quattro punti cardinali ospitano gli elementi e otto posizioni sono riservate all’equipaggiamento. Quando si seleziona un elemento, `ConstellationSky.kt` illumina i collegamenti con gli oggetti che forniscono bonus diretti o condivisi. Il pannello di dettaglio compare accanto alla scena sugli schermi larghi e sotto di essa quando lo spazio si restringe.

**Figura celeste** apre il disegno della specie e della forma visibile. `AstralAtlas.kt` fornisce i vertici comuni alle stelle e ai segmenti. `AstralFigure.kt` li proietta insieme durante la rotazione. Con le animazioni ridotte o il risparmio energetico, il disegno appare completo e fermo.

**Vista testuale** presenta gli stessi valori, collegamenti, eventi e simulazioni. Si attiva anche automaticamente con Focus, contrasto elevato, caratteri ingranditi oltre il 122% o una larghezza disponibile inferiore a 360 dp. La [guida ai Tesori](TESORI.md#leggi-la-costellazione) descrive i comandi.

## Lettura e accessibilità

Cinzel e Nunito sono i caratteri principali. Il Grimorio usa un carattere con grazie per i titoli dei concetti. Chi sceglie Atkinson Hyperlegible lo ritrova anche nei titoli. Le schede e le finestre di dialogo usano una trama di pergamena con bordi e ombre adattati al tema. Focus e contrasto elevato sostituiscono la pergamena con una superficie uniforme e aprono direttamente l’elenco dei progressi.

Il Grimorio mostra una pagina alla volta o due pagine affiancate in orizzontale se la larghezza e la dimensione del testo lo consentono. Le vignette e il sigillo accompagnano la pagina quando gira. Lo stato di padronanza è scritto accanto al sigillo. La ricerca considera capitolo, titolo e definizione. **Indietro** e **Sfoglia** consentono di voltare pagina senza trascinarla. Il contatore segnala il cambio di pagina ai servizi di accessibilità.

Durante i quiz il pulsante principale rimane fuori dall’area scorrevole. Dopo una conferma, il contenuto riparte dall’alto con l’esito prima della domanda. Gli aiuti e i comandi secondari possono andare a capo. Nel multiplayer anche il pulsante per passare il tablet resta in basso.

## Risorse locali e limiti

`CinematicArt.kt` carica gli atlanti PNG e WebP da `drawable-nodpi`. `BitmapRegionDecoder` decodifica su `Dispatchers.IO` la porzione richiesta, campionata in base alla dimensione di visualizzazione. La cache delle immagini decodificate ha un limite di 24 MiB. `Illuminations.kt` associa gli oggetti alle illustrazioni e condivide le texture fra i pannelli. `Design.kt` applica le preferenze di colore e leggibilità.

Il sentiero usa una cache separata. `TrailGuardian.kt` carica su `Dispatchers.IO` un atlante per la forma visibile e conserva in cache un solo atlante. Il rig tridimensionale produce i fotogrammi prima della distribuzione. Sul tablet Compose seleziona il fotogramma e lo orienta secondo il senso di marcia. Lo zoom conserva i limiti di dettaglio delle immagini locali. Per provenienza e licenze consulta [Asset e licenze](ASSETS.md).
