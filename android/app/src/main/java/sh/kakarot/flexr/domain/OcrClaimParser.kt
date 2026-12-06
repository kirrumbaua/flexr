package sh.kakarot.flexr.domain

import java.util.Locale

object OcrClaimParser {
    private val KNOWN_TOKEN_MINTS = mapOf(
        "So11111111111111111111111111111111111111112" to "SOL",
        "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263" to "BONK",
        "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN" to "JUP",
        "EKpQGSJtjMFqKZ9KQanSqYXRcF8fBopzLHYxdM65zcjm" to "WIF",
        "7GCihgDB8fe6KNjn2MYtkzZcRjQy3t9GHdC8uHYmW2hr" to "POPCAT",
        "4k3Dyjzvzp8eMZWUXbBCjEvwSkkk59S5iCNLY3QrkX6R" to "RAY",
        "2zMMhcVQEXDtdEjfvsFS7S7D5oUodfJHE8vd1gnBouau" to "PENGU",
        "8x5VqbHA8D7NkD52uNuS5nnt3PwA8pLD34ymskeSo2Wn" to "ZEREBRO",
        "9BB6NFEcjBCtnNLFko2FqVQBq8HHM13kCyYcdQbgpump" to "FARTCOIN",
        "6p6xgHyF7AeE6TZkSmFsko444wqoP15icUSqi2jfGiPN" to "TRUMP",
        "jtojtomepa8beP8AuQc6eXt5FriJwfFMwQx2v2f9mCL" to "JTO",
        "HZ1JovNiVvGrGNiiYvEozEVgZ58xaU3RKwX8eACQBCt3" to "PYTH",
        "rndrizKT3MK1iimdxRdWabcF7Zg7AR5T4nud4EkHBof" to "RENDER",
        "SKRbvo6Gf7GondiT3BbTfuRDPqLWei4j2Qy2NPGZhW3" to "SKR",
    )

    private val KNOWN_TICKERS = setOf(
        "SOL", "BONK", "JUP", "WIF", "POPCAT", "RAY", "PENGU", "ZEREBRO",
        "FARTCOIN", "TRUMP", "JTO", "PYTH", "RENDER", "HNT", "MEW", "DRIFT",
        "ORCA", "JLP", "JITOSOL", "MSOL", "BOME", "SKR", "PNUT", "GOAT", "MOODENG"
    )

    private val BASE58_REGEX = Regex("""(?<![1-9A-HJ-NP-Za-km-z])([1-9A-HJ-NP-Za-km-z]{32,44})(?![1-9A-HJ-NP-Za-km-z])""")
    private val CASHTAG_REGEX = Regex("""\$([A-Za-z][A-Za-z0-9]{1,10})\b""")
    private val DOLLAR_AMOUNT_REGEX = Regex("""([+-]?)\s*\$\s*([0-9][0-9,]*(?:\.[0-9]+)?)\s*([KMBkmb])?""")
    private val PERCENT_REGEX = Regex("""([+-]?)\s*([0-9][0-9,]*(?:\.[0-9]+)?)\s*%""")
    private val MULT_REGEX = Regex("""\b([0-9]+(?:\.[0-9]+)?)\s*[xX]\b""")

    fun parse(rawText: String, ocrLatencyMs: Long = 0L): OcrExtraction {
        val text = rawText.trim()
        val addresses = BASE58_REGEX.findAll(text).map { it.groupValues[1] }.distinct().toList()

        var tokenMint: String? = null
        var walletAddress: String? = null

        for (addr in addresses) {
            val lower = addr.lowercase(Locale.US)
            val isExplicitMint = KNOWN_TOKEN_MINTS.containsKey(addr) ||
                lower.endsWith("pump") ||
                text.contains("mint: $addr", ignoreCase = true) ||
                text.contains("mint:$addr", ignoreCase = true) ||
                text.contains("ca: $addr", ignoreCase = true)
            if (isExplicitMint && tokenMint == null) {
                tokenMint = addr
            } else if (walletAddress == null) {
                walletAddress = addr
            }
        }

        val cashtag = CASHTAG_REGEX.find(text)?.groupValues?.get(1)?.uppercase(Locale.US)
            ?.takeIf { it != "USD" && it != "USDC" && it != "USDT" }
        val knownWordTicker = if (cashtag == null) {
            Regex("""\b([A-Z]{2,10})\b""").findAll(text)
                .map { it.groupValues[1] }
                .firstOrNull { KNOWN_TICKERS.contains(it) }
        } else null
        val tokenSymbol = cashtag ?: KNOWN_TOKEN_MINTS[tokenMint] ?: knownWordTicker

        // Parse dollar amounts with K/M/B scaling
        val dollarValues = DOLLAR_AMOUNT_REGEX.findAll(text).mapNotNull { match ->
            val sign = if (match.groupValues[1] == "-") -1.0 else 1.0
            val base = match.groupValues[2].replace(",", "").toDoubleOrNull() ?: return@mapNotNull null
            val suffix = match.groupValues[3].uppercase(Locale.US)
            val mult = when (suffix) {
                "K" -> 1_000.0
                "M" -> 1_000_000.0
                "B" -> 1_000_000_000.0
                else -> 1.0
            }
            Triple(match.range.first, sign * base * mult, match.value)
        }.toList()

        val hasWalletKeywords = text.contains("pnl", ignoreCase = true) ||
            text.contains("wallet", ignoreCase = true) ||
            text.contains("portfolio", ignoreCase = true) ||
            text.contains("balance", ignoreCase = true) ||
            text.contains("realized", ignoreCase = true)

        val detectedKind = when {
            walletAddress != null && (hasWalletKeywords || tokenSymbol == null) -> VerificationKind.WALLET
            tokenMint != null || tokenSymbol != null -> VerificationKind.TOKEN
            walletAddress != null -> VerificationKind.WALLET
            else -> VerificationKind.TOKEN
        }

        var claimedPriceUsd: Double? = null
        var claimedPnlUsd: Double? = null
        var claimedBalanceUsd: Double? = null

        if (detectedKind == VerificationKind.WALLET) {
            for ((idx, amount, rawMatch) in dollarValues) {
                val contextBefore = text.substring((idx - 42).coerceAtLeast(0), idx).lowercase(Locale.US)
                when {
                    contextBefore.contains("balance") || contextBefore.contains("portfolio") -> {
                        if (claimedBalanceUsd == null && amount > 0) claimedBalanceUsd = amount
                    }
                    contextBefore.contains("pnl") || contextBefore.contains("profit") || rawMatch.trim().startsWith("+") -> {
                        if (claimedPnlUsd == null && amount > 0) claimedPnlUsd = amount
                    }
                    claimedPnlUsd == null && amount >= 100.0 -> {
                        claimedPnlUsd = amount
                    }
                }
            }
        } else {
            // Token mode: pick realistic unit price target (usually < $10,000 unless BTC)
            claimedPriceUsd = dollarValues
                .map { it.second }
                .firstOrNull { it > 0.0 && it < 10_000.0 }
        }

        val claimedGainPct = PERCENT_REGEX.findAll(text)
            .mapNotNull { m ->
                val v = m.groupValues[2].replace(",", "").toDoubleOrNull() ?: return@mapNotNull null
                if (m.groupValues[1] == "-") -v else v
            }
            .firstOrNull { it > 0.0 }

        val claimedMultiplier = MULT_REGEX.findAll(text)
            .mapNotNull { it.groupValues[1].toDoubleOrNull() }
            .firstOrNull { it >= 2.0 && it <= 10_000.0 }

        val primaryQuery = when (detectedKind) {
            VerificationKind.WALLET -> walletAddress
            VerificationKind.TOKEN -> tokenMint ?: tokenSymbol
        }

        return OcrExtraction(
            rawText = text,
            detectedKind = detectedKind,
            primaryQuery = primaryQuery,
            walletAddress = walletAddress,
            tokenSymbol = tokenSymbol,
            tokenMint = tokenMint,
            claimedPriceUsd = claimedPriceUsd,
            claimedGainPct = claimedGainPct,
            claimedMultiplier = claimedMultiplier,
            claimedPnlUsd = claimedPnlUsd,
            claimedBalanceUsd = claimedBalanceUsd,
            ocrLatencyMs = ocrLatencyMs,
        )
    }
}
