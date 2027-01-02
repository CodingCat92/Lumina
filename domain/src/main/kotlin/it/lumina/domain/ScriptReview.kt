package it.lumina.domain

data class ScriptIssue(val place:String,val reason:String,val activityId:String? = null,val error:Boolean = false)
data class ScriptReview(val document:ScriptDocument,val issues:List<ScriptIssue>,val counts:List<String>) {
    val invalidIds=issues.filter { it.error }.mapNotNull { it.activityId }.toSet()
    val structural=issues.any { it.error && it.activityId==null }
    val summary get() = counts.joinToString("\n")+"\n"+document.notices.joinToString("\n")+
        "\n${invalidIds.size} attività da correggere · ${issues.count { !it.error }} avvisi"
    fun validDrafts():List<Adventure> {
        require(!structural) { "Correggi prima la struttura." }
        return document.adventures.map { a -> a.copy(chapters=a.chapters.map { c ->
            c.copy(units=c.units.map { u -> u.copy(activities=u.activities.filterNot { it.id in invalidIds }) })
        }) }
    }
}

object ScriptReviewEngine {
    fun problems(a:Activity):List<String> = buildList {
        addAll(Validator.activity(a))
        if (a.type==ActivityType.TEXT && a.body.isBlank()) add("Manca il testo della lettura.")
        if (a.type==ActivityType.TRUE_FALSE && (a.options.size!=2 ||
                a.options.map { it.text.trim().lowercase() }.toSet()!=setOf("vero","falso"))) add("Servono Vero e Falso.")
        if (a.type==ActivityType.MULTIPLE && a.answers.distinct().size<2) add("Indica almeno due risposte corrette.")
        if(a.type != ActivityType.MATCH && a.type in AiAuthoring.quizTypes && a.options.distinctBy { it.text.trim().lowercase() }.size!=a.options.size)
            add("Opzioni duplicate.")
    }
    fun check(doc:ScriptDocument,s:ScriptSpec,includeReadingLength:Boolean=true):ScriptReview {
        val issues=mutableListOf<ScriptIssue>()
        val counts=mutableListOf<String>()
        val paths=doc.adventures
        val chapters=paths.flatMap { it.chapters }
        val units=chapters.flatMap { it.units }
        val all=units.flatMap { it.activities }
        val quizzes=all.filter { it.type in AiAuthoring.quizTypes }
        val n=s.paths.toLong()*s.chapterCount*s.unitCount
        fun count(label:String,expected:Long,actual:Int) {
            counts.add("$label · $expected / $actual"+if(expected!=actual.toLong()) "  ≠" else "")
        }
        fun flag(place:String,text:String,fatal:Boolean=false) { issues+=ScriptIssue(place,text,error=fatal) }
        counts.add("Richiesti / rilevati")
        if(!s.partial) count("Avventure",s.paths.toLong(),paths.size)
        if(!s.fragment && s.scope!="Tappa") count("Capitoli",s.paths.toLong()*s.chapterCount,chapters.size)
        if(!s.fragment) count("Tappe",n,units.size)
        if(!s.index && s.scope!="Quiz") count("Letture",n*s.readings,all.count { it.type==ActivityType.TEXT })
        if(!s.index && s.scope!="Letture") {
            count("Quiz",n*s.total,quizzes.size)
            if (s.mix && s.matching > 0) count("Abbinamenti", n*s.matching*s.multiplier, quizzes.count { it.type == ActivityType.MATCH })
            count("Soluzioni valide",n*s.total,quizzes.count { problems(it).isEmpty() })
            count("Aiuti",n*s.total*4,quizzes.sumOf { it.hints.count(String::isNotBlank) })
        }
        if((s.partial || s.scope=="Avventura") && paths.size!=1) flag("Documento","Serve una sola avventura.",true)
        if(s.partial && chapters.size!=1) flag("Documento","Serve un solo capitolo.",true)
        if((s.fragment || s.scope=="Tappa") && units.size!=1) flag("Documento","Serve una sola tappa.",true)
        if(s.index && all.isNotEmpty()) flag("Indice","Sono presenti attività. Importa come Regno o Avventura.",true)
        if(!s.partial && paths.map { it.subject.trim().lowercase() }.distinct().size!=1) flag("Regno","Usa una sola materia per documento.",true)
        if(s.fragment && !doc.legacy && all.any { if(s.scope=="Quiz") it.type !in AiAuthoring.quizTypes else it.type!=ActivityType.TEXT })
            flag(s.scope,"Il frammento contiene attività di tipo diverso. Controlla l’ambito.",true)
        paths.forEachIndexed { ai,a ->
            val path="Avventura ${ai+1}"
            if(!s.partial && (a.subject.isBlank() || a.title.isBlank())) flag(path,"Manca Regno o titolo.",true)
            if(a.chapters.isEmpty()) flag(path,"Nessun capitolo.",true)
            if(a.chapters.size!=s.chapterCount) flag(path,"Attesi ${s.chapterCount} capitoli.")
            a.chapters.forEachIndexed { ci,c ->
                val location="$path · Capitolo ${ci+1}"
                if(c.units.isEmpty()) flag(location,"Nessuna tappa.",true)
                if(c.units.size!=s.unitCount) flag(location,"Attese ${s.unitCount} tappe.")
                c.units.forEachIndexed { ui,u ->
                    val place="$location · Tappa ${ui+1} (${u.title})"
                    val readings=u.activities.filter { it.type==ActivityType.TEXT }
                    val questions=u.activities.filter { it.type in AiAuthoring.quizTypes }
                    if(!s.index) {
                        if(s.scope!="Quiz" && readings.size!=s.readings) flag(place,"Letture attese ${s.readings}, trovate ${readings.size}.")
                        if(s.scope!="Letture" && questions.size!=s.total) flag(place,"Quiz attesi ${s.total}, trovati ${questions.size}.")
                        if(u.activities.isEmpty()) flag(place,"Tappa vuota. Completa la bozza prima di pubblicare.")
                        if(s.mix && s.scope!="Letture") {
                            s.distribution.forEach { (type,wanted) ->
                                val actual=questions.count { it.type==type }
                                if(actual!=wanted*s.multiplier) flag(place,"${type.title} · attesi ${wanted*s.multiplier}, trovati $actual.")
                            }
                        }
                    }
                    val seen=mutableSetOf<String>()
                    var quiz=0
                    var reading=0
                    u.activities.forEach { act ->
                        val q=act.type in AiAuthoring.quizTypes
                        if(q) quiz++ else if(act.type==ActivityType.TEXT) reading++
                        val at=place+if(q) " · Quiz $quiz" else " · Lettura $reading"
                        fun problem(message:String,fatal:Boolean=false) { issues+=ScriptIssue(at,message,act.id,fatal) }
                        problems(act).forEach { problem(it,true) }
                        if(q) {
                            if(!seen.add(questionKey(act))) problem("Domanda duplicata nella tappa.",true)
                            if(act.type == ActivityType.MATCH) {
                                if (act.options.size != s.matchPairs) problem("Coppie attese ${s.matchPairs}, trovate ${act.options.size}.")
                            } else if(act.type!=ActivityType.TRUE_FALSE && act.options.size!=s.alternatives) problem("Alternative attese ${s.alternatives}, trovate ${act.options.size}.")
                            val missingHints = (1..4).filter { act.hints.getOrNull(it-1).isNullOrBlank() }
                            if (missingHints.isNotEmpty()) problem("Aiuti incompleti. Aggiungi " +
                                missingHints.joinToString { "@AIUTO $it" } + ".")
                            if(act.explanation.isBlank()) problem("Manca la spiegazione.")
                        } else if(act.type==ActivityType.TEXT) {
                            if(quiz>0) problem("Lettura dopo i quiz. Riordina prima di pubblicare.")
                            if(includeReadingLength) {
                                val length=if(s.lines) act.body.lines().size else AiAuthoring.words(act.body)
                                if(length!=s.length) problem("$length ${if(s.lines) "righe" else "parole"} su circa ${s.length}. Testo conservato.")
                            }
                        }
                    }
                    if(s.multiplayer && !s.index && s.scope!="Letture" && seen.size<s.total)
                        flag(place,"Due giocatori · ${seen.size} quiz distinti su ${s.total}. Controlla anche la difficoltà.")
                }
            }
        }
        return ScriptReview(doc,issues,counts)
    }

    fun repair(source:String,original:Activity):Activity {
        val doc=LuminaScript.read(source,ScriptSpec(scope="Quiz"))
        val fixed=doc.adventures.singleOrNull()?.units()?.singleOrNull()?.activities?.singleOrNull()
        require(fixed!=null && fixed.type==original.type && fixed.type in AiAuthoring.quizTypes) {
            "Inserisci un solo quiz dello stesso tipo."
        }
        val errors=problems(fixed)
        require(errors.isEmpty()) { errors.joinToString("\n") }
        return original.copy(title=fixed.title,prompt=fixed.prompt,options=fixed.options,answers=fixed.answers,
            explanation=fixed.explanation,hints=fixed.hints,positive=fixed.positive,corrective=fixed.corrective)
    }
}

/** Resolve one fragment against the selected draft, never against a published version. */
fun mergeScript(dest:Adventure, incoming:Adventure, scope:String, chapterId:String?, unitId:String?, replace:Boolean):Adventure {
    val source=incoming.chapters.single()
    if(scope=="Capitolo" && !replace) return dest.copy(chapters=dest.chapters+source)
    val chapter=requireNotNull(dest.chapters.find { it.id==chapterId }) { "Seleziona il capitolo." }
    val updated=if(scope=="Capitolo") {
        val used=dest.chapters.filterNot { it.id==chapterId }.flatMap { it.units }.flatMap { it.activities }.flatMap { it.concepts }.toSet()
        val keep=chapter.concepts.filter { it.id in used }
        source.copy(id=chapter.id,concepts=keep+source.concepts,encounter=chapter.encounter,
            pictures=(chapter.pictures+source.pictures).distinct())
    } else {
        val unit=source.units.single()
        val concepts=chapter.concepts.toMutableList()
        val ids=source.concepts.associate { c ->
            val existing=concepts.filter { it.title.trim().equals(c.title.trim(),true) }
            require(existing.size<=1) { "Concetto ambiguo: ${c.title}. Rinominalo prima dell’inserimento." }
            val old=existing.singleOrNull()
            if(old==null) concepts.add(c)
            else if(old.definition.isBlank() && c.definition.isNotBlank()) concepts[concepts.indexOf(old)]=old.copy(definition=c.definition)
            c.id to (old?.id ?: c.id)
        }
        val mapped=unit.copy(activities=unit.activities.map { a -> a.copy(concepts=a.concepts.map(ids::getValue)) })
        val next=if(scope=="Tappa" && !replace) chapter.units+mapped else {
            require(chapter.units.any { it.id==unitId }) { "Seleziona la tappa." }
            chapter.units.map { u ->
                if(u.id!=unitId) u
                else if(scope=="Tappa") mapped.copy(id=u.id,encounter=u.encounter,pictures=(u.pictures+mapped.pictures).distinct())
                else {
                    require(scope=="Quiz" || scope=="Letture")
                    fun selected(a:Activity)=if(scope=="Quiz") a.type in AiAuthoring.quizTypes else a.type==ActivityType.TEXT
                    val add=mapped.activities.filter(::selected)
                    require(add.isNotEmpty()) { "Nessun elemento valido da inserire." }
                    val retained=u.activities.filterNot { replace && selected(it) }
                    u.copy(activities=(retained+add).sortedBy { when(it.type) { ActivityType.TEXT->0; ActivityType.REFLECTION->2; else->1 } })
                }
            }
        }
        chapter.copy(units=next,concepts=concepts)
    }
    return dest.copy(chapters=dest.chapters.map { if(it.id==chapterId) updated else it })
}
