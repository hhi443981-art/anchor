package com.developer.anchor.domain

/** Thrown when a release body is not the JSON shape Anchor can read. */
class JsonParseException : RuntimeException()

fun parseJson(text: String): Any? {
    if (text.length > 1_000_000) throw JsonParseException()
    val cursor = JsonCursor(text)
    val value = cursor.parseValue()
    cursor.skipSpace()
    if (!cursor.done()) throw JsonParseException()
    return value
}

private class JsonCursor(private val text: String) {
    private var i = 0
    private var depth = 0

    fun done(): Boolean = i >= text.length

    fun skipSpace() {
        while (i < text.length && text[i].isWhitespace()) i++
    }

    fun parseValue(): Any? {
        skipSpace()
        if (i >= text.length) throw JsonParseException()
        return when (text[i]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> literal("true", true)
            'f' -> literal("false", false)
            'n' -> literal("null", null)
            '-', in '0'..'9' -> parseNumber()
            else -> throw JsonParseException()
        }
    }

    private fun literal(word: String, value: Any?): Any? {
        if (!text.startsWith(word, i)) throw JsonParseException()
        i += word.length
        return value
    }

    private fun parseObject(): Map<String, Any?> {
        expect('{')
        enter()
        skipSpace()
        val map = linkedMapOf<String, Any?>()
        if (peek('}')) {
            i++
            leave()
            return map
        }
        while (true) {
            skipSpace()
            val key = parseString()
            skipSpace()
            expect(':')
            map[key] = parseValue()
            skipSpace()
            when {
                peek(',') -> i++
                peek('}') -> {
                    i++
                    leave()
                    return map
                }
                else -> throw JsonParseException()
            }
        }
    }

    private fun parseArray(): List<Any?> {
        expect('[')
        enter()
        skipSpace()
        if (peek(']')) {
            i++
            leave()
            return emptyList()
        }
        val list = mutableListOf<Any?>()
        while (true) {
            list += parseValue()
            skipSpace()
            when {
                peek(',') -> i++
                peek(']') -> {
                    i++
                    leave()
                    return list
                }
                else -> throw JsonParseException()
            }
        }
    }

    private fun parseString(): String {
        expect('"')
        val out = StringBuilder()
        while (i < text.length) {
            when (val c = text[i++]) {
                '"' -> return out.toString()
                '\\' -> out.append(escape())
                else -> {
                    if (c.code < 0x20) throw JsonParseException()
                    out.append(c)
                }
            }
        }
        throw JsonParseException()
    }

    private fun escape(): Char {
        if (i >= text.length) throw JsonParseException()
        return when (val e = text[i++]) {
            '"', '\\', '/' -> e
            'b' -> '\b'
            'f' -> '\u000C'
            'n' -> '\n'
            'r' -> '\r'
            't' -> '\t'
            'u' -> {
                if (i + 4 > text.length) throw JsonParseException()
                val code = text.substring(i, i + 4).toIntOrNull(16) ?: throw JsonParseException()
                i += 4
                code.toChar()
            }
            else -> throw JsonParseException()
        }
    }

    private fun parseNumber(): String {
        val start = i
        if (peek('-')) i++
        if (i >= text.length || !text[i].isDigit()) throw JsonParseException()
        if (text[i] == '0') {
            i++
        } else {
            while (i < text.length && text[i].isDigit()) i++
        }
        if (peek('.')) {
            i++
            val fraction = i
            while (i < text.length && text[i].isDigit()) i++
            if (i == fraction) throw JsonParseException()
        }
        if (i < text.length && (text[i] == 'e' || text[i] == 'E')) {
            i++
            if (peek('+') || peek('-')) i++
            val exponent = i
            while (i < text.length && text[i].isDigit()) i++
            if (i == exponent) throw JsonParseException()
        }
        if (i == start) throw JsonParseException()
        return text.substring(start, i)
    }

    private fun enter() {
        depth++
        if (depth > 30) throw JsonParseException()
    }

    private fun leave() {
        depth--
    }

    private fun expect(c: Char) {
        if (i >= text.length || text[i] != c) throw JsonParseException()
        i++
    }

    private fun peek(c: Char): Boolean = i < text.length && text[i] == c
}
