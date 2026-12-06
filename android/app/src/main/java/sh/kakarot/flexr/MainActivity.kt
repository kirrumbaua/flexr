package sh.kakarot.flexr

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogs
import sh.kakarot.flexr.ui.FlexrAppScaffold
import sh.kakarot.flexr.ui.theme.FlexrTheme

class MainActivity : ComponentActivity() {
    private val viewModel: FlexrViewModel by viewModels()

    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.inspectSharedImageUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            FlexrTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                FlexrAppScaffold(
                    state = state,
                    onSelectTab = viewModel::selectTab,
                    onPickScreenshot = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onSelectSample = viewModel::inspectSampleDrawable,
                    onSubmitText = viewModel::inspectRawText,
                    onClearResult = viewModel::clearActiveResult,
                    onStampMemo = { viewModel.stampMemoOnSolana(this) },
                    onShareCard = { viewModel.shareReplyCard(this) },
                    onOpenReceipt = viewModel::openSavedReceipt,
                    onConnectWallet = { viewModel.connectWallet(this) },
                    onVerifySgt = { viewModel.verifySeekerGenesisToken(this) },
                    onDisconnectWallet = viewModel::disconnectWallet,
                    onSetCluster = viewModel::setCluster,
                )
                SeekerConnectDialogs(viewModel.dialogs)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val mime = intent.type.orEmpty()
        when {
            mime.startsWith("image/") -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (uri != null) {
                    viewModel.inspectSharedImageUri(uri)
                }
            }
            mime.startsWith("text/") -> {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!sharedText.isNullOrBlank()) {
                    viewModel.inspectRawText(sharedText)
                }
            }
        }
    }
}
