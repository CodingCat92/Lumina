package it.lumina.domain

/** Manually authored, offline and editable third-year middle-school adventures. */
object HistoryCourses {
    fun adventure(key:String):Adventure {
        require(key in listOf("ww1","ww2"))
        val text=requireNotNull(javaClass.getResourceAsStream("/history/$key.json")).bufferedReader().use { it.readText() }
        return LuminaJson.decodeFromString<Adventure>(text).also { require(Validator.adventure(it).isEmpty()) { Validator.adventure(it).joinToString() } }
    }
}
