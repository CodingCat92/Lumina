package it.lumina.domain

object Demo {
    fun adventure(): Adventure {
        val topics = listOf(
            Triple("La struttura della Terra", "La Terra ha una struttura a strati: crosta, mantello e nucleo. La crosta è lo strato più esterno. Il mantello è prevalentemente solido, ma può deformarsi lentamente; non è un oceano di magma.", "crosta"),
            Triple("Magma e lava", "Il magma è roccia fusa, con cristalli e gas, presente in profondità. Quando raggiunge la superficie e perde parte dei gas prende il nome di lava.", "lava"),
            Triple("Dentro il vulcano", "Il magma può accumularsi nella camera magmatica. Risale lungo il condotto vulcanico ed esce da una bocca, spesso situata in un cratere.", "camera magmatica"),
            Triple("Tipologie di vulcani", "I vulcani a scudo sono ampi e hanno pendii dolci, formati soprattutto da lave fluide. Gli stratovulcani hanno spesso pendii più ripidi e alternano lave e materiali piroclastici.", "a scudo"),
            Triple("Le eruzioni vulcaniche", "Nelle eruzioni effusive prevale la fuoriuscita di lava. Nelle eruzioni esplosive vengono proiettati gas, cenere e frammenti. Viscosità del magma e gas influenzano lo stile eruttivo.", "effusive"),
            Triple("Consolidamento", "Colleghiamo le scoperte: il magma si trova in profondità, la lava in superficie. Il materiale risale attraverso i condotti. I vulcani e le loro eruzioni possono avere caratteristiche diverse.", "magma"),
            Triple("La Grande Sfida", "Il cristallo della Terra custodisce ciò che hai scoperto. Per riaccenderlo, ricostruisci il viaggio del magma e spiega le tue scelte. Puoi usare gli aiuti: ogni tentativo è un'occasione per imparare.", "lava")
        )
        val questions = listOf(
            "Qual è lo strato più esterno della Terra?", "Come si chiama il magma che raggiunge la superficie?", "Dove può accumularsi il magma?",
            "Quale tipo di vulcano ha generalmente pendii dolci?", "Come si chiamano le eruzioni in cui prevalgono colate di lava?", "Come si chiama la roccia fusa in profondità?", "Che cosa fuoriesce durante un'eruzione effusiva?"
        )
        val distractors = listOf(listOf("nucleo","mantello"),listOf("crosta","cenere"),listOf("nel nucleo terrestre","solo nel cratere"),listOf("stratovulcano","ogni vulcano ha pendii uguali"),listOf("esplosive","nessuna eruzione"),listOf("lava","crosta"),listOf("il nucleo","solo cristalli solidi"))
        val concepts=topics.take(5).mapIndexed { i,t -> Concept("demo-concept-$i",t.first,t.second) }
        val units=topics.mapIndexed { i,t ->
            val cid=concepts[minOf(i,4)].id
            val opts=(listOf(t.third)+distractors[i]).mapIndexed { j,s -> Option("demo-$i-option-$j",s) }
            val hints=listOf("Rileggi la scheda di scoperta.","Cerca le parole che descrivono posizione o forma.","Collega la domanda alla definizione: ${t.second}","La soluzione è: ${t.third}.")
            val quiz=Activity("demo-$i-quiz","La prova del Custode",ActivityType.SINGLE,questions[i],options=opts,answers=listOf(opts.first().id),hints=hints,explanation=t.second,concepts=listOf(cid))
            val completion=Activity("demo-$i-completion","Recupero attivo",ActivityType.COMPLETION,questions[i],answers=listOf(t.third),hints=hints,explanation=t.second,concepts=listOf(cid))
            val alternative=if(i==2 || i==5) Activity("demo-$i-match","Collega le scoperte",ActivityType.MATCH,"Associa ogni parola alla sua definizione.", options=listOf(Option("magma","Magma","Roccia fusa in profondità"),Option("lava","Lava","Roccia fusa in superficie")),answers=listOf("Roccia fusa in profondità","Roccia fusa in superficie"),hints=listOf("Osserva la posizione: sotto terra oppure in superficie."),concepts=listOf(concepts[1].id))
            else if(i==6) Activity("demo-$i-order","Il viaggio del magma",ActivityType.ORDER,"Ordina le tappe del viaggio verso la superficie.", options=listOf(Option("camera","Camera magmatica"),Option("condotto","Condotto"),Option("superficie","Superficie")), answers=listOf("camera","condotto","superficie"),concepts=listOf(concepts[2].id),hints=listOf("Parti dall'accumulo in profondità."))
            else Activity("demo-$i-tf","Uno sguardo attento",ActivityType.TRUE_FALSE,"Il mantello terrestre è interamente liquido.", options=listOf(Option("true","Vero"),Option("false","Falso")), answers=listOf("false"),hints=listOf("Rileggi la scoperta sugli strati della Terra."),explanation=topics[0].second,concepts=listOf(concepts[0].id))
            UnitContent("demo-unit-$i",t.first,listOf(
                Activity("demo-$i-text","Scoperta",ActivityType.TEXT,"${i+1}. ${t.first}",t.second,concepts=listOf(cid)),
                quiz,completion,alternative,
                Activity("demo-$i-reflect","Specchio della conoscenza",ActivityType.REFLECTION,"Che cosa hai imparato? Quale passaggio vorresti approfondire?",required=true,reviewable=false)
            ))
        }
        return Adventure("demo-earth","Il pianeta Terra","Scienze",listOf(Chapter("demo-volcano","Il mistero dei vulcani","Terre di fuoco","Un antico cristallo ha perso la sua luce. Insieme al tuo Custode, scopri i segreti della Terra per riaccenderlo.",concepts,units)))
    }
}
