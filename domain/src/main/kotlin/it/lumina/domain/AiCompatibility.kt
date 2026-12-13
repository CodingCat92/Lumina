package it.lumina.domain

import kotlinx.serialization.json.*

/** Only transport/schema adaptations, never invented questions, answers or definitions. */
internal object AiCompatibility {
    fun brackets(text:String):String {
        val out=StringBuilder(); var quoted=false; var escaped=false; var i=0
        while(i<text.length) {
            val c=text[i]
            if(!quoted && c=='\\' && i+1<text.length && text[i+1] in "[]") { i++; out.append(text[i]); i++; continue }
            out.append(c)
            if(quoted) { if(escaped) escaped=false else if(c=='\\') escaped=true else if(c=='"') quoted=false }
            else if(c=='"') quoted=true
            i++
        }
        return out.toString()
    }
    fun concepts(root:JsonElement,warnings:MutableList<String>):JsonElement {
        val obj=root.jsonObject
        val adventures=obj["adventures"]?.jsonArray ?: return root
        return JsonObject(obj+ ("adventures" to JsonArray(adventures.map { raw ->
            val a=raw.jsonObject; val chapters=a["chapters"]?.jsonArray ?: return@map raw
            val namedFormat=chapters.any { c -> c.jsonObject["concepts"]?.jsonArray?.any { it is JsonPrimitive && it.isString }==true }
            val definitions=chapters.map { mutableListOf<JsonObject>() }
            val byId=mutableMapOf<String,JsonObject>(); val byName=mutableMapOf<String,MutableSet<String>>()
            fun key(s:String)=s.trim().lowercase(java.util.Locale.ROOT)
            fun add(c:JsonObject,index:Int) {
                val id=c["id"]?.jsonPrimitive?.content ?: newId()
                val title=c["title"]?.jsonPrimitive?.content.orEmpty()
                require(id !in byId) { "Nucleo con identificativo duplicato: $id." }
                val value=JsonObject(c+("id" to JsonPrimitive(id)))
                definitions[index].add(value); byId[id]=value
                byName.getOrPut(key(title)) { mutableSetOf() }.add(id)
            }
            chapters.forEachIndexed { index,c -> c.jsonObject["concepts"]?.jsonArray?.filterIsInstance<JsonObject>()?.forEach { add(it,index) } }
            var converted=0; var created=0
            fun nameId(name:String,index:Int):String {
                require(name.isNotBlank()) { "Nome di nucleo vuoto nel capitolo ${index+1}." }
                val found=byName[key(name)].orEmpty()
                require(found.size<=1) { "Il nome '$name' identifica più nuclei: usa il relativo ID nelle attività." }
                if(found.isNotEmpty()) return found.first()
                val id=newId(); add(buildJsonObject { put("id",id); put("title",name); put("definition","") },index); created++; return id
            }
            chapters.forEachIndexed { index,c -> c.jsonObject["concepts"]?.jsonArray?.filterIsInstance<JsonPrimitive>()?.forEach {
                require(it.isString) { "I nuclei devono essere nomi o oggetti con id e titolo." }
                nameId(it.content,index); converted++
            } }
            val updated=chapters.mapIndexed { index,rawChapter ->
                val c=rawChapter.jsonObject
                val units=c["units"]?.jsonArray?.map { rawUnit ->
                    val u=rawUnit.jsonObject
                    val activities=u["activities"]?.jsonArray?.map { rawActivity ->
                        val activity=rawActivity.jsonObject
                        val refs=activity["concepts"]?.jsonArray?.map { ref ->
                            val token=ref.jsonPrimitive.content
                            val id=if(token in byId) token else {
                                require(!token.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F-]{27,}"))) { "Nucleo ID non definito: $token. Aggiungilo all’elenco dei nuclei del capitolo." }
                                require(namedFormat || key(token) in byName) { "Nucleo non definito: $token. Dichiaralo nel capitolo prima di importare." }
                                converted++; nameId(token,index)
                            }
                            JsonPrimitive(id)
                        }
                        if(refs==null) rawActivity else JsonObject(activity+("concepts" to JsonArray(refs.distinct())))
                    }
                    if(activities==null) rawUnit else JsonObject(u+("activities" to JsonArray(activities)))
                }
                if(units==null) c else JsonObject(c+("units" to JsonArray(units)))
            }
            if(converted>0) warnings.add("${a["title"]?.jsonPrimitive?.content.orEmpty()}: nomi dei nuclei collegati automaticamente; $created schede senza definizione da completare nell’Officina. Nessuna definizione è stata inventata.")
            JsonObject(a+("chapters" to JsonArray(updated.mapIndexed { index,c -> JsonObject(c+("concepts" to JsonArray(definitions[index]))) })))
        })))
    }
}
