package ir.zamandar.core.domain.format

import ir.zamandar.core.domain.model.CalendarSystem
import java.util.Locale

/** قالب‌بندی اعداد، مبلغ و تاریخ برای نمایش در رابط کاربری */
object Formatters {
    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun toPersianDigits(text: String): String = buildString(text.length) {
        for (ch in text) append(if (ch in '0'..'9') persianDigits[ch.code - '0'.code] else ch)
    }

    fun toLatinDigits(text: String): String = buildString(text.length) {
        for (ch in text) append(
            when (ch) {
                in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
                in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                else -> ch
            }
        )
    }

    fun digits(text: String, persian: Boolean): String = if (persian) toPersianDigits(text) else text

    fun groupThousands(number: Long): String {
        val s = kotlin.math.abs(number).toString()
        val sb = StringBuilder()
        for ((i, ch) in s.withIndex()) {
            if (i > 0 && (s.length - i) % 3 == 0) sb.append(',')
            sb.append(ch)
        }
        return if (number < 0) "-$sb" else sb.toString()
    }

    fun formatNumber(value: Double, persian: Boolean): String {
        val rounded = kotlin.math.round(value)
        val text = if (kotlin.math.abs(value - rounded) < 1e-9) groupThousands(rounded.toLong())
        else String.format(Locale.US, "%,.2f", value)
        // در ارقام فارسی از جداکننده هزارگان فارسی (٬) استفاده می‌شود
        return digits(text, persian).let { if (persian) it.replace(',', '٬') else it }
    }

    fun formatMoney(value: Double, unit: String, persian: Boolean): String {
        val n = formatNumber(value, persian)
        return if (unit.isBlank()) n else "$n ${unit.trim()}"
    }

    fun formatDate(epochDay: Long, system: CalendarSystem, persianDigits: Boolean): String {
        val raw = when (system) {
            CalendarSystem.JALALI -> ir.zamandar.core.domain.calendar.PersianCalendar.formatJalali(epochDay)
            CalendarSystem.GREGORIAN -> ir.zamandar.core.domain.calendar.PersianCalendar.formatGregorian(epochDay)
        }
        return digits(raw, persianDigits)
    }

    fun formatTime(hour: Int, minute: Int, is24h: Boolean, persianDigits: Boolean): String {
        if (is24h) return digits("%02d:%02d".format(hour, minute), persianDigits)
        val h = if (hour % 12 == 0) 12 else hour % 12
        val suffix = if (hour < 12) "ق.ظ" else "ب.ظ"
        return digits("%d:%02d".format(h, minute), persianDigits) + " " + suffix
    }

    /** نمایش نسبی تاریخ نسبت به امروز */
    fun relativeLabel(epochDay: Long, today: Long, persianDigits: Boolean, system: CalendarSystem): String = when (epochDay - today) {
        0L -> "امروز"
        1L -> "فردا"
        -1L -> "دیروز"
        else -> formatDate(epochDay, system, persianDigits)
    }
}

/**
 * ارزیاب فرمول‌های ساده ستون‌های جدول و فیلدهای فرمولی:
 * اعداد، عملگرهای + - * / %، پرانتز و متغیرها به شکل {نام ستون} یا {شناسه فیلد}.
 */
object SimpleFormula {
    private sealed interface Token {
        data class Num(val value: Double) : Token
        data class Op(val ch: Char) : Token
    }

    fun evaluate(expression: String, variables: (String) -> Double? = { null }): Double? {
        return try {
            val tokens = tokenize(expression, variables) ?: return null
            if (tokens.isEmpty()) return null
            val parser = Parser(tokens)
            val result = parser.parseExpression()
            if (parser.pos != tokens.size || !result.isFinite()) null else result
        } catch (_: Exception) { null }
    }

    private fun tokenize(s: String, variables: (String) -> Double?): List<Token>? {
        val out = mutableListOf<Token>()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c.isWhitespace() -> i++
                c in "+-*/%()" -> { out += Token.Op(c); i++ }
                c.isDigit() || c == '.' -> {
                    var j = i
                    while (j < s.length && (s[j].isDigit() || s[j] == '.')) j++
                    val num = s.substring(i, j).toDoubleOrNull() ?: return null
                    out += Token.Num(num)
                    i = j
                }
                c == '{' -> {
                    val close = s.indexOf('}', i + 1)
                    if (close < 0) return null
                    val name = s.substring(i + 1, close).trim()
                    val v = variables(name) ?: return null
                    if (!v.isFinite()) return null
                    out += Token.Num(v)
                    i = close + 1
                }
                else -> return null
            }
        }
        return out
    }

    private class Parser(val t: List<Token>) {
        var pos = 0

        fun parseExpression(): Double {
            var v = parseTerm()
            while (pos < t.size) {
                val tok = t[pos]
                if (tok is Token.Op && (tok.ch == '+' || tok.ch == '-')) {
                    pos++; val r = parseTerm()
                    v = if (tok.ch == '+') v + r else v - r
                } else break
            }
            return v
        }

        fun parseTerm(): Double {
            var v = parseFactor()
            while (pos < t.size) {
                val tok = t[pos]
                if (tok is Token.Op && (tok.ch == '*' || tok.ch == '/' || tok.ch == '%')) {
                    pos++; val r = parseFactor()
                    v = when (tok.ch) { '*' -> v * r; '/' -> v / r; else -> v % r }
                } else break
            }
            return v
        }

        fun parseFactor(): Double {
            val tok = t.getOrNull(pos) ?: throw IllegalStateException("عبارت ناقص است")
            pos++
            return when (tok) {
                is Token.Num -> tok.value
                is Token.Op -> when (tok.ch) {
                    '-' -> -parseFactor()
                    '+' -> parseFactor()
                    '(' -> {
                        val v = parseExpression()
                        val close = t.getOrNull(pos)
                        if (close !is Token.Op || close.ch != ')') throw IllegalStateException("پرانتز بسته نشده")
                        pos++
                        v
                    }
                    else -> throw IllegalStateException("عملگر نامعتبر")
                }
            }
        }
    }
}
