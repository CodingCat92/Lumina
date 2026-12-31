package it.lumina.domain

import kotlinx.serialization.json.*
import kotlin.test.*

class StrictJsonReaderTest {
    private fun reject(source: String): String =
        assertFailsWith<IllegalArgumentException>(source.take(60)) { StrictJsonReader.read(source) }.message.orEmpty()

    @Test fun acceptsJsonWithoutChangingLiteralsOrEscapedText() {
        val text = """{"a":[true,false,null,-0,1.02e-3,9007199254740993],"b":"\uD83C\uDF0D\n\t\"\/\\","c":{},"d":[]}"""
        val parsed = StrictJsonReader.read("\uFEFF\r\n\t$text ")
        assertEquals(listOf("true","false","null","-0","1.02e-3","9007199254740993"),
            parsed.getValue("a").jsonArray.map { it.jsonPrimitive.content })
        assertEquals(JsonNull, parsed.getValue("a").jsonArray[2])
        assertFalse(parsed.getValue("a").jsonArray.last().jsonPrimitive.isString)
        assertEquals("🌍\n\t\"/\\", parsed.getValue("b").jsonPrimitive.content)
        assertEquals(JsonObject(emptyMap()), parsed["c"])
        assertEquals(JsonArray(emptyList()), parsed["d"])
    }

    @Test fun detectsRepeatedKeysAfterUnescapingAtTheRightPosition() {
        val error = reject("{\"units\":[{}, {\r\n  \"title\":1,\r\n  \"ti\\u0074le\":2}]}")
        assertContains(error, "Riga 3, colonna 3")
        assertContains(error, "$.units[1].title")
        assertContains(error, "duplicato")
        reject("""{"🌍":null,"\uD83C\uDF0D":true}""")
        StrictJsonReader.read("""{"a":{"x":1},"b":{"x":2}}""")
    }

    @Test fun rejectsBrokenEscapesControlCharactersAndUnpairedSurrogates() {
        listOf("\\q", "\\x22", "\\[", "\\u", "\\u123", "\\u12BG", "\\u００００", "\\uD800", "\\uDC00",
            "\\uD800X", "\\uD800\\uD800", "\uD800", "\uDC00", "\n", "\t", "\u0000").forEach {
            assertContains(reject("{\"body\":\"$it\"}"), "$.body")
        }
    }

    @Test fun rejectsLooseOrTruncatedDocuments() {
        listOf("", "[]", "true", "Ecco il file {}", "```json\n{}\n```", "{}{}", "{} fine",
            "{a:1}", "{'a':1}", "{\"a\":2,}", "{\"a\":[1,]}", "{\"a\":[,1]}", "{\"a\":[1 2]}",
            "{/*nota*/}", "{\"a\":false", "{\"a\":\"fine", "\u00a0{}").forEach {
            assertContains(reject(it), "colonna")
        }
    }

    @Test fun enforcesJsonNumberAndLiteralGrammar() {
        listOf("0.", "-.5", "+1", "01", "-01", "1e", "1E+", "0x11", "TRUE", "NaN", "Infinity",
            "-Infinity", "nonquotato", "1. 0").forEach {
            assertContains(reject("{\"x\":$it}"), "$.x")
        }
    }

    @Test fun limitsSizeAndNestingBeforeBuildingAnUnboundedTree() {
        assertContains(reject("{\"a\":" + "[".repeat(5000) + "]".repeat(5000) + "}"), "livelli")
        assertContains(reject(" ".repeat(LuminaScript.LIMIT) + "{}"), "lungo")
    }
}
