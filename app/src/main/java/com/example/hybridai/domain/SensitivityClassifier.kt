package com.example.hybridai.domain

import javax.inject.Inject

class SensitivityClassifier @Inject constructor() : PromptClassifier {
    private val patterns = mapOf(
        SensitiveType.PHONE to Regex("""(?:\+91[\s-]?)?\b[6-9]\d{9}\b"""),
        SensitiveType.EMAIL to Regex("""[\w.+-]+@[\w-]+\.[\w.-]+"""),
        SensitiveType.AADHAAR to Regex("""\b\d{4}\s?\d{4}\s?\d{4}\b"""),
        SensitiveType.PAN to Regex("""\b[A-Z]{5}\d{4}[A-Z]\b"""),
        SensitiveType.CARD to Regex("""\b(?:\d[ -]?){13,19}\b"""),
    )

    override fun classify(text: String): Classification {
        val hits = patterns.filter { (type, rx) ->
            rx.findAll(text).any { m ->
                // Cut card false positives with a Luhn check
                type != SensitiveType.CARD || luhn(m.value.filter(Char::isDigit))
            }
        }.keys
        return Classification(hits)
    }

    private fun luhn(d: String): Boolean {
        if (d.length !in 13..19) return false
        var sum = 0
        d.reversed().forEachIndexed { i, c ->
            var n = c.digitToInt()
            if (i % 2 == 1) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
        }
        return sum % 10 == 0
    }
}
