package sh.kakarot.flexr.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solanamobile.seekerconnect.compose.SeekerConnectButton
import com.solanamobile.seekerconnect.compose.SeekerConnectButtonVariant
import sh.kakarot.flexr.FlexrTab
import sh.kakarot.flexr.FlexrUiState
import sh.kakarot.flexr.R
import sh.kakarot.flexr.data.FlexrApiClient
import sh.kakarot.flexr.domain.FlexVerdict
import sh.kakarot.flexr.domain.FlexVerificationResult
import sh.kakarot.flexr.domain.ProvenanceEntry
import sh.kakarot.flexr.domain.VerificationKind
import sh.kakarot.flexr.domain.WalletHoldingItem
import sh.kakarot.flexr.ui.theme.FlexrColors
import sh.kakarot.flexr.ui.theme.FlexrTheme
import sh.kakarot.flexr.ui.theme.JetBrainsMonoFont
import sh.kakarot.flexr.ui.theme.SchibstedFont

@Composable
fun FlexrAppScaffold(
    state: FlexrUiState,
    onSelectTab: (FlexrTab) -> Unit,
    onPickScreenshot: () -> Unit,
    onSelectSample: (Int) -> Unit,
    onSubmitText: (String) -> Unit,
    onClearResult: () -> Unit,
    onStampMemo: () -> Unit,
    onShareCard: () -> Unit,
    onOpenReceipt: (FlexVerificationResult) -> Unit,
    onConnectWallet: () -> Unit,
    onVerifySgt: () -> Unit,
    onDisconnectWallet: () -> Unit,
    onSetCluster: (String) -> Unit,
) {
    Scaffold(
        containerColor = FlexrColors.Ground,
        topBar = {
            FlexrTopBar(
                walletAddress = state.walletAddress,
                skrDomain = state.skrDomain,
                hasSgt = state.sgtStatus?.hasSeekerGenesisToken == true,
                onWalletTap = { onSelectTab(FlexrTab.SEEKER) },
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = FlexrColors.Surface,
                tonalElevation = 0.dp,
                modifier = Modifier.border(width = 1.dp, color = FlexrColors.Hairline),
            ) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = FlexrColors.MintBright,
                    selectedTextColor = FlexrColors.Ink,
                    unselectedIconColor = FlexrColors.InkMuted,
                    unselectedTextColor = FlexrColors.InkMuted,
                    indicatorColor = FlexrColors.MintTint,
                )
                NavigationBarItem(
                    selected = state.activeTab == FlexrTab.CHECK,
                    onClick = { onSelectTab(FlexrTab.CHECK) },
                    icon = { Icon(Icons.Outlined.QrCodeScanner, contentDescription = "Check") },
                    label = { Text("Check") },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = state.activeTab == FlexrTab.RECEIPTS,
                    onClick = { onSelectTab(FlexrTab.RECEIPTS) },
                    icon = { Icon(Icons.Outlined.History, contentDescription = "Receipts") },
                    label = { Text("Receipts") },
                    colors = navColors,
                )
                NavigationBarItem(
                    selected = state.activeTab == FlexrTab.SEEKER,
                    onClick = { onSelectTab(FlexrTab.SEEKER) },
                    icon = { Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = "Seeker") },
                    label = { Text("Seeker") },
                    colors = navColors,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (state.activeTab) {
                FlexrTab.CHECK -> CheckScreen(
                    state = state,
                    onPickScreenshot = onPickScreenshot,
                    onSelectSample = onSelectSample,
                    onSubmitText = onSubmitText,
                    onClearResult = onClearResult,
                    onStampMemo = onStampMemo,
                    onShareCard = onShareCard,
                )
                FlexrTab.RECEIPTS -> ReceiptsScreen(
                    receipts = state.receipts,
                    onOpenReceipt = onOpenReceipt,
                )
                FlexrTab.SEEKER -> SeekerScreen(
                    state = state,
                    onConnectWallet = onConnectWallet,
                    onVerifySgt = onVerifySgt,
                    onDisconnectWallet = onDisconnectWallet,
                    onSetCluster = onSetCluster,
                )
            }
        }
    }
}

@Composable
fun FlexrMark(size: Dp = 26.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val s = this.size.width / 100f
        val whitePath = Path().apply {
            moveTo(16f * s, 14f * s)
            lineTo(86f * s, 14f * s)
            lineTo(73f * s, 33f * s)
            lineTo(35f * s, 33f * s)
            lineTo(35f * s, 86f * s)
            lineTo(16f * s, 86f * s)
            close()
        }
        val mintPath = Path().apply {
            moveTo(47f * s, 48f * s)
            lineTo(79f * s, 48f * s)
            lineTo(66f * s, 67f * s)
            lineTo(47f * s, 67f * s)
            close()
        }
        drawPath(whitePath, color = FlexrColors.Ink)
        drawPath(mintPath, color = FlexrColors.Mint)
    }
}

@Composable
private fun FlexrTopBar(
    walletAddress: String?,
    skrDomain: String?,
    hasSgt: Boolean,
    onWalletTap: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(FlexrColors.Ground),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FlexrMark(size = 24.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "FLEXR",
                    fontFamily = SchibstedFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    letterSpacing = 0.6.sp,
                    color = FlexrColors.Ink,
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = FlexrColors.Surface,
                border = BorderStroke(1.dp, FlexrColors.Hairline),
                modifier = Modifier.clickable(onClick = onWalletTap),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (walletAddress != null) FlexrColors.MintBright else FlexrColors.InkMuted),
                    )
                    val label = when {
                        skrDomain != null -> skrDomain
                        walletAddress != null -> "${walletAddress.take(4)}..${walletAddress.takeLast(4)}"
                        else -> "Connect wallet"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (walletAddress != null) FlexrColors.Ink else FlexrColors.InkSecondary,
                    )
                    if (hasSgt) {
                        Text(
                            text = "SGT",
                            style = MaterialTheme.typography.labelMedium,
                            color = FlexrColors.MintBright,
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = FlexrColors.Hairline, thickness = 1.dp)
    }
}

@Composable
private fun CheckScreen(
    state: FlexrUiState,
    onPickScreenshot: () -> Unit,
    onSelectSample: (Int) -> Unit,
    onSubmitText: (String) -> Unit,
    onClearResult: () -> Unit,
    onStampMemo: () -> Unit,
    onShareCard: () -> Unit,
) {
    var manualQuery by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (state.statusNotice != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = FlexrColors.Surface,
                    border = BorderStroke(1.dp, FlexrColors.Hairline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (state.isScanningOcr || state.isVerifying || state.isWalletBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = FlexrColors.MintBright,
                            )
                        } else {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = FlexrColors.MintBright,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = state.statusNotice,
                            style = MaterialTheme.typography.bodyMedium,
                            color = FlexrColors.Ink,
                        )
                    }
                }
            }
        }

        if (state.errorBanner != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = FlexrColors.CoralTint,
                    border = BorderStroke(1.dp, FlexrColors.Coral),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = FlexrColors.Coral,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = state.errorBanner,
                            style = MaterialTheme.typography.bodyMedium,
                            color = FlexrColors.Ink,
                        )
                    }
                }
            }
        }

        if (state.activeResult != null) {
            item {
                VerdictResultCard(
                    state = state,
                    result = state.activeResult,
                    onClear = onClearResult,
                    onStampMemo = onStampMemo,
                    onShareCard = onShareCard,
                )
            }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Fact-check any crypto flex",
                        style = MaterialTheme.typography.headlineMedium,
                        color = FlexrColors.Ink,
                    )
                    Text(
                        text = "Share any screenshot or post from X, Telegram, or Discord to run on-device OCR against live CoinGecko Pro data.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FlexrColors.InkSecondary,
                    )
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = FlexrColors.Surface,
                    border = BorderStroke(1.dp, FlexrColors.Hairline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = onPickScreenshot,
                            enabled = !state.isScanningOcr && !state.isVerifying,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FlexrColors.Mint,
                                contentColor = FlexrColors.Ink,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                        ) {
                            Icon(
                                Icons.Outlined.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Pick screenshot", style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedTextField(
                            value = manualQuery,
                            onValueChange = { manualQuery = it },
                            placeholder = {
                                Text(
                                    "Paste Solana wallet, \$BONK +300%, or mint",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FlexrColors.InkMuted,
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = FlexrColors.MintBright,
                                unfocusedBorderColor = FlexrColors.Hairline,
                                focusedContainerColor = FlexrColors.Ground,
                                unfocusedContainerColor = FlexrColors.Ground,
                                focusedTextColor = FlexrColors.Ink,
                                unfocusedTextColor = FlexrColors.Ink,
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    onSubmitText(manualQuery)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (manualQuery.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onSubmitText(manualQuery) },
                                enabled = !state.isVerifying,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, FlexrColors.Hairline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                            ) {
                                Text("Check claim", color = FlexrColors.Ink)
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Test screenshots (live ML Kit OCR)",
                        style = MaterialTheme.typography.titleMedium,
                        color = FlexrColors.Ink,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SampleScreenshotTile(
                            title = "Wallet PnL Flex",
                            subtitle = "+\$5B claim vs live PnL",
                            drawableRes = R.drawable.sample_wallet_flex,
                            onClick = { onSelectSample(R.drawable.sample_wallet_flex) },
                        )
                        SampleScreenshotTile(
                            title = "\$BONK +300% Call",
                            subtitle = "Target \$0.000060 check",
                            drawableRes = R.drawable.sample_bonk_shill,
                            onClick = { onSelectSample(R.drawable.sample_bonk_shill) },
                        )
                        SampleScreenshotTile(
                            title = "\$JUP Pool Depth",
                            subtitle = "Live DEX liquidity audit",
                            drawableRes = R.drawable.sample_jup_call,
                            onClick = { onSelectSample(R.drawable.sample_jup_call) },
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Tip: Open X, Telegram, or Photos and tap Share -> FLEXR to verify screenshots without switching apps. Data via CoinGecko API.",
                    style = MaterialTheme.typography.bodySmall,
                    color = FlexrColors.InkMuted,
                )
            }
        }
    }
}

@Composable
private fun SampleScreenshotTile(
    title: String,
    subtitle: String,
    drawableRes: Int,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = FlexrColors.Surface,
        border = BorderStroke(1.dp, FlexrColors.Hairline),
        modifier = Modifier
            .width(204.dp)
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, FlexrColors.Hairline, RoundedCornerShape(10.dp)),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = FlexrColors.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = FlexrColors.InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun VerdictResultCard(
    state: FlexrUiState,
    result: FlexVerificationResult,
    onClear: () -> Unit,
    onStampMemo: () -> Unit,
    onShareCard: () -> Unit,
) {
    val context = LocalContext.current
    val (verdictColor, verdictBg) = when (result.verdict) {
        FlexVerdict.VERIFIED_FLEX -> FlexrColors.MintBright to FlexrColors.MintTint
        FlexVerdict.LARP -> FlexrColors.Coral to FlexrColors.CoralTint
        FlexVerdict.OVERSTATED, FlexVerdict.THIN_LIQUIDITY -> FlexrColors.Amber to FlexrColors.AmberTint
        FlexVerdict.UNVERIFIED_CLAIM -> FlexrColors.InkSecondary to FlexrColors.SurfaceNested
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Hero Verdict Banner (The One Bright Moment)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = FlexrColors.Surface,
            border = BorderStroke(1.dp, FlexrColors.Hairline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = verdictBg,
                        border = BorderStroke(1.dp, verdictColor),
                    ) {
                        Text(
                            text = result.verdict.label,
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = verdictColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                    IconButton(onClick = onClear, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "New check",
                            tint = FlexrColors.InkSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = result.subjectLabel,
                        style = MaterialTheme.typography.headlineMedium,
                        color = FlexrColors.Ink,
                    )
                    Text(
                        text = result.verdictHeadline,
                        style = MaterialTheme.typography.bodyLarge,
                        color = FlexrColors.InkSecondary,
                    )
                }

                if (state.sourceBitmap != null) {
                    Image(
                        bitmap = state.sourceBitmap.asImageBitmap(),
                        contentDescription = "Scanned screenshot",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, FlexrColors.Hairline, RoundedCornerShape(10.dp)),
                    )
                }

                if (result.claimedSummary != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = FlexrColors.Ground,
                        border = BorderStroke(1.dp, FlexrColors.Hairline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Extracted claim",
                                style = MaterialTheme.typography.bodySmall,
                                color = FlexrColors.InkMuted,
                            )
                            Text(
                                text = result.claimedSummary,
                                style = MaterialTheme.typography.labelMedium,
                                color = FlexrColors.Ink,
                            )
                        }
                    }
                }

                // Live CoinGecko Telemetry Grid (2x2)
                if (result.kind == VerificationKind.WALLET) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricTile(
                            label = "Live balance",
                            value = result.liveBalanceUsd?.let { FlexrApiClient.formatShortUsd(it) } ?: "--",
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = "Realized PnL",
                            value = result.realizedPnlUsd?.let { FlexrApiClient.formatShortUsd(it) } ?: "--",
                            valueColor = if ((result.realizedPnlUsd ?: 0.0) >= 0) FlexrColors.MintBright else FlexrColors.Coral,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricTile(
                            label = "Unrealized PnL",
                            value = result.unrealizedPnlUsd?.let { FlexrApiClient.formatShortUsd(it) } ?: "--",
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = "Recent flow",
                            value = "${result.recentBuys ?: 0}B / ${result.recentSells ?: 0}S",
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricTile(
                            label = "CoinGecko spot",
                            value = result.livePriceUsd?.let { FlexrApiClient.formatShortUsd(it) } ?: "--",
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = "24h move",
                            value = result.change24hPct?.let {
                                "${if (it >= 0) "+" else ""}${"%.1f".format(it)}%"
                            } ?: "--",
                            valueColor = if ((result.change24hPct ?: 0.0) >= 0) FlexrColors.MintBright else FlexrColors.Coral,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricTile(
                            label = "DEX pool TVL",
                            value = result.poolTvlUsd?.let { FlexrApiClient.formatShortUsd(it) } ?: "--",
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = "Top-10 supply",
                            value = result.top10HolderPct?.let { "${"%.1f".format(it)}%" } ?: "--",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Evidence breakdown
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    result.verdictReasons.forEach { reason ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 7.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(verdictColor),
                            )
                            Text(
                                text = reason,
                                style = MaterialTheme.typography.bodyMedium,
                                color = FlexrColors.Ink,
                            )
                        }
                    }
                }

                if (result.insightTitle != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = FlexrColors.Ground,
                        border = BorderStroke(1.dp, FlexrColors.Hairline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "CoinGecko live insight",
                                style = MaterialTheme.typography.bodySmall,
                                color = FlexrColors.InkMuted,
                            )
                            Text(
                                text = result.insightTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = FlexrColors.Ink,
                            )
                        }
                    }
                }

                // Action Row: Stamp Solana Memo + Share 9:16 Card
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onStampMemo,
                        enabled = !state.isWalletBusy,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FlexrColors.Mint,
                            contentColor = FlexrColors.Ink,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Verified,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (result.memoTxSignature != null) "Re-stamp" else "Stamp Memo",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    OutlinedButton(
                        onClick = onShareCard,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, FlexrColors.Hairline),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Share,
                            contentDescription = null,
                            tint = FlexrColors.Ink,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share 9:16", color = FlexrColors.Ink, style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (result.memoTxSignature != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = FlexrColors.MintTint,
                        border = BorderStroke(1.dp, FlexrColors.Mint),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val clusterParam = if (result.memoCluster == "mainnet") "" else "?cluster=devnet"
                                val url = "https://explorer.solana.com/tx/${result.memoTxSignature}$clusterParam"
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "Solana Memo receipt confirmed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FlexrColors.MintBright,
                                )
                                Text(
                                    text = "${result.memoTxSignature.take(14)}...${result.memoTxSignature.takeLast(8)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FlexrColors.Ink,
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = "View on Solana Explorer",
                                tint = FlexrColors.MintBright,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Text(
                    text = "${result.attribution} | Memo payload: ${result.memoPayload}",
                    style = MaterialTheme.typography.bodySmall,
                    color = FlexrColors.InkMuted,
                )
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    valueColor: Color = FlexrColors.Ink,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = FlexrColors.Ground,
        border = BorderStroke(1.dp, FlexrColors.Hairline),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = FlexrColors.InkMuted,
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Medium,
                fontSize = 17.sp,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ReceiptsScreen(
    receipts: List<FlexVerificationResult>,
    onOpenReceipt: (FlexVerificationResult) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Verified receipts",
                style = MaterialTheme.typography.headlineMedium,
                color = FlexrColors.Ink,
            )
        }
        if (receipts.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = FlexrColors.Surface,
                    border = BorderStroke(1.dp, FlexrColors.Hairline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No receipts saved yet. Share any crypto screenshot or tap a sample on the Check tab.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FlexrColors.InkSecondary,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        } else {
            items(receipts, key = { it.memoPayload }) { item ->
                val badgeColor = when (item.verdict) {
                    FlexVerdict.VERIFIED_FLEX -> FlexrColors.MintBright
                    FlexVerdict.LARP -> FlexrColors.Coral
                    else -> FlexrColors.Amber
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = FlexrColors.Surface,
                    border = BorderStroke(1.dp, FlexrColors.Hairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenReceipt(item) },
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = item.subjectLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = FlexrColors.Ink,
                            )
                            Text(
                                text = item.verdict.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = badgeColor,
                            )
                        }
                        Text(
                            text = item.verdictHeadline,
                            style = MaterialTheme.typography.bodySmall,
                            color = FlexrColors.InkSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (item.memoTxSignature != null) {
                            Text(
                                text = "On-chain tx: ${item.memoTxSignature.take(12)}...${item.memoTxSignature.takeLast(6)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = FlexrColors.MintBright,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeekerScreen(
    state: FlexrUiState,
    onConnectWallet: () -> Unit,
    onVerifySgt: () -> Unit,
    onDisconnectWallet: () -> Unit,
    onSetCluster: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Seeker wallet and identity",
                    style = MaterialTheme.typography.headlineMedium,
                    color = FlexrColors.Ink,
                )
                Text(
                    text = "Connect via Mobile Wallet Adapter / Seeker Connect to resolve your .skr name, verify Seeker Genesis Token ownership, and stamp on-chain Memo receipts.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FlexrColors.InkSecondary,
                )
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = FlexrColors.Surface,
                border = BorderStroke(1.dp, FlexrColors.Hairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (state.walletAddress == null) {
                        SeekerConnectButton(
                            onClick = onConnectWallet,
                            enabled = !state.isWalletBusy,
                            variant = SeekerConnectButtonVariant.CONNECT,
                            darkTheme = true,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Connected wallet",
                                style = MaterialTheme.typography.bodySmall,
                                color = FlexrColors.InkMuted,
                            )
                            if (state.skrDomain != null) {
                                Text(
                                    text = state.skrDomain,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = FlexrColors.MintBright,
                                )
                            }
                            Text(
                                text = state.walletAddress,
                                style = MaterialTheme.typography.labelMedium,
                                color = FlexrColors.Ink,
                            )
                        }

                        HorizontalDivider(color = FlexrColors.Hairline)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Seeker Genesis Token (SGT)",
                                style = MaterialTheme.typography.titleMedium,
                                color = FlexrColors.Ink,
                            )
                            val sgtLabel = when {
                                state.sgtStatus == null -> "Verify with Sign-In With Solana to badge receipts with your Seeker SGT."
                                state.sgtStatus.hasSeekerGenesisToken ->
                                    "Verified Seeker owner (${state.sgtStatus.sgtMints.size} mainnet SGT mint)."
                                else -> "SIWS verified. No mainnet Seeker Genesis Token found on this wallet."
                            }
                            Text(
                                text = sgtLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (state.sgtStatus?.hasSeekerGenesisToken == true) {
                                    FlexrColors.MintBright
                                } else {
                                    FlexrColors.InkSecondary
                                },
                            )
                            Button(
                                onClick = onVerifySgt,
                                enabled = !state.isWalletBusy,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = FlexrColors.Mint,
                                    contentColor = FlexrColors.Ink,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                            ) {
                                Text("Verify Seeker SGT (SIWS)", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        OutlinedButton(
                            onClick = onDisconnectWallet,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, FlexrColors.Hairline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Disconnect", color = FlexrColors.InkSecondary)
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = FlexrColors.Surface,
                border = BorderStroke(1.dp, FlexrColors.Hairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Memo stamping cluster",
                        style = MaterialTheme.typography.titleMedium,
                        color = FlexrColors.Ink,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("devnet", "mainnet").forEach { net ->
                            val selected = state.cluster == net
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) FlexrColors.MintTint else FlexrColors.Ground,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) FlexrColors.MintBright else FlexrColors.Hairline,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSetCluster(net) },
                            ) {
                                Text(
                                    text = if (net == "devnet") "Devnet (free)" else "Mainnet",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) FlexrColors.MintBright else FlexrColors.InkSecondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "Note: .skr domain lookups and Seeker Genesis Token checks always verify against Solana Mainnet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FlexrColors.InkMuted,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun FlexrHomePreview() {
    FlexrTheme {
        FlexrAppScaffold(
            state = FlexrUiState(
                walletAddress = "4GQeEya6ZTwvXre4Br6ZfDyfe2WQMkcDz2QbkJZazVqS",
                skrDomain = "kakarot.skr",
            ),
            onSelectTab = {},
            onPickScreenshot = {},
            onSelectSample = {},
            onSubmitText = {},
            onClearResult = {},
            onStampMemo = {},
            onShareCard = {},
            onOpenReceipt = {},
            onConnectWallet = {},
            onVerifySgt = {},
            onDisconnectWallet = {},
            onSetCluster = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun FlexrVerdictLarpPreview() {
    FlexrTheme {
        FlexrAppScaffold(
            state = FlexrUiState(
                walletAddress = "4GQeEya6ZTwvXre4Br6ZfDyfe2WQMkcDz2QbkJZazVqS",
                skrDomain = "kakarot.skr",
                activeResult = FlexVerificationResult(
                    kind = VerificationKind.WALLET,
                    subjectLabel = "4GQeEy...zVqS",
                    subjectSubtitle = "Solana Wallet PnL Audit",
                    addressOrMint = "4GQeEya6ZTwvXre4Br6ZfDyfe2WQMkcDz2QbkJZazVqS",
                    verdict = FlexVerdict.LARP,
                    verdictHeadline = "Wallet PnL flex contradicted by live CoinGecko data",
                    verdictReasons = listOf(
                        "Claimed +\$5.00B PnL is far above live CoinGecko on-chain PnL (\$1.29B)",
                        "Claimed \$12.50M portfolio vs live Solana balance of \$3.67M",
                    ),
                    liveBalanceUsd = 3_667_911.24,
                    realizedPnlUsd = 1_294_890_964.46,
                    unrealizedPnlUsd = -254_300_000.0,
                    totalPnlUsd = 1_040_590_964.46,
                    totalTokens = 987,
                    recentBuys = 12,
                    recentSells = 18,
                    claimedSummary = "Claimed PnL +\$5.00B / Bal \$12.50M",
                    memoPayload = "FLEXR|v1|LARP|4GQeEy..zVqS|BAL:\$3.67M|d7f89f9c16b4",
                    checkedAtIso = "2026-12-06T10:20:00Z",
                    topHoldings = listOf(
                        WalletHoldingItem("AVGOx", "XsgS", 197_200.0, 424.0, -2.1)
                    ),
                    provenance = listOf(
                        ProvenanceEntry("/onchain/wallets/4GQe.../pnl", 200, 412, "Wallet PnL")
                    ),
                ),
            ),
            onSelectTab = {},
            onPickScreenshot = {},
            onSelectSample = {},
            onSubmitText = {},
            onClearResult = {},
            onStampMemo = {},
            onShareCard = {},
            onOpenReceipt = {},
            onConnectWallet = {},
            onVerifySgt = {},
            onDisconnectWallet = {},
            onSetCluster = {},
        )
    }
}
