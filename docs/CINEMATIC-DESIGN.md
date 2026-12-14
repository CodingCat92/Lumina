# Direzione cinematografica — Lumina 0.5

La direzione scelta dal proprietario è il realismo cinematografico su tutta l’app. Materiali fisici credibili, luce naturale, profondità atmosferica, ottone anticato e magia discreta sostituiscono le precedenti creature geometriche e le colline disegnate con Canvas.

## Inventario e applicazione

- Cinque Custodi, ciascuno con tre ritratti coerenti: Novizio, Esploratore, Custode. I ritratti sono immagini, non modelli 3D o animazioni articolate. Le evoluzioni cambiano abiti, ornamenti e luce senza cambiare specie.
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
