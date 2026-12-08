# Memoria di Lumina

Il motore è deterministico, locale e non generativo. I risultati sono stime didattiche, non misurazioni infallibili.

## Evidenze

Ogni tentativo registra profilo, sessione, versione, prova, nuclei, risposta, risultato nullable, aiuto massimo, tempo e data. Le esposizioni informative rimangono nel registro con correttezza `null`. Il livello 4 resta registrato ma non entra nella stima di padronanza. Risposte aperte e riflessioni non vengono valutate automaticamente.

Per ciascun nucleo, ordinare cronologicamente le evidenze valutabili, escludere l’aiuto 4 e prendere le ultime `evidenceWindow` (default 10). Il punteggio del tentativo è 1,00 / 0,85 / 0,70 / 0,50 per risposta corretta con aiuto 0 / 1 / 2 / 3; è 0 per risposta errata.

Per l’indice cronologico `i` nella finestra, il peso è `recentWeight^i × autonomy`, con `recentWeight=1,15` e `autonomy=1,25` per aiuto 0, altrimenti 1. La stima è `somma(peso × punteggio) / somma(peso)`.

Nessuna evidenza → Non ancora valutato. Sotto 40% → Da rinforzare; 40–59% → In apprendimento; 60–79% → In consolidamento. Per Consolidato servono almeno 80%, tre evidenze valide e almeno due attività distinte; un punteggio alto con poche evidenze resta In consolidamento. Ripetere una sola attività non basta.

## Avanzamento

Tutte le prove obbligatorie devono risultare completate. In modalità completamento questo basta. In modalità padronanza si usa la percentuale delle prove obbligatorie valutabili il cui ultimo esito è corretto con aiuto <4, default 70%. Questo criterio di sblocco è distinto dalla stima ponderata dei nuclei. Le prove informative, aperte e metacognitive non entrano nel denominatore.

La ripresa dopo una tappa non superata seleziona prove senza esito, errate o con soluzione visualizzata. I successi precedenti restano validi. Una tappa già completata può sempre essere ripetuta.

## Ripasso

Intervalli iniziali: 1, 3, 7, 14, 30 giorni. Primo successo autonomo → 1 giorno. Successo autonomo quando il ripasso è dovuto → intervallo successivo, fermandosi all’ultimo. Difficoltà o aiuto → intervallo precedente, minimo un giorno. Le ripetizioni prima della scadenza non fanno crescere artificialmente l’intervallo.

Candidati: prova valutabile, abilitata dal docente, almeno un nucleo in scadenza, tutti i nuclei già incontrati, tappa accessibile della versione assegnata. Si preferisce una prova diversa dall’ultima. Massimo tre prove nella sessione iniziale di ripasso; non è un limite al numero di contenuti memorizzabili. Se mancano materiali, non vengono generati.

## Limiti attuali

Le proporzioni di contenuti nuovi/ripasso, lo scaffolding automatico e l’interleaving durante le tappe non sono ancora implementati. Le formule hanno configurazione nel modello, mentre il pannello visuale espone per ora modalità e soglia di avanzamento. I report usano i parametri predefiniti per la stima aggregata e richiedono ulteriore lavoro per configurazioni individuali. Test: `LearningTest` e `RepositoryTest`.
