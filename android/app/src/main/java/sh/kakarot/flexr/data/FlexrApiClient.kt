package sh.kakarot.flexr.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import sh.kakarot.flexr.BuildConfig
import sh.kakarot.flexr.domain.FlexVerdict
import sh.kakarot.flexr.domain.FlexVerificationResult
import sh.kakarot.flexr.domain.OcrExtraction
import sh.kakarot.flexr.domain.ProvenanceEntry
import sh.kakarot.flexr.domain.SgtVerificationStatus
import sh.kakarot.flexr.domain.SiwsChallenge
import sh.kakarot.flexr.domain.VerificationKind
import sh.kakarot.flexr.domain.WalletHoldingItem
import java.io.IOException
import java.util.concurrent.TimeUnit

class FlexrApiClient(
    private val baseUrlProvider: () -> String = { BuildConfig.PROXY_BASE_URL },
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun normalizedBase(): String = baseUrlProvider().trim().trimEnd('/')

    suspend fun verifyExtraction(extraction: OcrExtraction): FlexVerificationResult =
        withContext(Dispatchers.IO) {
            val query = extraction.primaryQuery
                ?: throw IOException("No Solana ticker, mint, or wallet address detected in screenshot.")

            if (extraction.detectedKind == VerificationKind.WALLET) {
                verifyWallet(
                    address = query,
                    claimedPnlUsd = extraction.claimedPnlUsd,
                    claimedBalanceUsd = extraction.claimedBalanceUsd,
                    rawClaim = extraction.rawText.take(200),
                )
            } else {
                verifyToken(
                    query = query,
                    claimedPriceUsd = extraction.claimedPriceUsd,
                    claimedGainPct = extraction.claimedGainPct,
                    claimedMultiplier = extraction.claimedMultiplier,
                    rawClaim = extraction.rawText.take(200),
                )
            }
        }

    suspend fun verifyToken(
        query: String,
        claimedPriceUsd: Double? = null,
        claimedGainPct: Double? = null,
        claimedMultiplier: Double? = null,
        rawClaim: String? = null,
    ): FlexVerificationResult = withContext(Dispatchers.IO) {
        val urlBuilder = "${normalizedBase()}/api/verify/token".toHttpUrlOrNull()?.newBuilder()
            ?: throw IOException("Invalid proxy base URL")
        urlBuilder.addQueryParameter("query", query)
        claimedPriceUsd?.let { urlBuilder.addQueryParameter("claimedPrice", it.toString()) }
        claimedGainPct?.let { urlBuilder.addQueryParameter("claimedPct", it.toString()) }
        claimedMultiplier?.let { urlBuilder.addQueryParameter("claimedMult", it.toString()) }
        rawClaim?.let { urlBuilder.addQueryParameter("rawClaim", it) }

        val json = executeGetJson(urlBuilder.build().toString())
        val reasons = json.optJSONArray("verdictReasons").toStringList()
        val provenance = json.optJSONArray("provenance").toProvenanceList()
        val claimParts = buildList {
            claimedPriceUsd?.let { add("Target ${formatShortUsd(it)}") }
            claimedGainPct?.let { add("+${it.toInt()}% gain") }
            claimedMultiplier?.let { add("${it}x call") }
        }

        FlexVerificationResult(
            kind = VerificationKind.TOKEN,
            subjectLabel = "\$${json.optString("symbol", query.uppercase())}",
            subjectSubtitle = json.optString("name", ""),
            addressOrMint = json.optString("mint", query),
            verdict = FlexVerdict.fromWire(json.optString("verdict")),
            verdictHeadline = json.optString("verdictHeadline"),
            verdictReasons = reasons,
            variancePct = json.optNullableDouble("variancePct"),
            livePriceUsd = json.optNullableDouble("livePriceUsd"),
            change24hPct = json.optNullableDouble("change24hPct"),
            change7dPct = json.optNullableDouble("change7dPct"),
            poolTvlUsd = json.optNullableDouble("poolTvlUsd"),
            poolBuys24h = json.optNullableInt("poolBuys24h"),
            poolSells24h = json.optNullableInt("poolSells24h"),
            top10HolderPct = json.optNullableDouble("top10HolderPct"),
            holdersCount = json.optNullableInt("holdersCount"),
            holders7dDeltaPct = json.optNullableDouble("holders7dDeltaPct"),
            insightTitle = json.optNullableString("insightTitle"),
            claimedSummary = claimParts.takeIf { it.isNotEmpty() }?.joinToString(" / "),
            memoPayload = json.optString("memoPayload"),
            attribution = json.optString("attribution", "Data via CoinGecko API"),
            checkedAtIso = json.optString("checkedAtIso"),
            provenance = provenance,
        )
    }

    suspend fun verifyWallet(
        address: String,
        claimedPnlUsd: Double? = null,
        claimedBalanceUsd: Double? = null,
        rawClaim: String? = null,
    ): FlexVerificationResult = withContext(Dispatchers.IO) {
        val urlBuilder = "${normalizedBase()}/api/verify/wallet".toHttpUrlOrNull()?.newBuilder()
            ?: throw IOException("Invalid proxy base URL")
        urlBuilder.addQueryParameter("address", address)
        claimedPnlUsd?.let { urlBuilder.addQueryParameter("claimedPnl", it.toString()) }
        claimedBalanceUsd?.let { urlBuilder.addQueryParameter("claimedBalance", it.toString()) }
        rawClaim?.let { urlBuilder.addQueryParameter("rawClaim", it) }

        val json = executeGetJson(urlBuilder.build().toString())
        val reasons = json.optJSONArray("verdictReasons").toStringList()
        val provenance = json.optJSONArray("provenance").toProvenanceList()
        val holdingsArr = json.optJSONArray("topHoldings")
        val holdings = buildList {
            if (holdingsArr != null) {
                for (i in 0 until holdingsArr.length()) {
                    val o = holdingsArr.optJSONObject(i) ?: continue
                    add(
                        WalletHoldingItem(
                            symbol = o.optString("symbol"),
                            mint = o.optString("mint"),
                            valueUsd = o.optDouble("valueUsd", 0.0),
                            priceUsd = o.optDouble("priceUsd", 0.0),
                            change24hPct = o.optNullableDouble("change24hPct"),
                        )
                    )
                }
            }
        }
        val skr = json.optNullableString("skrDomain")
        val shortAddr = "${address.take(6)}...${address.takeLast(4)}"
        val claimParts = buildList {
            claimedPnlUsd?.let { add("Claimed PnL +${formatShortUsd(it)}") }
            claimedBalanceUsd?.let { add("Claimed Bal ${formatShortUsd(it)}") }
        }

        FlexVerificationResult(
            kind = VerificationKind.WALLET,
            subjectLabel = skr ?: shortAddr,
            subjectSubtitle = if (skr != null) shortAddr else "Solana Wallet PnL Audit",
            addressOrMint = address,
            skrDomain = skr,
            verdict = FlexVerdict.fromWire(json.optString("verdict")),
            verdictHeadline = json.optString("verdictHeadline"),
            verdictReasons = reasons,
            variancePct = json.optNullableDouble("variancePct"),
            liveBalanceUsd = json.optNullableDouble("liveBalanceUsd"),
            realizedPnlUsd = json.optNullableDouble("realizedPnlUsd"),
            unrealizedPnlUsd = json.optNullableDouble("unrealizedPnlUsd"),
            totalPnlUsd = json.optNullableDouble("totalPnlUsd"),
            totalTokens = json.optNullableInt("totalTokens"),
            recentBuys = json.optNullableInt("recentBuys"),
            recentSells = json.optNullableInt("recentSells"),
            topHoldings = holdings,
            claimedSummary = claimParts.takeIf { it.isNotEmpty() }?.joinToString(" / "),
            memoPayload = json.optString("memoPayload"),
            attribution = json.optString("attribution", "Data via CoinGecko API"),
            checkedAtIso = json.optString("checkedAtIso"),
            provenance = provenance,
        )
    }

    suspend fun fetchBlockhash(cluster: String = "devnet"): Pair<String, Long> =
        withContext(Dispatchers.IO) {
            val json = executeGetJson("${normalizedBase()}/api/blockhash?cluster=$cluster")
            val blockhash = json.optString("blockhash")
            if (blockhash.isBlank()) throw IOException("Missing blockhash from proxy")
            blockhash to json.optLong("minContextSlot", 0L)
        }

    suspend fun resolveSkrDomain(address: String): String? = withContext(Dispatchers.IO) {
        val body = JSONObject().put("address", address).toString().toRequestBody(jsonMedia)
        val req = Request.Builder()
            .url("${normalizedBase()}/api/resolve-address")
            .post(body)
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return@withContext null
            val obj = JSONObject(res.body?.string().orEmpty())
            obj.optNullableString("domain")
        }
    }

    suspend fun requestSiwsChallenge(): SiwsChallenge = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("${normalizedBase()}/api/siws/nonce")
            .post("{}".toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) throw IOException("SIWS nonce failed (${res.code})")
            val root = JSONObject(raw)
            val p = root.getJSONObject("payload")
            SiwsChallenge(
                domain = p.getString("domain"),
                statement = p.getString("statement"),
                uri = p.getString("uri"),
                version = p.getString("version"),
                chainId = p.getString("chainId"),
                nonce = p.getString("nonce"),
                issuedAt = p.getString("issuedAt"),
                expirationTime = p.getString("expirationTime"),
                token = root.getString("token"),
            )
        }
    }

    suspend fun verifySiwsAndSgt(
        address: String,
        nonce: String,
        token: String,
        signature: ByteArray,
        signedMessage: ByteArray,
    ): SgtVerificationStatus = withContext(Dispatchers.IO) {
        val sigArr = JSONArray().apply { signature.forEach { put(it.toInt() and 0xFF) } }
        val msgArr = JSONArray().apply { signedMessage.forEach { put(it.toInt() and 0xFF) } }
        val payload = JSONObject()
            .put("address", address)
            .put("nonce", nonce)
            .put("token", token)
            .put("signature", sigArr)
            .put("signedMessage", msgArr)
        val req = Request.Builder()
            .url("${normalizedBase()}/api/siws/verify")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val err = runCatching { JSONObject(raw).optString("error") }.getOrNull()
                throw IOException(err?.takeIf { it.isNotBlank() } ?: "SGT verification failed (${res.code})")
            }
            val obj = JSONObject(raw)
            SgtVerificationStatus(
                verified = obj.optBoolean("verified", false),
                hasSeekerGenesisToken = obj.optBoolean("hasSeekerGenesisToken", false),
                sgtMints = obj.optJSONArray("sgtMints").toStringList(),
                skrDomain = obj.optNullableString("skrDomain"),
            )
        }
    }

    private fun executeGetJson(url: String): JSONObject {
        val req = Request.Builder().url(url).get().build()
        client.newCall(req).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val err = runCatching { JSONObject(raw).optString("error") }.getOrNull()
                throw IOException(err?.takeIf { it.isNotBlank() } ?: "Proxy request failed (${res.code})")
            }
            return JSONObject(raw)
        }
    }

    private fun JSONArray?.toStringList(): List<String> = buildList {
        if (this@toStringList == null) return@buildList
        for (i in 0 until length()) {
            val s = optString(i)
            if (s.isNotBlank()) add(s)
        }
    }

    private fun JSONArray?.toProvenanceList(): List<ProvenanceEntry> = buildList {
        if (this@toProvenanceList == null) return@buildList
        for (i in 0 until length()) {
            val o = optJSONObject(i) ?: continue
            add(
                ProvenanceEntry(
                    endpoint = o.optString("endpoint"),
                    status = o.optInt("status", 200),
                    latencyMs = o.optInt("latencyMs", 0),
                    note = o.optString("note"),
                )
            )
        }
    }

    private fun JSONObject.optNullableDouble(key: String): Double? =
        if (!has(key) || isNull(key)) null else optDouble(key).takeIf { !it.isNaN() }

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (!has(key) || isNull(key)) null else optInt(key)

    private fun JSONObject.optNullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

    companion object {
        fun formatShortUsd(value: Double): String {
            val abs = kotlin.math.abs(value)
            val sign = if (value < 0) "-" else ""
            return when {
                abs >= 1_000_000_000.0 -> "${sign}\$${"%.2f".format(abs / 1_000_000_000.0)}B"
                abs >= 1_000_000.0 -> "${sign}\$${"%.2f".format(abs / 1_000_000.0)}M"
                abs >= 1_000.0 -> "${sign}\$${"%.1f".format(abs / 1_000.0)}K"
                abs >= 1.0 -> "${sign}\$${"%.2f".format(abs)}"
                abs >= 0.01 -> "${sign}\$${"%.4f".format(abs)}"
                abs == 0.0 -> "\$0.00"
                else -> "${sign}\$${"%.6f".format(abs)}"
            }
        }
    }
}
