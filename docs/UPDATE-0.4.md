# Officina, testi AI e ospite — 0.4

Gerarchia: Regno > Avventura > Capitolo > Tappa. Tappa e blocco coincidono. Le letture precedono un gruppo di quiz; il ripasso consente di richiamare le letture. Solo scelta singola, multipla e vero/falso sono proposti come nuovi esercizi valutabili. Le vecchie tipologie restano decodificabili per preservare lo storico e devono essere convertite dal docente.

## Officina

Azzeramenti contiene il cambio Custode, il riavvio di un percorso, l’azzeramento di un profilo, l’eliminazione definitiva del percorso e il ripristino totale. Ogni cancellazione richiede conferma. Ripristino totale richiede il PIN corrente e usa il servizio Android di cancellazione dei dati: l’app si chiude; riaprirla per configurarla da zero. I backup esportati fuori dall’app non vengono eliminati.

Ricominciare un percorso conserva premi e registro anti-duplicazione. Azzera profilo elimina anche premi e diario, ma conserva nome, preferenze, assegnazioni e contenuti. La scelta del nuovo Custode richiede autorizzazione docente.

Eliminare un percorso cancella versioni, assegnazioni, sessioni, risposte e progressi collegati per tutti i profili, conservando i premi già ottenuti. Archivia è l’alternativa reversibile.

## Testo AI

> Questa pagina descrive la versione 0.4. Dalla 0.7 usa la [guida aggiornata a Lumina Script 2](SCRIPT.md). Il formato JSON precedente rimane leggibile.

Selezionare ambito e destinazione, compilare argomenti e quantità, copiare il prompt. Incollare la risposta dell’assistente esterno e controllare l’anteprima. Il documento strutturato è JSON generato dall’assistente: il docente usa i moduli dell’app e non deve scrivere codice. Formato `lumina-authoring-1`, con elenco `adventures` conforme ai modelli. Capitoli e tappe parziali sono restituiti in un contenitore ed estratti dall’app. ID rimappati all’importazione. Salvataggio in bozza, mai pubblicazione automatica. Per una sostituzione selezionare esplicitamente l’elemento e confermare.

Le quantità sono obiettivi riportati nel prompt e confrontabili nell’anteprima; gli esuberi di parole non bloccano. Il docente controlla accuratezza, pertinenza, quantità e soluzioni. Non vengono inviati dati dall’app e non occorrono API. Non si può garantire una precisa lunghezza del testo prodotto da un’AI esterna. Il conteggio parole separa elementi tramite spazi; righe significa interruzioni nel testo, non righe visive sul dispositivo.

## Multiplayer

In Officina > Multiplayer selezionare alunno, avventura assegnata, tappe consecutive, numero di quiz per giocatore e Custode dell’ospite. La prima tappa deve essere accessibile. Sono richiesti almeno due volte i quiz per giocatore. La divisione alterna domande ordinate per difficoltà e tipo; i duplicati testuali normalizzati non vengono usati due volte. Il docente deve verificare equivalenza didattica e assenza di duplicati semantici: non è un controllo AI.

Leggere insieme, poi passare il tablet a ogni turno. Soluzioni e spiegazioni sono differite alla fine della tappa. Durante i turni è disponibile Rileggi; gli indizi che potrebbero anticipare soluzioni non vengono mostrati. L’ospite riceve 10 punti temporanei per risposta corretta. L’alunno conserva la contabilità ordinaria e la protezione dai premi duplicati. Il completamento considera i quiz assegnati all’alunno, non quelli dell’ospite.

Riprendi multiplayer riapre la sessione salvata. Risposte confermate e risultati persistono sul dispositivo fino a conclusione o abbandono. Le risposte non ancora confermate non fanno parte dello storico. Non viene creato un profilo ospite. Le sessioni ospite non vengono esportate nei backup; i dati permanenti dell’alunno sì.

## Compatibilità

Database 1 → 2: rimozione dell’unicità di sessione/cursore nei tentativi per conservare i nuovi tentativi dopo errore; aggiunta della tabella games con cancellazione a cascata sul profilo. Nessuna cancellazione automatica di contenuti o PIN. Il certificato stabile resta invariato.

Le copie delle guerre mondiali già create restano di proprietà del docente: eliminarle esplicitamente se non servono. La rimozione riguarda le proposte iniziali nell’Officina, non una cancellazione remota dei dati.

## Correzione 0.4.1: Testo AI

Il pulsante di controllo esegue l’analisi in background e apre una finestra di risultato. Il campo di incollaggio ha altezza limitata: errori e comandi non vengono spinti fuori dalla schermata da un testo lungo. Il documento valido si apre in anteprima; occorre comunque Salva come bozza e confermare, poi pubblicare dall’Officina.

Il prompt include il contratto di output, uno schema JSON completo (domain/src/main/resources/authoring/schema.json), un esempio con nucleo dichiarato e collegato, e una lista di controlli finali. La generazione richiede oggetti concepts con id/title/definition e riferimenti per ID nelle attività. Un prompt non può garantire il comportamento di un servizio AI esterno; l’importatore verifica struttura e riferimenti.

Per compatibilità con il testo Manzoni segnalato, si accettano gli escape Markdown delle parentesi solo fuori dalle stringhe e gli elenchi di nomi dei nuclei. I nomi sono collegati a identificativi interni; quelli non ancora dichiarati sono aggiunti solo nel formato per nomi. Le schede nuove hanno definizione vuota e sono segnalate al docente: l’app non inventa spiegazioni. ID mancanti nel formato canonico, riferimenti ambigui e risposte corrette inesistenti restano errori bloccanti. Non vengono corretti automaticamente i fatti storici, le risposte o il testo delle letture. I nomi diversi non vengono unificati per somiglianza semantica.
