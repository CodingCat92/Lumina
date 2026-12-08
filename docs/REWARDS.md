# Punteggi e ricompense

Quattro sistemi distinti: XP generali, punti delle quattro caratteristiche, cristalli e padronanza. La padronanza non viene ricavata dagli XP.

| Evento nell’alpha | Punti | Chiave idempotente |
|---|---:|---|
| Prima risposta corretta senza soluzione completa | Potere arcano 10 | `correct:activityId` |
| Correttezza entro sfida, oppure modalità con timer disattivato | Precisione 5 | `focus:activityId` |
| Tappa completata per la prima volta | Impegno 25, cristalli 5 | `unit:unitId` |
| Riflessone completata | Crescita 20 | `reflection:activityId` |
| Difficoltà precedente superata | Crescita 15 | `recovered:activityId` |
| Capitolo completato | Impegno 100, Crescita 50, cristalli 25 | `chapter:chapterId` |
| Ripasso programmato completato | Impegno 15, Precisione 15 | `review:conceptId:dueDate` |
| Obiettivo giornaliero definito dal docente | Cristalli configurabili (0–10.000) | `mission:adventureId:missionId:date` |

Le missioni sono verificate dopo le risposte e al completamento della sessione, usando gli eventi del solo profilo e percorso. I completamenti trasferiti tra versioni contano una volta per tappa. Data locale e ID persistente della missione determinano l’unicità del premio; rinominare o cambiare il premio non duplica i crediti della stessa giornata. Le missioni disattivate non assegnano premi. Non ci sono missioni imposte su una nuova installazione. Non sono previste penalità. La stessa prova può essere ripetuta liberamente, ma il premio principale non si moltiplica. Il riferimento del ripasso è la scadenza autorizzata dal motore, non un identificativo scelto dall’utente.

La chiave primaria di `rewards` è `(profileId,eventKey)`: lo stesso evento può premiare profili diversi una volta ciascuno. `INSERT IGNORE` e transazione Room impediscono duplicazioni dopo doppio invio o interruzione.

XP = Potere arcano + Impegno + Precisione + Crescita. Il livello successivo richiede `100 + 50 × (livello−1)` XP; il totale cumulativo non si riduce. Esempio: 125 XP totali → livello 2, 25/150 verso il livello 3. Novizio 1–9, Esploratore 10–24, Custode da 25.

Il radar e le barre mostrano il progresso verso il prossimo traguardo di 100 punti per ciascuna caratteristica; i valori cumulativi sono mostrati separatamente. La diminuzione della barra al passaggio di traguardo non sottrae punti.

Le configurazioni di molti valori sono presenti in `LearningRules`; l’editor completo dell’economia, la ricompensa per consolidamento e il negozio cosmetico non sono ancora implementati. I cristalli vengono registrati, ma non hanno ancora una funzione di acquisto. Gli incantesimi attuali sono sblocchi simbolici descrittivi senza bonus didattici.
