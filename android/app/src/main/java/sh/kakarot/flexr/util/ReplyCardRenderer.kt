package sh.kakarot.flexr.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import sh.kakarot.flexr.R
import sh.kakarot.flexr.data.FlexrApiClient
import sh.kakarot.flexr.domain.FlexVerdict
import sh.kakarot.flexr.domain.FlexVerificationResult
import sh.kakarot.flexr.domain.VerificationKind
import java.io.File
import java.io.FileOutputStream

object ReplyCardRenderer {
    fun renderAndShare(
        context: Context,
        result: FlexVerificationResult,
        sourcePreview: Bitmap?,
        signerLabel: String?,
        hasSgt: Boolean,
    ) {
        val card = renderCardBitmap(context, result, sourcePreview, signerLabel, hasSgt)
        val dir = File(context.cacheDir, "cards").apply { mkdirs() }
        val file = File(dir, "flexr_receipt_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            card.compress(Bitmap.CompressFormat.PNG, 96, out)
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_TEXT,
                "Checked with FLEXR (${result.verdict.label}): ${result.verdictHeadline}. ${result.attribution}."
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share FLEXR Receipt").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun renderCardBitmap(
        context: Context,
        result: FlexVerificationResult,
        sourcePreview: Bitmap?,
        signerLabel: String?,
        hasSgt: Boolean,
    ): Bitmap {
        val w = 1080
        val h = 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val sans = ResourcesCompat.getFont(context, R.font.schibsted_grotesk) ?: Typeface.SANS_SERIF
        val mono = ResourcesCompat.getFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE

        val bg = Color.parseColor("#0E1014")
        val cardBg = Color.parseColor("#16191E")
        val border = Color.parseColor("#26292E")
        val ink = Color.parseColor("#F2F3F5")
        val muted = Color.parseColor("#969AA1")
        val mint = Color.parseColor("#0D946C")
        val mintBright = Color.parseColor("#2CB386")
        val coral = Color.parseColor("#D9484D")
        val amber = Color.parseColor("#D9822B")

        val verdictColor = when (result.verdict) {
            FlexVerdict.VERIFIED_FLEX -> mintBright
            FlexVerdict.LARP -> coral
            FlexVerdict.OVERSTATED, FlexVerdict.THIN_LIQUIDITY -> amber
            FlexVerdict.UNVERIFIED_CLAIM -> muted
        }

        c.drawColor(bg)

        // Header: FLEXR F-stamp + wordmark
        drawFlexrMark(c, 72f, 88f, 76f)
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            typeface = Typeface.create(sans, Typeface.BOLD)
            textSize = 54f
            letterSpacing = 0.04f
        }
        c.drawText("FLEXR", 172f, 146f, brandPaint)

        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            typeface = mono
            textSize = 26f
        }
        c.drawText("ON-CHAIN RECEIPT", 740f, 138f, metaPaint)

        // Verdict pill banner
        val pillRect = RectF(72f, 224f, 1008f, 366f)
        val pillFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(38, Color.red(verdictColor), Color.green(verdictColor), Color.blue(verdictColor))
        }
        val pillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = verdictColor
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        c.drawRoundRect(pillRect, 24f, 24f, pillFill)
        c.drawRoundRect(pillRect, 24f, 24f, pillStroke)

        val verdictPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = verdictColor
            typeface = Typeface.create(sans, Typeface.BOLD)
            textSize = 58f
        }
        c.drawText(result.verdict.label, 110f, 316f, verdictPaint)

        // Subject & headline
        val subjectPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            typeface = Typeface.create(sans, Typeface.BOLD)
            textSize = 68f
        }
        c.drawText(result.subjectLabel.take(20), 72f, 474f, subjectPaint)

        val headlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C9CDD4")
            typeface = sans
            textSize = 36f
        }
        drawWrappedText(c, result.verdictHeadline, 72f, 536f, 936f, 48f, headlinePaint, 2)

        var y = 668f

        // Optional cropped source screenshot preview
        if (sourcePreview != null) {
            val previewRect = RectF(72f, y, 1008f, y + 360f)
            val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = border
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            c.drawRoundRect(previewRect, 24f, 24f, framePaint)
            c.save()
            val clipPath = Path().apply { addRoundRect(previewRect, 24f, 24f, Path.Direction.CW) }
            c.clipPath(clipPath)
            val src = Rect(0, 0, sourcePreview.width, sourcePreview.height)
            c.drawBitmap(sourcePreview, src, previewRect, Paint(Paint.FILTER_BITMAP_FLAG))
            c.restore()
            c.drawRoundRect(previewRect, 24f, 24f, strokePaint)
            y += 408f
        }

        // Key live CoinGecko metrics card
        val metricsRect = RectF(72f, y, 1008f, y + 330f)
        c.drawRoundRect(metricsRect, 24f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg })
        c.drawRoundRect(
            metricsRect,
            24f,
            24f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = border
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
        )

        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            typeface = sans
            textSize = 26f
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            typeface = Typeface.create(mono, Typeface.BOLD)
            textSize = 42f
        }

        if (result.kind == VerificationKind.WALLET) {
            drawMetricCell(c, 112f, y + 58f, "Live Solana balance", result.liveBalanceUsd?.let { FlexrApiClient.formatShortUsd(it) } ?: "--", lblPaint, valPaint)
            drawMetricCell(c, 560f, y + 58f, "Realized PnL", result.realizedPnlUsd?.let { FlexrApiClient.formatShortUsd(it) } ?: "--", lblPaint, valPaint)
            drawMetricCell(c, 112f, y + 204f, "Claimed in post", result.claimedSummary?.take(22) ?: "Wallet audit", lblPaint, valPaint.apply { textSize = 30f })
            drawMetricCell(c, 560f, y + 204f, "Tracked SPL tokens", "${result.totalTokens ?: 0}", lblPaint, valPaint.apply { textSize = 42f })
        } else {
            drawMetricCell(c, 112f, y + 58f, "Live CoinGecko spot", result.livePriceUsd?.let { FlexrApiClient.formatShortUsd(it) } ?: "--", lblPaint, valPaint)
            drawMetricCell(c, 560f, y + 58f, "Solana DEX TVL", result.poolTvlUsd?.let { FlexrApiClient.formatShortUsd(it) } ?: "--", lblPaint, valPaint)
            drawMetricCell(c, 112f, y + 204f, "Top-10 supply", result.top10HolderPct?.let { "${"%.1f".format(it)}%" } ?: "--", lblPaint, valPaint)
            drawMetricCell(
                c,
                560f,
                y + 204f,
                "24h price change",
                result.change24hPct?.let { "${if (it >= 0) "+" else ""}${"%.1f".format(it)}%" } ?: "--",
                lblPaint,
                valPaint
            )
        }
        y += 374f

        // Top evidence line
        val reason = result.verdictReasons.firstOrNull().orEmpty()
        if (reason.isNotBlank()) {
            drawWrappedText(c, reason, 72f, y + 24f, 936f, 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D4D8DF")
                typeface = sans
                textSize = 31f
            }, 3)
        }

        // Bottom provenance footer
        val footerTop = 1660f
        c.drawLine(72f, footerTop, 1008f, footerTop, Paint().apply { color = border; strokeWidth = 2f })

        val provPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mintBright
            typeface = mono
            textSize = 25f
        }
        val sigLine = result.memoTxSignature?.let { "Solana Memo TX: ${it.take(16)}...${it.takeLast(8)}" }
            ?: "Memo hash: ${result.memoPayload.takeLast(12)}"
        c.drawText(sigLine, 72f, footerTop + 56f, provPaint)

        val signerInfo = buildString {
            append(signerLabel ?: "Unstamped local check")
            if (hasSgt) append("  |  Seeker SGT Verified")
        }
        c.drawText(signerInfo, 72f, footerTop + 104f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            typeface = mono
            textSize = 24f
        })

        c.drawText("${result.attribution}  |  Built on Solana Seeker", 72f, footerTop + 164f, metaPaint)
        return bmp
    }

    private fun drawMetricCell(
        c: Canvas,
        x: Float,
        y: Float,
        label: String,
        value: String,
        lblPaint: Paint,
        valPaint: Paint,
    ) {
        c.drawText(label, x, y, lblPaint)
        c.drawText(value, x, y + 54f, valPaint)
    }

    private fun drawFlexrMark(c: Canvas, left: Float, top: Float, size: Float) {
        val s = size / 100f
        val whitePath = Path().apply {
            moveTo(left + 16f * s, top + 14f * s)
            lineTo(left + 86f * s, top + 14f * s)
            lineTo(left + 73f * s, top + 33f * s)
            lineTo(left + 35f * s, top + 33f * s)
            lineTo(left + 35f * s, top + 86f * s)
            lineTo(left + 16f * s, top + 86f * s)
            close()
        }
        val mintPath = Path().apply {
            moveTo(left + 47f * s, top + 48f * s)
            lineTo(left + 79f * s, top + 48f * s)
            lineTo(left + 66f * s, top + 67f * s)
            lineTo(left + 47f * s, top + 67f * s)
            close()
        }
        c.drawPath(whitePath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F2F3F5") })
        c.drawPath(mintPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0D946C") })
    }

    private fun drawWrappedText(
        c: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        paint: Paint,
        maxLines: Int,
    ) {
        val words = text.split(Regex("\\s+"))
        var line = ""
        var y = startY
        var lines = 0
        for (word in words) {
            val test = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(test) <= maxWidth) {
                line = test
            } else {
                c.drawText(line, x, y, paint)
                lines++
                if (lines >= maxLines) return
                y += lineHeight
                line = word
            }
        }
        if (line.isNotEmpty() && lines < maxLines) {
            c.drawText(line, x, y, paint)
        }
    }
}
