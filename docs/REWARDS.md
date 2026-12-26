# Punteggi e ricompense

Ogni profilo ha un saldo di cristalli, quattro caratteristiche di base, un inventario e una stima della padronanza. L’equipaggiamento modifica il potere del Custode. La padronanza dipende soltanto dalle prove didattiche.

## Premi iniziali

| Evento | Premio | Chiave per profilo |
|---|---|---|
| Prima risposta corretta senza soluzione completa | Intelligenza 10 | `correct:activityId` |
| Risposta corretta senza soluzione completa entro il tempo della sfida o con timer disattivato nel profilo | Concentrazione 5 | `focus:activityId` |
| Primo successo dopo un errore sulla stessa prova, senza soluzione completa | Crescita 15, 10 cristalli | `recovered:activityId` |
| Riflessione completata | Crescita 20 | `reflection:activityId` |
| Tappa completata | Impegno 25, 15 cristalli, 2 frammenti | `unit:unitId` |
| Capitolo completato | Impegno 100, Crescita 50, 50 cristalli, apertura runica | `chapter:chapterId` |
| Avventura completata | 150 cristalli, apertura celestiale e reliquia se prevista | `adventure:adventureId` |
| Ripasso programmato completato | Impegno 15, Concentrazione 15, 10 cristalli, 1 frammento | `review:conceptId:dueDate` |
| Nuova carta Achievement | 10 cristalli | `badge:titolo` |
| Missione giornaliera | 0–10.000 cristalli, secondo la missione | `mission:adventureId:missionId:date` |

Le aperture regalo richiedono che il docente abbia abilitato sia i forzieri sia i regali. Se mancano oggetti disponibili oltre a quelli coperti dalle aperture già accumulate, il premio diventa un frammento.

Ogni premio si ottiene una volta per chiave. Le ripetizioni libere restano disponibili. Il ripasso usa la scadenza fissata dal motore didattico. Le missioni contano gli eventi della sola avventura assegnata al profilo, secondo il calendario locale. Rinominare una missione o modificare la ricompensa non duplica il premio già ricevuto.

## Livelli e potere

Gli XP sono la somma dei punti base di Intelligenza, Impegno, Concentrazione e Crescita. Il livello successivo richiede `100 + 50 × (livello − 1)` XP aggiuntivi. Con 125 XP totali si è al livello 2, con 25 su 150 verso il livello 3. Nella costellazione, la barra di ciascun elemento indica quanto manca al prossimo traguardo di 100 punti base della singola caratteristica. Il livello del Custode segue invece gli XP complessivi.

| Direzione | Elemento | Qualità nella costellazione | Caratteristica di base |
| --- | --- | --- | --- |
| Nord | Etere | Potere arcano | Intelligenza |
| Est | Fuoco | Forza interiore | Impegno |
| Sud | Acqua | Precisione magica | Concentrazione |
| Ovest | Terra | Energia vitale | Crescita |

Le **Stelle della crescita** elencano per ciascun elemento gli incrementi positivi del profilo, dal più recente, con data, motivo, punti assegnati e totale progressivo. Per esempio, un ripasso programmato da 15 Impegno e 15 Concentrazione compare sia in Fuoco sia in Acqua. I 10 cristalli del ripasso vanno nel saldo. Gli acquisti e i bonus degli oggetti lasciano invariati i traguardi.

Nel riepilogo di una sessione individuale, **Guarda nel cielo** compare quando i tentativi o il completamento hanno generato nuovi XP. Ripetere una prova già premiata non ripropone gli XP precedenti come nuova crescita.

Le tre forme si sbloccano di base ai livelli 1, 10 e 25. Il potere è la somma di XP e bonus attivi degli oggetti, dei set e della reliquia. Determina gli incantesimi utilizzabili nelle sfide. Cambiare equipaggiamento lascia invariati XP, livello e risposte registrate.

## Spese e impostazioni

In **Tesori** si sceglie il premio prima di confermare la spesa. Le aperture regalo della stessa rarità hanno precedenza sui cristalli. La Forgia richiede cristalli e frammenti. Il saldo e l’inventario cambiano nella stessa transazione Room. Le chiavi `chest:itemId` e `forge:itemId:livelloDiPartenza` impediscono addebiti duplicati per lo stesso acquisto.

Il docente regola prezzi, bonus, regali, cristalli e soglie evolutive in **Officina → Economia e Custodi** per ciascun profilo. I nuovi premi di tappa usano `Economy.unit`. I documenti precedenti conservano il campo storico `LearningRules.unitCrystals`. Per costi, set e potenziamenti consulta la [guida ai Tesori](TESORI.md).
