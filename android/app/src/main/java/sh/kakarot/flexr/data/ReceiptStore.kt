package sh.kakarot.flexr.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import sh.kakarot.flexr.domain.FlexVerdict
import sh.kakarot.flexr.domain.FlexVerificationResult
import sh.kakarot.flexr.domain.VerificationKind

class ReceiptStore(context: Context) {
    private val prefs = context.getSharedPreferences("flexr_receipts", Context.MODE_PRIVATE)

    fun loadAll(): List<FlexVerificationResult> {
        val raw = prefs.getString("items", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val reasons = buildList {
                        val rArr = o.optJSONArray("verdictReasons")
                        if (rArr != null) {
                            for (j in 0 until rArr.length()) add(rArr.optString(j))
                        }
                    }
                    add(
                        FlexVerificationResult(
                            kind = if (o.optString("kind") == "WALLET") VerificationKind.WALLET else VerificationKind.TOKEN,
                            subjectLabel = o.optString("subjectLabel"),
                            subjectSubtitle = o.optString("subjectSubtitle"),
                            addressOrMint = o.optString("addressOrMint"),
                            skrDomain = o.optString("skrDomain").takeIf { it.isNotBlank() },
                            verdict = FlexVerdict.fromWire(o.optString("verdict")),
                            verdictHeadline = o.optString("verdictHeadline"),
                            verdictReasons = reasons,
                            livePriceUsd = if (o.has("livePriceUsd") && !o.isNull("livePriceUsd")) o.optDouble("livePriceUsd") else null,
                            poolTvlUsd = if (o.has("poolTvlUsd") && !o.isNull("poolTvlUsd")) o.optDouble("poolTvlUsd") else null,
                            top10HolderPct = if (o.has("top10HolderPct") && !o.isNull("top10HolderPct")) o.optDouble("top10HolderPct") else null,
                            liveBalanceUsd = if (o.has("liveBalanceUsd") && !o.isNull("liveBalanceUsd")) o.optDouble("liveBalanceUsd") else null,
                            realizedPnlUsd = if (o.has("realizedPnlUsd") && !o.isNull("realizedPnlUsd")) o.optDouble("realizedPnlUsd") else null,
                            claimedSummary = o.optString("claimedSummary").takeIf { it.isNotBlank() },
                            memoPayload = o.optString("memoPayload"),
                            checkedAtIso = o.optString("checkedAtIso"),
                            memoTxSignature = o.optString("memoTxSignature").takeIf { it.isNotBlank() },
                            memoCluster = o.optString("memoCluster", "devnet"),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(item: FlexVerificationResult): List<FlexVerificationResult> {
        val current = loadAll().filterNot { it.memoPayload == item.memoPayload }
        val updated = (listOf(item) + current).take(25)
        val arr = JSONArray()
        updated.forEach { r ->
            arr.put(
                JSONObject()
                    .put("kind", r.kind.name)
                    .put("subjectLabel", r.subjectLabel)
                    .put("subjectSubtitle", r.subjectSubtitle)
                    .put("addressOrMint", r.addressOrMint)
                    .put("skrDomain", r.skrDomain ?: "")
                    .put("verdict", r.verdict.name)
                    .put("verdictHeadline", r.verdictHeadline)
                    .put("verdictReasons", JSONArray(r.verdictReasons))
                    .put("livePriceUsd", r.livePriceUsd)
                    .put("poolTvlUsd", r.poolTvlUsd)
                    .put("top10HolderPct", r.top10HolderPct)
                    .put("liveBalanceUsd", r.liveBalanceUsd)
                    .put("realizedPnlUsd", r.realizedPnlUsd)
                    .put("claimedSummary", r.claimedSummary ?: "")
                    .put("memoPayload", r.memoPayload)
                    .put("checkedAtIso", r.checkedAtIso)
                    .put("memoTxSignature", r.memoTxSignature ?: "")
                    .put("memoCluster", r.memoCluster)
            )
        }
        prefs.edit().putString("items", arr.toString()).apply()
        return updated
    }
}
