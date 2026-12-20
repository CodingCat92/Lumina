# Direzione cinematografica — Lumina

La direzione scelta dal proprietario è il realismo cinematografico su tutta l’app. Materiali fisici credibili, luce naturale, profondità atmosferica, ottone anticato e magia discreta sostituiscono le precedenti creature geometriche e le colline disegnate con Canvas.

## Inventario e applicazione

- Cinque Custodi, ciascuno con tre ritratti coerenti: Novizio, Esploratore, Custode. I ritratti sono immagini, non modelli 3D o animazioni articolate. In 0.8 ogni creatura cambia corporatura, silhouette, gesto e tratti magici con la crescita. Il [Santuario](TESORI.md) permette di confrontare le forme già ottenute. Le apparenze sono illustrate. Particelle, incantesimi ed effetti di trasformazione sono animati separatamente.
- Dieci ambientazioni selezionabili dal docente, utilizzate nelle intestazioni dei capitoli e nella mappa. I nomi personalizzati non vengono riscritti: quando non corrispondono al catalogo, si utilizza il panorama generale di Lumina.
- Panorama del mondo, biblioteca, giardino, osservatorio, studio del diario e banco dell’Officina.
- Sedici oggetti illustrati per navigazione, cristalli, incantesimi, ricompense e stati delle tappe.
- Emblema originale nell’icona adattiva Android e nella navigazione tablet. Il simbolo monocromatico rimane vettoriale per le icone a tema del sistema.
- Titoli Cinzel; testi Nunito o Atkinson Hyperlegible. Pannelli chiari in pergamena oppure ardesia nella modalità scura; bordi, ombre e pulsanti coordinati. Frecce e comandi di sistema conservano simboli leggibili e semantica Android.

## Responsabilità e dati

`CinematicArt.kt` contiene il catalogo e il caricamento delle immagini. `Design.kt` definisce colori, tipografia, pannelli, pulsanti e icone comuni. Le schermate scelgono l’immagine in base alla propria funzione e ai dati del capitolo. Nessun contenuto didattico, PIN, assegnazione o progresso è modificato dal restyling. Il database resta alla versione 2.

Gli atlanti originali sono conservati in `drawable-nodpi`; il ritaglio avviene soltanto durante la decodifica Android. `BitmapRegionDecoder` carica la regione necessaria su `Dispatchers.IO`, con campionamento per la dimensione richiesta e cache massima di 24 MiB. Le immagini non sono scaricate da Internet. Nessuna dipendenza grafica o servizio remoto aggiunto.

La mappa mantiene un sentiero sinuoso con nodi collegati e usa elementi lazy per le singole tappe, evitando una bitmap o un Canvas alto quanto un percorso arbitrariamente lungo. Le condizioni di sblocco restano quelle globali del percorso e non ripartono a ogni capitolo.

## Accessibilità

Focus e contrasto elevato eliminano le intestazioni scenografiche e le icone decorative dalla navigazione. I contenuti didattici sono su pannelli uniformi; nessun testo di lettura viene incorporato nelle immagini. Il carattere ad alta leggibilità si applica anche ai titoli. Le preferenze di colore e dimensione del testo esistenti sono preservate. I comandi conservano gli stati disabilitati, il focus, il ripple e le descrizioni accessibili. In verticale la navigazione diventa compatta; in orizzontale, sui tablet sufficientemente larghi, appare la barra laterale.

## Limiti artistici

Il realismo è illustrativo: non viene introdotto un motore 3D. Espressioni animate, lip-sync, abiti liberamente combinabili e illustrazioni specifiche per ogni contenuto scritto dal docente non sono prodotti da questo aggiornamento. Le immagini scientifiche o storiche di terzi e il testo delle lezioni non vengono alterati. Il generatore esterno usato nello sviluppo degli asset non fa parte dell’app e non genera contenuti sul tablet.

## Sfondi dei Regni dalla 0.6.1-alpha

La schermata Avventura usa i Giardini della conoscenza come sfondo fisso. Il riquadro del viaggio e i capitoli conservano le illustrazioni del percorso selezionato. Il PIN docente compare davanti alla Biblioteca arcana. La velatura più chiara in alto mantiene leggibili i comandi e si attenua intorno alla scheda di accesso. Dopo lo sblocco, l'editor mantiene il fondo neutro.

Il menu laterale mostra la Cittadella delle stelle. L'inquadratura è spostata verso l'osservatorio per il formato stretto e verticale. La scena resta ferma durante lo scorrimento. Il menu compatto in verticale conserva la sua disposizione.

I tre sfondi riutilizzano le immagini locali e la cache del gioco. Il livello decorativo è separato dai testi e dai controlli. La tinta di Avventura e del PIN passa dalla pergamena al blu notte in modalità scura. Il menu laterale mantiene il blu notte. Focus e contrasto elevato escludono queste immagini.

## Continuità della mappa

Il paesaggio riempie la porzione visibile dell'atlante. Ogni tappa disegna solo il proprio tratto di sentiero e il suo contenuto. I capitoli consecutivi con la stessa illustrazione condividono la scena, anche quando il docente usa nomi personalizzati che rimandano allo stesso panorama generale.

Durante lo scorrimento il paesaggio si sposta lentamente in base alla posizione delle righe, comprese quelle con titoli su più righe. L'ingrandimento uniforme del 18% lascia un margine per il movimento verticale. Quando un nuovo capitolo entra dal basso, la nuova immagine si sovrappone gradualmente alla precedente. La transizione segue il dito in entrambe le direzioni e si ferma al rilascio, terminata l'inerzia della lista. Non viene creata un'immagine alta quanto il percorso.

Con Riduci animazioni lo sfondo resta fermo e cambia al passaggio del capitolo al centro dello schermo. Focus e contrasto elevato presentano le tappe su schede senza panorama.
