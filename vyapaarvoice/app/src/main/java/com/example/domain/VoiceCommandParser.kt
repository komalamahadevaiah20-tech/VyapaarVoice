package com.example.domain

import com.example.data.model.TransactionType
import com.example.data.model.VoiceLanguage
import java.util.Locale

data class ParsedTransactionDraft(
    val type: TransactionType,
    val partyOrProduct: String,
    val customerName: String = "",
    val quantity: Long = 0L,
    val unit: String = "",
    val amount: Double,
    val description: String,
    val language: VoiceLanguage
) {
    fun confirmationPrompt(): String {
        val amt = if (amount % 1.0 == 0.0) amount.toLong().toString() else String.format(Locale.US, "%.2f", amount)
        return when (type) {
            TransactionType.SALE -> {
                val qtyPart = if (quantity > 0) "$quantity ${if (unit.isNotBlank()) "$unit " else ""}" else ""
                "You sold $qtyPart$partyOrProduct for ₹$amt. Should I save this transaction?"
            }
            TransactionType.EXPENSE -> {
                "You spent ₹$amt on $partyOrProduct. Should I save this expense?"
            }
            TransactionType.CREDIT_ADDED -> {
                "Add ₹$amt pending payment for $partyOrProduct. Should I save this?"
            }
            TransactionType.CREDIT_PAYMENT -> {
                "$partyOrProduct paid ₹$amt toward pending balance. Should I save this payment?"
            }
        }
    }
}

enum class VoiceQueryIntent {
    TODAY_SALES,
    LOW_STOCK,
    TODAY_PROFIT,
    PENDING_PAYMENTS
}

sealed interface VoiceParseResult {
    data class TransactionConfirmation(val draft: ParsedTransactionDraft) : VoiceParseResult
    data class AnalyticsQuery(val intent: VoiceQueryIntent) : VoiceParseResult
    data class NeedsClarification(val message: String, val rawInput: String) : VoiceParseResult
}

object VoiceCommandParser {

    private val saleKeywords = listOf(
        "sold", "sell", "sale", "becha", "bechi", "bech", "bikri", "bika",
        "बेचा", "बेची", "बिक्री", "बेचे",
        "ಮಾರಾಟ", "ಮಾರಿದೆ", "ಮಾರಿದ್ದೇನೆ", "ಮಾರಾಟವಾಗಿದೆ", "marata", "maride"
    )

    private val expenseKeywords = listOf(
        "spent", "spend", "expense", "expenses", "bought", "kharch", "kharcha",
        "खर्च", "खर्चा", "खरीदा", "खर्च किए",
        "ಖರ್ಚು", "ಖರ್ಚಾಗಿದೆ", "ಖರ್ಚು ಮಾಡಿದೆ", "kharchu"
    )

    private val creditAddedKeywords = listOf(
        "pending", "credit", "udhaar", "udhar", "baki", "baaki", "due", "owe", "owes",
        "उधार", "बाकी", "बकाया", "खाते में",
        "ಬಾಕಿ", "ಸಾಲ", "ಹೆಸರಲ್ಲಿ ಬಾಕಿ", "ಬಾಕಿ ಸೇರಿಸು", "baki"
    )

    private val creditPaymentKeywords = listOf(
        "paid back", "settled", "returned", "received from", "jama", "collected from", "paid", "payment received",
        "जमा", "दिए", "चुकाया", "वापस दिए", "मिले",
        "ಪಾವತಿ", "ಕೊಟ್ಟರು", "ಜಮಾ", "ವಾಪಸ್", "ಬಂತು", "pavathi"
    )

    private val querySalesKeywords = listOf(
        "today's sales", "todays sales", "total sales", "show sales", "how much sales", "kitni bikri",
        "आज की बिक्री", "कुल बिक्री", "बिक्री दिखाओ",
        "ಇಂದಿನ ಮಾರಾಟ", "ಮಾರಾಟ ತೋರಿಸು", "ಎಷ್ಟು ಮಾರಾಟ"
    )

    private val queryLowStockKeywords = listOf(
        "running low", "low stock", "out of stock", "shortage", "kam hai", "khatam",
        "कम हैं", "कम स्टॉक", "खत्म",
        "ಕಡಿಮೆ ಇವೆ", "ಕಡಿಮೆ ಸ್ಟಾಕ್", "ಖಾಲಿ", "ಕಡಿಮೆ"
    )

    private val queryProfitKeywords = listOf(
        "profit", "margin", "earn", "earned", "munafa", "fayda", "kamai",
        "मुनाफा", "फायदा", "कमाई", "लाभ",
        "ಲಾಭ", "ಲಾಭವಾಗಿದೆ", "ಎಷ್ಟು ಲಾಭ"
    )

    private val queryPendingKeywords = listOf(
        "who owes", "pending payments", "total pending", "udhaar list", "customer credit",
        "कितना उधार", "बाकी पैसा",
        "ಯಾರ ಬಾಕಿ", "ಒಟ್ಟು ಬಾಕಿ"
    )

    private val currencyTokens = setOf(
        "rupees", "rupee", "rs", "inr", "₹", "रुपये", "रुपए", "रुपया", "ರೂಪಾಯಿ", "ರೂಪಾಯಿಗೆ", "ರೂಪಾಯಿಗಳು", "ರೂ"
    )

    private val unitTokens = setOf(
        "packet", "packets", "pkt", "pkts", "kg", "kgs", "kilo", "gram", "grams", "g",
        "liter", "liters", "litre", "litres", "l", "ml", "piece", "pieces", "pcs", "pc",
        "bottle", "bottles", "bag", "bags", "box", "boxes", "dozen", "unit", "units",
        "पैकेट", "किलो", "लीटर", "पीस", "बोतल",
        "ಪ್ಯಾಕೆಟ್", "ಕೆಜಿ", "ಲೀಟರ್", "ಬಾಟಲ್"
    )

    private val stopWords = setOf(
        "today", "i", "we", "sold", "sell", "sale", "spent", "spend", "expense", "expenses",
        "add", "record", "pending", "payment", "payments", "credit", "udhaar", "udhar", "baki",
        "paid", "received", "from", "for", "on", "to", "of", "by", "at", "in", "my", "the",
        "a", "an", "and", "rupees", "rupee", "rs", "inr", "₹",
        "आज", "मैंने", "हमने", "बेचा", "बेची", "बेचे", "बिक्री", "खर्च", "किए", "रुपये", "रुपए", "रुपया",
        "में", "पर", "के", "लिए", "खाते", "उधार", "लिखो", "ने", "जमा", "बाकी", "दिए", "मिले",
        "ಇಂದು", "ನಾನು", "ಮಾರಾಟ", "ಮಾಡಿದೆ", "ಖರ್ಚು", "ರೂಪಾಯಿ", "ರೂಪಾಯಿಗೆ", "ರೂಪಾಯಿಗಳು", "ಬಾಕಿ",
        "ಹೆಸರಲ್ಲಿ", "ಸೇರಿಸು", "ಪಾವತಿ", "ಮಾಡಿದರು", "ಕೊಟ್ಟರು", "ಬಂತು"
    )

    private val numberWords = mapOf(
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
        "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
        "twenty" to 20, "fifty" to 50, "hundred" to 100,
        "एक" to 1, "दो" to 2, "तीन" to 3, "चार" to 4, "पांच" to 5, "पाँच" to 5,
        "दस" to 10, "बीस" to 20, "पचास" to 50, "सौ" to 100,
        "ಒಂದು" to 1, "ಎರಡು" to 2, "ಮೂರು" to 3, "ನಾಲ್ಕು" to 4, "ಐದು" to 5,
        "ಹತ್ತು" to 10, "ಇಪ್ಪತ್ತು" to 20, "ಐವತ್ತು" to 50, "ನೂರು" to 100
    )

    fun parse(rawInput: String, language: VoiceLanguage): VoiceParseResult {
        val normalized = normalizeIndicDigits(rawInput.trim())
            .replace(Regex("""(?<=\d),(?=\d{2,3}\b)"""), "")
        val text = normalized
        if (text.isBlank()) {
            return VoiceParseResult.NeedsClarification(
                message = "I didn't hear anything. Please speak or type a command like \"Sold 10 milk packets for 300 rupees\".",
                rawInput = rawInput
            )
        }
        val lower = text.lowercase(Locale.ROOT)

        // 1. Check analytical voice queries first
        val isQuestion = lower.contains("?") ||
            lower.startsWith("show") || lower.startsWith("which") || lower.startsWith("how") ||
            lower.startsWith("what") || lower.contains("बताओ") || lower.contains("दिखाओ") ||
            lower.contains("ತೋರಿಸು") || lower.contains("ಯಾವ") || lower.contains("ಎಷ್ಟು")

        if (queryLowStockKeywords.any { lower.contains(it) }) {
            return VoiceParseResult.AnalyticsQuery(VoiceQueryIntent.LOW_STOCK)
        }
        if (queryProfitKeywords.any { lower.contains(it) }) {
            return VoiceParseResult.AnalyticsQuery(VoiceQueryIntent.TODAY_PROFIT)
        }
        if (querySalesKeywords.any { lower.contains(it) } ||
            (isQuestion && (lower.contains("sale") || lower.contains("bikri") || lower.contains("ಮಾರಾಟ")))
        ) {
            return VoiceParseResult.AnalyticsQuery(VoiceQueryIntent.TODAY_SALES)
        }
        val hasDigits = Regex("""\d""").containsMatchIn(text)
        if (queryPendingKeywords.any { lower.contains(it) } && (isQuestion || !hasDigits)) {
            return VoiceParseResult.AnalyticsQuery(VoiceQueryIntent.PENDING_PAYMENTS)
        }

        // 2. Determine transaction intent carefully
        val hasCreditAdded = creditAddedKeywords.any { lower.contains(it) }
        val isFirstPersonPaidForExpense = Regex(
            """^(?:today\s+)?(?:i|we|maine|ನಾನು)\s+paid\b.*\b(?:for|on)\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(lower) || Regex(
            """^paid\s+\d+.*\b(?:for|on)\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(lower)

        val isReceivedFromCustomer = Regex(
            """\b(?:received|collected)\b.*\bfrom\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(lower)

        val hasExpense = expenseKeywords.any { lower.contains(it) } || isFirstPersonPaidForExpense
        val hasSale = saleKeywords.any { lower.contains(it) }
        val hasCreditPayment = (creditPaymentKeywords.any { lower.contains(it) } || isReceivedFromCustomer) &&
            !hasExpense && !hasCreditAdded

        val type = when {
            hasCreditAdded -> TransactionType.CREDIT_ADDED
            hasExpense -> TransactionType.EXPENSE
            hasSale -> TransactionType.SALE
            hasCreditPayment -> TransactionType.CREDIT_PAYMENT
            else -> {
                return VoiceParseResult.NeedsClarification(
                    message = "Could not tell if this is a Sale, Expense, or Customer Credit. Please say e.g. \"Sold 10 milk packets for 300 rupees\" or \"Spent 200 rupees on transport\".",
                    rawInput = rawInput
                )
            }
        }

        // 3. Extract financial amount & quantity WITHOUT guessing
        val extraction = extractAmountAndQuantity(text, type)
        val amount = extraction.amount
        if (amount == null || amount <= 0.0) {
            return VoiceParseResult.NeedsClarification(
                message = "Missing or unclear amount (₹). Never guessing amounts — please repeat with the rupee amount, e.g. \"for 300 rupees\".",
                rawInput = rawInput
            )
        }

        val quantity = extraction.quantity ?: 0L
        val unit = extraction.unit ?: ""

        // 4. Extract entity (product, expense category, or customer name)
        val partyOrProduct = extractPartyOrProduct(text, type)
        if (partyOrProduct.isBlank()) {
            val needed = when (type) {
                TransactionType.SALE -> "product name"
                TransactionType.EXPENSE -> "expense item or category"
                TransactionType.CREDIT_ADDED, TransactionType.CREDIT_PAYMENT -> "customer name"
            }
            return VoiceParseResult.NeedsClarification(
                message = "I heard ₹${amount.toInt()}, but the $needed was unclear. Please repeat or edit.",
                rawInput = rawInput
            )
        }

        val customerName = if (type == TransactionType.CREDIT_ADDED || type == TransactionType.CREDIT_PAYMENT) {
            partyOrProduct
        } else {
            ""
        }

        val draft = ParsedTransactionDraft(
            type = type,
            partyOrProduct = partyOrProduct,
            customerName = customerName,
            quantity = quantity,
            unit = unit,
            amount = amount,
            description = text,
            language = language
        )
        return VoiceParseResult.TransactionConfirmation(draft)
    }

    private data class NumericExtraction(
        val amount: Double?,
        val quantity: Long?,
        val unit: String?
    )

    private fun extractAmountAndQuantity(text: String, type: TransactionType): NumericExtraction {
        // Explicit currency patterns first (Unicode-safe boundaries)
        val currencyRegexes = listOf(
            Regex("""(?:₹|rs\.?|inr|ರೂ\.?)\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE),
            Regex("""(\d+(?:\.\d+)?)\s*(?:rupees|rupee|rs\.?|inr|₹|रुपये|रुपए|रुपया|ರೂಪಾಯಿಗಳು|ರೂಪಾಯಿಗೆ|ರೂಪಾಯಿ|ರೂ\.?)(?=\s|$|[.,!?])""", RegexOption.IGNORE_CASE),
            Regex("""(?:^|\s)(?:for|at|of|में|के लिए|ಗೆ|ಕ್ಕೆ)\s*(\d+(?:\.\d+)?)(?=\s|$|[.,!?])""", RegexOption.IGNORE_CASE)
        )

        var explicitAmount: Double? = null
        for (regex in currencyRegexes) {
            val match = regex.find(text)
            if (match != null) {
                explicitAmount = match.groupValues[1].toDoubleOrNull()
                if (explicitAmount != null && explicitAmount > 0.0) break
            }
        }

        // Unicode-safe quantity + optional intervening words + unit extraction:
        // Matches "10 milk packets", "10 दूध के पैकेट", "10 ಹಾಲಿನ ಪ್ಯಾಕೆಟ್", "5 kg"
        val unitGroup = "packets?|pkts?|kgs?|kilo|grams?|liters?|litres?|pieces?|pcs|bottles?|bags?|box(?:es)?|dozens?|units?|पैकेट|किलो|लीटर|पीस|बोतल|ಪ್ಯಾಕೆಟ್|ಕೆಜಿ|ಲೀಟರ್|ಬಾಟಲ್"
        val wordToken = """[^\s\d.,!?]+"""
        val qtyWithUnitRegex = Regex(
            """(?:^|\s)(\d+)\s+(?:$wordToken\s+){0,2}?($unitGroup)(?=\s|$|[.,!?])""",
            RegexOption.IGNORE_CASE
        )
        val qtyMatch = qtyWithUnitRegex.find(text)
        var quantity = qtyMatch?.groupValues?.get(1)?.toLongOrNull()
        var unit = qtyMatch?.groupValues?.get(2)

        val allNumbers = Regex("""(?:^|\s)(\d+(?:\.\d+)?)(?=\s|$|[.,!?₹])""").findAll(text)
            .mapNotNull { it.groupValues[1].toDoubleOrNull() }
            .toList()

        // Disambiguate carefully without guessing
        if (explicitAmount == null) {
            when {
                allNumbers.size == 1 && (type == TransactionType.EXPENSE || type == TransactionType.CREDIT_ADDED || type == TransactionType.CREDIT_PAYMENT) -> {
                    explicitAmount = allNumbers[0]
                }
                allNumbers.size == 2 && quantity != null -> {
                    val remaining = allNumbers.filter { it.toLong() != quantity }
                    if (remaining.size == 1) {
                        explicitAmount = remaining[0]
                    }
                }
                allNumbers.size == 1 && type == TransactionType.SALE && quantity == null -> {
                    explicitAmount = allNumbers[0]
                }
            }
        }

        // Standalone small quantity before a non-currency word on SALE
        if (type == TransactionType.SALE && quantity == null && explicitAmount != null) {
            val qtyCandidate = Regex("""(?:^|\s)(\d+)\s+([^\s\d.,!?₹]+)""")
                .findAll(text)
                .mapNotNull { m ->
                    val num = m.groupValues[1].toDoubleOrNull()
                    val word = m.groupValues[2].lowercase(Locale.ROOT)
                    if (num != null && num != explicitAmount && !currencyTokens.contains(word) && num <= 10000) {
                        num.toLong() to (if (unitTokens.contains(word)) word else "")
                    } else null
                }
                .firstOrNull()
            if (qtyCandidate != null) {
                quantity = qtyCandidate.first
                if (unit.isNullOrBlank()) unit = qtyCandidate.second
            }
        }

        // Word numbers for quantity (e.g. "two kg sugar for 100 rupees")
        if (type == TransactionType.SALE && quantity == null) {
            val tokens = text.lowercase(Locale.ROOT).split(Regex("\\s+"))
            for (token in tokens) {
                val wordQty = numberWords[token]
                if (wordQty != null && explicitAmount != null && wordQty.toDouble() != explicitAmount) {
                    quantity = wordQty.toLong()
                    break
                }
            }
        }

        return NumericExtraction(
            amount = explicitAmount,
            quantity = quantity,
            unit = unit
        )
    }

    private fun extractPartyOrProduct(text: String, type: TransactionType): String {
        if (type == TransactionType.CREDIT_ADDED || type == TransactionType.CREDIT_PAYMENT) {
            val forCustomer = Regex(
                """(?:^|\s)(?:for|to|from|by)\s+([^\s\d.,!?]+(?:\s+[^\s\d.,!?]+)?)""",
                RegexOption.IGNORE_CASE
            ).find(text)?.groupValues?.get(1)
            if (!forCustomer.isNullOrBlank()) {
                val filtered = stripStopWords(forCustomer)
                if (filtered.isNotBlank()) return cleanEntityPhrase(filtered)
            }
            val indicCustomer = Regex(
                """^([^\s\d.,!?]+)\s+(?:के|ने|को|से|ಹೆಸರಲ್ಲಿ|ಗೆ|ಅವರಿಂದ|paid|owes|udhaar|udhar|baki|jama)(?=\s|$|[.,!?])""",
                RegexOption.IGNORE_CASE
            ).find(text)?.groupValues?.get(1)
            if (!indicCustomer.isNullOrBlank()) {
                val filtered = stripStopWords(indicCustomer)
                if (filtered.isNotBlank()) return cleanEntityPhrase(filtered)
            }
        }

        if (type == TransactionType.EXPENSE) {
            val onExpense = Regex(
                """(?:^|\s)(?:on|for)\s+([^\s\d.,!?]+(?:\s+[^\s\d.,!?]+)?)""",
                RegexOption.IGNORE_CASE
            ).find(text)?.groupValues?.get(1)
            if (!onExpense.isNullOrBlank()) {
                val filtered = stripStopWords(onExpense)
                if (filtered.isNotBlank()) return cleanEntityPhrase(filtered)
            }
        }

        val attachedCurrencyNumberRegex = Regex("""^(?:₹|rs\.?|inr|ರೂ\.?)\d+(?:\.\d+)?$""", RegexOption.IGNORE_CASE)
        val cleanedWords = text.split(Regex("\\s+"))
            .map { it.trim(',', '.', '!', '?', '₹') }
            .filter { word ->
                val w = word.lowercase(Locale.ROOT)
                w.isNotBlank() &&
                    !stopWords.contains(w) &&
                    !currencyTokens.contains(w) &&
                    !attachedCurrencyNumberRegex.matches(w) &&
                    w.toDoubleOrNull() == null &&
                    !numberWords.containsKey(w)
            }

        val finalWords = if (type == TransactionType.SALE) {
            // Drop leading unit word in phrases like "packets of milk" -> "milk"
            val trimmedLead = if (cleanedWords.size > 1 && unitTokens.contains(cleanedWords.first().lowercase(Locale.ROOT))) {
                cleanedWords.drop(1)
            } else cleanedWords
            trimmedLead.take(4)
        } else {
            cleanedWords.filterNot { unitTokens.contains(it.lowercase(Locale.ROOT)) }.take(3)
        }

        return cleanEntityPhrase(finalWords.joinToString(" "))
    }

    private fun stripStopWords(phrase: String): String {
        return phrase.split(Regex("\\s+"))
            .map { it.trim(',', '.', '!', '?', '₹') }
            .filter { w ->
                val lower = w.lowercase(Locale.ROOT)
                lower.isNotBlank() && !stopWords.contains(lower) && !currencyTokens.contains(lower) && lower.toDoubleOrNull() == null
            }
            .joinToString(" ")
    }

    private fun cleanEntityPhrase(phrase: String): String {
        return phrase.trim(',', '.', '!', '?')
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                if (word.first().isLetter() && word.first().code < 128) {
                    word.replaceFirstChar { it.titlecase(Locale.ROOT) }
                } else {
                    word
                }
            }
    }

    private fun normalizeIndicDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '\u0966'..'\u096F' -> sb.append(('0'.code + (ch.code - '\u0966'.code)).toChar())
                in '\u0CE6'..'\u0CEF' -> sb.append(('0'.code + (ch.code - '\u0CE6'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
