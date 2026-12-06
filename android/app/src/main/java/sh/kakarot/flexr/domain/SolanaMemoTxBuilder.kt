package sh.kakarot.flexr.domain

import com.funkatronics.encoders.Base58
import java.io.ByteArrayOutputStream

/**
 * Deterministic wire-format Solana Legacy Transaction serializer for SPL Memo v2 receipts.
 * Produces an unsigned transaction envelope with a single zero-filled 64-byte signature slot,
 * ready to pass directly into Mobile Wallet Adapter / Seeker Connect signAndSendTransactions().
 */
object SolanaMemoTxBuilder {
    const val MEMO_PROGRAM_ID = "MemoSq4gqABAXKb96qnH8TysNcWxMyWCqXgDLGmfcHr"

    fun encodeCompactU16(value: Int): ByteArray {
        require(value in 0..65535) { "compact-u16 out of range: $value" }
        val out = ByteArrayOutputStream()
        var remaining = value
        while (true) {
            var elem = remaining and 0x7F
            remaining = remaining ushr 7
            if (remaining == 0) {
                out.write(elem)
                break
            } else {
                elem = elem or 0x80
                out.write(elem)
            }
        }
        return out.toByteArray()
    }

    fun buildUnsignedMemoTransaction(
        feePayerBase58: String,
        recentBlockhashBase58: String,
        memoUtf8: String,
    ): ByteArray {
        val feePayerBytes = Base58.decode(feePayerBase58.trim())
        require(feePayerBytes.size == 32) { "Fee payer pubkey must decode to 32 bytes" }

        val blockhashBytes = Base58.decode(recentBlockhashBase58.trim())
        require(blockhashBytes.size == 32) { "Recent blockhash must decode to 32 bytes" }

        val memoProgramBytes = Base58.decode(MEMO_PROGRAM_ID)
        require(memoProgramBytes.size == 32) { "Memo program ID must decode to 32 bytes" }

        val memoData = memoUtf8.toByteArray(Charsets.UTF_8)
        require(memoData.isNotEmpty() && memoData.size <= 512) {
            "Memo payload must be between 1 and 512 UTF-8 bytes"
        }

        val tx = ByteArrayOutputStream()

        // 1. Signature section: 1 empty 64-byte signature slot for the fee payer
        tx.write(encodeCompactU16(1))
        tx.write(ByteArray(64))

        // 2. Message header: [numRequiredSignatures=1, numReadonlySignedAccounts=0, numReadonlyUnsignedAccounts=1]
        tx.write(1)
        tx.write(0)
        tx.write(1)

        // 3. Static account keys: [0] feePayer (writable signer), [1] Memo program (readonly unsigned)
        tx.write(encodeCompactU16(2))
        tx.write(feePayerBytes)
        tx.write(memoProgramBytes)

        // 4. Recent blockhash (32 bytes)
        tx.write(blockhashBytes)

        // 5. Instructions (1 Memo instruction referencing feePayer as signer account index 0)
        tx.write(encodeCompactU16(1))
        tx.write(1) // programIdIndex -> MemoSq4...
        tx.write(encodeCompactU16(1)) // 1 account index
        tx.write(0) // feePayer index
        tx.write(encodeCompactU16(memoData.size))
        tx.write(memoData)

        return tx.toByteArray()
    }
}
