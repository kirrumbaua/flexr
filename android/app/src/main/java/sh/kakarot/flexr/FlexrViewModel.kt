package sh.kakarot.flexr

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.funkatronics.encoders.Base58
import com.solanamobile.seekerconnect.DappIdentity
import com.solanamobile.seekerconnect.SeekerConnect
import com.solanamobile.seekerconnect.SeekerConnectConfig
import com.solanamobile.seekerconnect.SeekerConnectException
import com.solanamobile.seekerconnect.SeekerSignInPayload
import com.solanamobile.seekerconnect.android.MwaSeekerLink
import com.solanamobile.seekerconnect.android.SharedPreferencesAuthorizationCache
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.kakarot.flexr.data.FlexrApiClient
import sh.kakarot.flexr.data.ReceiptStore
import sh.kakarot.flexr.domain.FlexVerificationResult
import sh.kakarot.flexr.domain.OcrClaimParser
import sh.kakarot.flexr.domain.OcrExtraction
import sh.kakarot.flexr.domain.SgtVerificationStatus
import sh.kakarot.flexr.domain.SolanaMemoTxBuilder
import sh.kakarot.flexr.util.HapticsHelper
import sh.kakarot.flexr.util.OcrEngine
import sh.kakarot.flexr.util.ReplyCardRenderer

enum class FlexrTab {
    CHECK,
    RECEIPTS,
    SEEKER,
}

data class FlexrUiState(
    val activeTab: FlexrTab = FlexrTab.CHECK,
    val walletAddress: String? = null,
    val skrDomain: String? = null,
    val sgtStatus: SgtVerificationStatus? = null,
    val cluster: String = "devnet",
    val isScanningOcr: Boolean = false,
    val isVerifying: Boolean = false,
    val isWalletBusy: Boolean = false,
    val sourceBitmap: Bitmap? = null,
    val lastExtraction: OcrExtraction? = null,
    val activeResult: FlexVerificationResult? = null,
    val receipts: List<FlexVerificationResult> = emptyList(),
    val statusNotice: String? = null,
    val errorBanner: String? = null,
)

class FlexrViewModel(application: Application) : AndroidViewModel(application) {

    val dialogs = SeekerConnectDialogState()

    private val apiClient = FlexrApiClient()
    private val receiptStore = ReceiptStore(application)

    private val seekerConnect = SeekerConnect(
        SeekerConnectConfig(
            identity = DappIdentity(
                name = "FLEXR",
                uri = BuildConfig.PROXY_BASE_URL,
                icon = "icon.png",
            ),
            chain = "solana:devnet",
        ),
        MwaSeekerLink(application),
        SharedPreferencesAuthorizationCache(application),
        dialogs,
    )

    private val _uiState = MutableStateFlow(
        FlexrUiState(receipts = receiptStore.loadAll())
    )
    val uiState: StateFlow<FlexrUiState> = _uiState.asStateFlow()

    init {
        seekerConnect.authorization
            .onEach { auth ->
                val addr = auth?.accounts?.firstOrNull()?.address
                _uiState.update { it.copy(walletAddress = addr) }
                if (addr != null) {
                    resolveConnectedSkr(addr)
                } else {
                    _uiState.update { it.copy(skrDomain = null, sgtStatus = null) }
                }
            }
            .launchIn(viewModelScope)
        viewModelScope.launch { seekerConnect.restore() }
    }

    fun selectTab(tab: FlexrTab) {
        _uiState.update { it.copy(activeTab = tab, errorBanner = null) }
    }

    fun clearActiveResult() {
        _uiState.update {
            it.copy(
                activeResult = null,
                sourceBitmap = null,
                lastExtraction = null,
                errorBanner = null,
                statusNotice = null,
            )
        }
    }

    fun openSavedReceipt(receipt: FlexVerificationResult) {
        _uiState.update {
            it.copy(
                activeTab = FlexrTab.CHECK,
                activeResult = receipt,
                sourceBitmap = null,
                lastExtraction = null,
                errorBanner = null,
            )
        }
    }

    fun setCluster(cluster: String) {
        _uiState.update { it.copy(cluster = cluster) }
    }

    fun inspectSharedImageUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeTab = FlexrTab.CHECK,
                    isScanningOcr = true,
                    isVerifying = false,
                    errorBanner = null,
                    statusNotice = "Running on-device ML Kit OCR...",
                )
            }
            try {
                val app = getApplication<Application>()
                val preview = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
                val extraction = OcrEngine.scanUri(app, uri)
                _uiState.update {
                    it.copy(
                        sourceBitmap = preview,
                        lastExtraction = extraction,
                        isScanningOcr = false,
                        isVerifying = true,
                        statusNotice = "OCR ${extraction.ocrLatencyMs}ms. Querying CoinGecko Pro...",
                    )
                }
                verifyExtractionInternal(extraction)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isScanningOcr = false,
                        isVerifying = false,
                        statusNotice = null,
                        errorBanner = e.message ?: "Unable to read shared image",
                    )
                }
            }
        }
    }

    fun inspectSampleDrawable(drawableResId: Int) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeTab = FlexrTab.CHECK,
                    isScanningOcr = true,
                    isVerifying = false,
                    errorBanner = null,
                    statusNotice = "Scanning sample screenshot with ML Kit OCR...",
                )
            }
            try {
                val app = getApplication<Application>()
                val bmp = withContext(Dispatchers.IO) {
                    BitmapFactory.decodeResource(app.resources, drawableResId)
                } ?: throw IllegalStateException("Could not decode sample drawable")

                val extraction = OcrEngine.scanBitmap(bmp)
                _uiState.update {
                    it.copy(
                        sourceBitmap = bmp,
                        lastExtraction = extraction,
                        isScanningOcr = false,
                        isVerifying = true,
                        statusNotice = "OCR ${extraction.ocrLatencyMs}ms. Checking CoinGecko Pro...",
                    )
                }
                verifyExtractionInternal(extraction)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isScanningOcr = false,
                        isVerifying = false,
                        statusNotice = null,
                        errorBanner = e.message ?: "Sample scan failed",
                    )
                }
            }
        }
    }

    fun inspectRawText(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val extraction = OcrClaimParser.parse(trimmed, 0L)
            _uiState.update {
                it.copy(
                    activeTab = FlexrTab.CHECK,
                    sourceBitmap = null,
                    lastExtraction = extraction,
                    isScanningOcr = false,
                    isVerifying = true,
                    errorBanner = null,
                    statusNotice = "Verifying against CoinGecko Pro...",
                )
            }
            verifyExtractionInternal(extraction)
        }
    }

    private suspend fun verifyExtractionInternal(extraction: OcrExtraction) {
        try {
            val result = apiClient.verifyExtraction(extraction)
            val saved = receiptStore.save(result)
            HapticsHelper.fireVerdictHaptic(getApplication(), result.verdict)
            _uiState.update {
                it.copy(
                    isVerifying = false,
                    activeResult = result,
                    receipts = saved,
                    statusNotice = null,
                    errorBanner = null,
                )
            }
        } catch (e: Exception) {
            _uiState.update {
                it.copy(
                    isVerifying = false,
                    statusNotice = null,
                    errorBanner = e.message ?: "CoinGecko proxy verification failed",
                )
            }
        }
    }

    fun connectWallet(host: ComponentActivity) = host.lifecycleScope.launch {
        _uiState.update { it.copy(isWalletBusy = true, errorBanner = null, statusNotice = null) }
        try {
            seekerConnect.connect(host)
        } catch (e: SeekerConnectException) {
            if (e.code.name != "CANCELLED") {
                _uiState.update { it.copy(errorBanner = "Wallet connect failed (${e.code})") }
            }
        } finally {
            _uiState.update { it.copy(isWalletBusy = false) }
        }
    }

    fun disconnectWallet() = viewModelScope.launch {
        seekerConnect.disconnect()
        _uiState.update {
            it.copy(
                walletAddress = null,
                skrDomain = null,
                sgtStatus = null,
                statusNotice = "Wallet disconnected",
            )
        }
    }

    fun verifySeekerGenesisToken(host: ComponentActivity) = host.lifecycleScope.launch {
        _uiState.update {
            it.copy(
                isWalletBusy = true,
                errorBanner = null,
                statusNotice = "Requesting server SIWS nonce...",
            )
        }
        try {
            val challenge = apiClient.requestSiwsChallenge()
            val payload = SeekerSignInPayload(
                domain = challenge.domain,
                statement = challenge.statement,
                uri = challenge.uri,
                version = challenge.version,
                chainId = challenge.chainId,
                nonce = challenge.nonce,
                issuedAt = challenge.issuedAt,
                expirationTime = challenge.expirationTime,
            )
            val output = seekerConnect.signIn(host, payload)
            _uiState.update { it.copy(statusNotice = "Verifying signature and mainnet SGT...") }
            val status = apiClient.verifySiwsAndSgt(
                address = output.address,
                nonce = challenge.nonce,
                token = challenge.token,
                signature = output.signature,
                signedMessage = output.signedMessage,
            )
            _uiState.update {
                it.copy(
                    walletAddress = output.address,
                    skrDomain = status.skrDomain ?: it.skrDomain,
                    sgtStatus = status,
                    statusNotice = if (status.hasSeekerGenesisToken) {
                        "Seeker Genesis Token verified on mainnet (${status.sgtMints.size} SGT)"
                    } else {
                        "Wallet verified via SIWS (no Seeker Genesis Token found on mainnet)"
                    },
                )
            }
        } catch (e: SeekerConnectException) {
            if (e.code.name != "CANCELLED") {
                _uiState.update { it.copy(errorBanner = "SIWS failed (${e.code})") }
            }
        } catch (e: Exception) {
            _uiState.update { it.copy(errorBanner = e.message ?: "SGT verification error") }
        } finally {
            _uiState.update { it.copy(isWalletBusy = false) }
        }
    }

    fun stampMemoOnSolana(host: ComponentActivity) = host.lifecycleScope.launch {
        val current = _uiState.value.activeResult ?: return@launch
        val cluster = _uiState.value.cluster
        _uiState.update {
            it.copy(
                isWalletBusy = true,
                errorBanner = null,
                statusNotice = "Preparing Solana $cluster Memo transaction...",
            )
        }
        try {
            val auth = seekerConnect.authorization.value ?: seekerConnect.connect(host)
            val payer = auth.accounts.firstOrNull()?.address
                ?: throw IllegalStateException("No wallet account authorized")

            val (blockhash, _) = apiClient.fetchBlockhash(cluster)
            val txBytes = SolanaMemoTxBuilder.buildUnsignedMemoTransaction(
                feePayerBase58 = payer,
                recentBlockhashBase58 = blockhash,
                memoUtf8 = current.memoPayload,
            )

            _uiState.update { it.copy(statusNotice = "Approve Memo receipt in wallet...") }
            val sigBytes = seekerConnect.signAndSendTransactions(host, listOf(txBytes)).single()
            val sigBase58 = Base58.encodeToString(sigBytes)

            val stamped = current.copy(
                memoTxSignature = sigBase58,
                memoCluster = cluster,
            )
            val updatedReceipts = receiptStore.save(stamped)
            HapticsHelper.fireVerdictHaptic(getApplication(), current.verdict)
            _uiState.update {
                it.copy(
                    activeResult = stamped,
                    receipts = updatedReceipts,
                    statusNotice = "Stamped on Solana $cluster: ${sigBase58.take(10)}...${sigBase58.takeLast(6)}",
                )
            }
        } catch (e: SeekerConnectException) {
            if (e.code.name != "CANCELLED") {
                _uiState.update { it.copy(errorBanner = "Wallet signing failed (${e.code})") }
            } else {
                _uiState.update { it.copy(statusNotice = null) }
            }
        } catch (e: Exception) {
            _uiState.update {
                it.copy(
                    statusNotice = null,
                    errorBanner = e.message ?: "Could not stamp Solana Memo receipt",
                )
            }
        } finally {
            _uiState.update { it.copy(isWalletBusy = false) }
        }
    }

    fun shareReplyCard(host: ComponentActivity) {
        val state = _uiState.value
        val result = state.activeResult ?: return
        val signer = when {
            state.skrDomain != null && state.walletAddress != null ->
                "${state.skrDomain} (${state.walletAddress.take(4)}..${state.walletAddress.takeLast(4)})"
            state.walletAddress != null ->
                "${state.walletAddress.take(6)}...${state.walletAddress.takeLast(4)}"
            else -> null
        }
        ReplyCardRenderer.renderAndShare(
            context = host,
            result = result,
            sourcePreview = state.sourceBitmap,
            signerLabel = signer,
            hasSgt = state.sgtStatus?.hasSeekerGenesisToken == true,
        )
    }

    private fun resolveConnectedSkr(address: String) {
        viewModelScope.launch {
            val domain = runCatching { apiClient.resolveSkrDomain(address) }.getOrNull()
            _uiState.update { it.copy(skrDomain = domain) }
        }
    }
}
