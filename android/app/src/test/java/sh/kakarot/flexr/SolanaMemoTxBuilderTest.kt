package sh.kakarot.flexr

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sh.kakarot.flexr.domain.SolanaMemoTxBuilder

class SolanaMemoTxBuilderTest {

    @Test
    fun encodesCompactU16Correctly() {
        assertArrayEquals(byteArrayOf(0x00), SolanaMemoTxBuilder.encodeCompactU16(0))
        assertArrayEquals(byteArrayOf(0x01), SolanaMemoTxBuilder.encodeCompactU16(1))
        assertArrayEquals(byteArrayOf(0x7F), SolanaMemoTxBuilder.encodeCompactU16(127))
        assertArrayEquals(byteArrayOf(0x80.toByte(), 0x01), SolanaMemoTxBuilder.encodeCompactU16(128))
    }

    @Test
    fun buildsValidSolanaLegacyMemoTransactionWireBytes() {
        val payer = "4GQeEya6ZTwvXre4Br6ZfDyfe2WQMkcDz2QbkJZazVqS"
        val blockhash = "wbfSAbGoqSiVM4M2qWXpdyuyjbUMj4qwZk87aNgmegT"
        val memo = "FLEXR|v1|LARP|BONK|\$0.00000178|2ea1249ad60a"

        val tx = SolanaMemoTxBuilder.buildUnsignedMemoTransaction(payer, blockhash, memo)

        // 1 (sig count) + 64 (empty sig) + 3 (header) + 1 (keys count) + 64 (2 keys) + 32 (blockhash)
        // + 1 (ix count) + 1 (prog idx) + 1 (acc count) + 1 (payer idx) + 1 (data len) + memo.length
        val expectedLength = 1 + 64 + 3 + 1 + 64 + 32 + 1 + 1 + 1 + 1 + 1 + memo.toByteArray(Charsets.UTF_8).size
        assertEquals(expectedLength, tx.size)
        // Starts with compact-u16(1) followed by 64 zero signature bytes
        assertEquals(1.toByte(), tx[0])
        assertTrue((1..64).all { tx[it] == 0.toByte() })
        // Message header at bytes 65..67: [1, 0, 1]
        assertEquals(1.toByte(), tx[65])
        assertEquals(0.toByte(), tx[66])
        assertEquals(1.toByte(), tx[67])
        // Tail matches exact UTF-8 memo payload
        val tail = tx.copyOfRange(tx.size - memo.length, tx.size).toString(Charsets.UTF_8)
        assertEquals(memo, tail)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsEmptyMemoPayload() {
        SolanaMemoTxBuilder.buildUnsignedMemoTransaction(
            feePayerBase58 = "4GQeEya6ZTwvXre4Br6ZfDyfe2WQMkcDz2QbkJZazVqS",
            recentBlockhashBase58 = "wbfSAbGoqSiVM4M2qWXpdyuyjbUMj4qwZk87aNgmegT",
            memoUtf8 = "",
        )
    }
}
