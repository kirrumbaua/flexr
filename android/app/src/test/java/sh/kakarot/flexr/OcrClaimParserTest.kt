package sh.kakarot.flexr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import sh.kakarot.flexr.domain.OcrClaimParser
import sh.kakarot.flexr.domain.VerificationKind

class OcrClaimParserTest {

    @Test
    fun parsesWalletFlexScreenshotWithAddressAndPnl() {
        val ocr = """
            @sol_alpha_whale
            REALIZED PNL
            +$5,000,000,000
            PORTFOLIO BALANCE: $12,500,000
            SOLANA WALLET
            4GQeEya6ZTwvXre4Br6ZfDyfe2WQMkcDz2QbkJZazVqS
        """.trimIndent()

        val res = OcrClaimParser.parse(ocr, 142L)
        assertEquals(VerificationKind.WALLET, res.detectedKind)
        assertEquals("4GQeEya6ZTwvXre4Br6ZfDyfe2WQMkcDz2QbkJZazVqS", res.walletAddress)
        assertEquals("4GQeEya6ZTwvXre4Br6ZfDyfe2WQMkcDz2QbkJZazVqS", res.primaryQuery)
        assertEquals(5_000_000_000.0, res.claimedPnlUsd!!, 0.01)
        assertEquals(12_500_000.0, res.claimedBalanceUsd!!, 0.01)
        assertEquals(142L, res.ocrLatencyMs)
    }

    @Test
    fun parsesTokenHypeCallWithCashtagTargetAndMultiplier() {
        val ocr = """
            @ct_breakout_calls
            ${'$'}BONK breakout confirmed right now.
            Target: $0.000060 (+300% this week)
            Easy 5x move from here.
        """.trimIndent()

        val res = OcrClaimParser.parse(ocr, 118L)
        assertEquals(VerificationKind.TOKEN, res.detectedKind)
        assertEquals("BONK", res.tokenSymbol)
        assertEquals("BONK", res.primaryQuery)
        assertEquals(0.000060, res.claimedPriceUsd!!, 1e-9)
        assertEquals(300.0, res.claimedGainPct!!, 0.01)
        assertEquals(5.0, res.claimedMultiplier!!, 0.01)
        assertNull(res.walletAddress)
    }

    @Test
    fun recognizesKnownSolanaMintAsTokenNotWallet() {
        val ocr = "Mint: JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN deep liquidity"
        val res = OcrClaimParser.parse(ocr)
        assertEquals(VerificationKind.TOKEN, res.detectedKind)
        assertEquals("JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN", res.tokenMint)
        assertEquals("JUP", res.tokenSymbol)
        assertNull(res.walletAddress)
    }

    @Test
    fun parsesShorthandSuffixesForWalletFlex() {
        val ocr = "Wallet PnL +$250K on 8sLbNZoA1cfnvMJLPfp98ZLAnFSYCFApfJKMbiXNLwxj"
        val res = OcrClaimParser.parse(ocr)
        assertEquals(VerificationKind.WALLET, res.detectedKind)
        assertNotNull(res.claimedPnlUsd)
        assertEquals(250_000.0, res.claimedPnlUsd!!, 0.01)
    }
}
