# I Regni viventi · Guida alla versione 0.8

[La Cripta](screenshots/0.8.0/app-tesori.png) · [Scelta del premio](screenshots/0.8.0/app-forziere.png) · [Inventario](screenshots/0.8.0/app-inventario.png)

## Primo acquisto

Apri **Tesori** dal menu o tocca il saldo dei cristalli. La Cripta mostra i sei forzieri. **Mostra premi** è gratuito. Scegli un oggetto, controlla costo e saldo residuo e premi **Conferma**. Annullando, il saldo resta invariato. Si usano esclusivamente cristalli di gioco.

| Forziere | Rarità | Prezzo iniziale | Bonus base |
| --- | --- | ---: | ---: |
| dell’Avventuriero | Comune | 25 | 5 |
| Runico | Non comune | 50 | 10 |
| Arcano | Raro | 100 | 20 |
| Celestiale | Epico | 200 | 35 |
| degli Antichi | Leggendario | 400 | 60 |
| Primordiale | Mitico | 750 | 100 |

Ogni rarità contiene venti oggetti. La scelta comprende i primi tre disponibili in ordine di catalogo, escludendo gli oggetti posseduti o disabilitati dal docente. Quando ne restano meno di tre, la scelta si riduce. Nessuna estrazione casuale. Il primo completamento di un capitolo dona un’apertura runica e quello di un’avventura un’apertura celestiale, se i regali e i forzieri sono attivi. Se i premi disponibili per quella rarità sono già esauriti o coperti dalle aperture accumulate, si riceve un frammento aggiuntivo per la Forgia. L’app usa prima le aperture regalo della rarità scelta.

### Un esempio da provare

Se hai 55 cristalli, apri **Mostra premi** sotto il Forziere dell’Avventuriero. Con i prezzi iniziali puoi spendere 25 cristalli per la Corona delle Radici Antiche. Te ne restano 30. Premi **Indossa** per ottenere 5 punti di Intelligenza del Custode. Se hai un frammento, puoi spendere altri 10 cristalli alla Forgia per passare a 6 punti. Rimangono 20 cristalli e il tuo livello di esperienza resta invariato.

## Inventario, set e Forgia

In **Inventario** confronta i bonus e premi **Indossa**. Gli otto spazi sono testa, corpo, dorso, collo, zampe, reliquia, cristallo e aura. Puoi sostituire un oggetto alla volta e conservare gli altri. **Equipaggiamento** offre una selezione automatica che cerca una buona combinazione per il potere totale o per la caratteristica preferita. Usa una ricerca per set e miglioramenti successivi. Il massimo matematico globale non è garantito.

Ogni ambientazione ha dodici oggetti. Due pezzi indossati dello stesso set aggiungono 15 Intelligenza, tre aggiungono anche 25 Concentrazione e quattro aggiungono anche 50 Crescita e un’aura. Il bonus finale è configurabile. La schermata mostra i punti base e quelli forniti dall’equipaggiamento. Gli XP, le regole didattiche e le risposte corrette restano indipendenti dall’equipaggiamento.

La **Forgia** porta un oggetto fino al quinto livello. Ogni nuova tappa dona due frammenti e ogni ripasso programmato ne dona uno. I passaggi richiedono 1, 2, 3 e 4 frammenti e inizialmente 10, 20, 30 e 40 cristalli. La riuscita è garantita. Le maggiorazioni di riferimento sono 0%, 10%, 20%, 35% e 50% del valore base, arrotondate per difetto. Ogni passaggio garantisce almeno un punto aggiuntivo. Per esempio, un oggetto comune passa da 5 a 6, 7, 8 e 9 punti. Verifica il valore indicato prima di spendere.

## Custodi e sfide

Le forme si sbloccano ai livelli 1, 10 e 25. Nella pagina **Custode** scegli una forma già ottenuta, rivedi il rituale o attiva la selezione automatica. Il passaggio di livello è automatico. Il rituale è facoltativo. Il docente può cambiare specie mantenendo nome personalizzato, saldo, equipaggiamento e progressi.

| Livello 1 | Livello 10 | Livello 25 |
| --- | --- | --- |
| Fenn | Fennar | Aurelion |
| Drako | Drakthor | Vaelthar |
| Nyx | Nythara | Astralis |
| Milo | Sylvan | Eldoryn |
| Nami | Neraya | Thalassia |

[Galleria delle quindici forme](screenshots/0.8.0/README.md) · [Il Santuario](screenshots/0.8.0/app-santuario.png)

Scegli **Custode → Apri il Santuario** e tocca un nome sbloccato. Dopo la prima evoluzione puoi anche premere **Confronta le forme** e osservare i ritratti affiancati. La scelta nel Santuario riguarda soltanto la consultazione. Usa **Ingrandisci** o allarga due dita per vedere i dettagli. Trascina l’immagine ingrandita e premi **Ripristina vista** per tornare alla figura intera.

Ogni specie ha un richiamo. Per Fenn cerca **Braci solari**, per Drako **Fioritura di ametiste**, per Nyx **Volta stellata**, per Milo **Foglie d’oro** e per Nami **Danza delle maree**. Il richiamo accompagna il ritratto con un effetto animato, se la grafica e le preferenze di accessibilità lo consentono. Gli oggetti indossati compaiono nell’elenco **Equipaggiamento attivo**. Gli abiti raffigurati nell’illustrazione appartengono alla forma.

**Incantesimi** mostra dieci effetti e la potenza richiesta. Il potere è la somma degli XP base e dei bonus attivi. Nell’ultima tappa di ciascun capitolo con quiz, una delle tre creature della Grande Sfida accompagna le domande. Le risposte corrette attivano la magia equipaggiata. Gli errori lasciano disponibili ripasso, spiegazione e avanzamento. Il passaggio si apre al completamento. Non ci sono vite, danni subiti o bonus sui risultati. La sfida è una rappresentazione narrativa del quiz.

**Torna al sentiero** apre la mappa del corso assegnato dopo una tappa ordinaria. Un medaglione del Custode segue il passaggio fra i nodi. In **Progressi**, tocca le foglie e i frutti dell’albero per leggere i concetti incontrati. Rimane disponibile l’elenco testuale.

## Configurazione del docente

In **Officina → Economia e Custodi**, scegli il profilo e regola prezzi, bonus per rarità, disponibilità dei singoli oggetti, soglie, regali, incontri, costi e premi. Salva prima di passare a un altro profilo. Gli importi per tappa sono ora quelli del profilo. Il campo storico `unitCrystals` rimane leggibile per compatibilità. Le variazioni del valore degli oggetti si riflettono anche sugli oggetti posseduti. La variazione dei costi non modifica le spese già registrate.

In **Percorsi → Struttura**, attiva la reliquia prima della prima conclusione dell’avventura. Scegli titolo, storia, illustrazione, rarità e caratteristica. Pubblica la nuova versione e assegnala. La reliquia viene conservata all’atto del primo completamento e usa lo spazio Reliquia. Nessuna assegnazione retroattiva su avventure già premiate. Anche **Testo AI** può suggerire una reliquia. Il docente sceglie i valori definitivi.

## Animazione e accessibilità

In **Accessibilità** scegli Essenziale, Bilanciata, Cinematografica o Ultra. Il profilo iniziale è Cinematografica. Imposta ora del giorno e clima, particelle, intro e sequenze. Il risparmio energetico limita gli effetti atmosferici. Focus, contrasto elevato e riduzione delle animazioni disattivano i movimenti decorativi. L’introduzione appare ai successivi avvii con un profilo già esistente. Premi **Salta** per chiuderla. Le preferenze audio continuano a essere individuali.

## Cosa viene conservato

Il backup completo include inventario, costi del docente, saldi, reliquie, forme e preferenze. Salva separatamente eventuali suoni personalizzati. Il riavvio del solo percorso mantiene le ricompense e impedisce di riceverle due volte. Il reset del profilo azzera il suo inventario. Il ripristino di fabbrica cancella tutti i dati locali.
