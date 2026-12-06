package sh.kakarot.flexr.domain

enum class FlexVerdict(val label: String) {
    VERIFIED_FLEX("VERIFIED FLEX"),
    OVERSTATED("OVERSTATED"),
    LARP("LARP ALERT"),
    THIN_LIQUIDITY("THIN LIQUIDITY"),
    UNVERIFIED_CLAIM("UNVERIFIED");

    companion object {
        fun fromWire(value: String): FlexVerdict =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: UNVERIFIED_CLAIM
    }
}

enum class VerificationKind {
    TOKEN,
    WALLET,
}

data class OcrExtraction(
    val rawText: String,
    val detectedKind: VerificationKind,
    val primaryQuery: String?,
    val walletAddress: String?,
    val tokenSymbol: String?,
    val tokenMint: String?,
    val claimedPriceUsd: Double? = null,
    val claimedGainPct: Double? = null,
    val claimedMultiplier: Double? = null,
    val claimedPnlUsd: Double? = null,
    val claimedBalanceUsd: Double? = null,
    val ocrLatencyMs: Long = 0L,
)

data class ProvenanceEntry(
    val endpoint: String,
    val status: Int,
    val latencyMs: Int,
    val note: String,
)

data class WalletHoldingItem(
    val symbol: String,
    val mint: String,
    val valueUsd: Double,
    val priceUsd: Double,
    val change24hPct: Double?,
)

data class FlexVerificationResult(
    val kind: VerificationKind,
    val subjectLabel: String,
    val subjectSubtitle: String,
    val addressOrMint: String,
    val skrDomain: String? = null,
    val verdict: FlexVerdict,
    val verdictHeadline: String,
    val verdictReasons: List<String>,
    val variancePct: Double? = null,
    // Token metrics
    val livePriceUsd: Double? = null,
    val change24hPct: Double? = null,
    val change7dPct: Double? = null,
    val poolTvlUsd: Double? = null,
    val poolBuys24h: Int? = null,
    val poolSells24h: Int? = null,
    val top10HolderPct: Double? = null,
    val holdersCount: Int? = null,
    val holders7dDeltaPct: Double? = null,
    val insightTitle: String? = null,
    // Wallet metrics
    val liveBalanceUsd: Double? = null,
    val realizedPnlUsd: Double? = null,
    val unrealizedPnlUsd: Double? = null,
    val totalPnlUsd: Double? = null,
    val totalTokens: Int? = null,
    val recentBuys: Int? = null,
    val recentSells: Int? = null,
    val topHoldings: List<WalletHoldingItem> = emptyList(),
    // Claims echoed
    val claimedSummary: String? = null,
    // On-chain receipt payload
    val memoPayload: String,
    val attribution: String = "Data via CoinGecko API",
    val checkedAtIso: String,
    val provenance: List<ProvenanceEntry> = emptyList(),
    val memoTxSignature: String? = null,
    val memoCluster: String = "devnet",
)

data class SiwsChallenge(
    val domain: String,
    val statement: String,
    val uri: String,
    val version: String,
    val chainId: String,
    val nonce: String,
    val issuedAt: String,
    val expirationTime: String,
    val token: String,
)

data class SgtVerificationStatus(
    val verified: Boolean,
    val hasSeekerGenesisToken: Boolean,
    val sgtMints: List<String>,
    val skrDomain: String?,
)
