# FLEXR

Native Android Share-Sheet Screenshot & Crypto-Call Fact-Checker for Solana Seeker (Kotlin + Jetpack Compose + ML Kit OCR + CoinGecko Pro + Mobile Wallet Adapter / Seeker Connect + `.skr` + Seeker Genesis Token).

Data via CoinGecko API and Solana Mainnet RPC.

## Why FLEXR Is Phone-Only

1. **Android Share Sheet Native Target (`ACTION_SEND` `image/*` & `text/plain`):** Tap **Share -> FLEXR** on any PnL flex screenshot, chart, or tweet directly inside X, Telegram, Discord, TikTok, or Photos (plus gallery picker and 3 built-in real sample screenshots for instant 1-tap desk testing).
2. **On-Device ML Kit OCR (`<300ms`):** Extracts Solana wallet addresses (32-44 char base58), claimed PnL/portfolio amounts, token cashtags (`$BONK`, `$JUP`, `$WIF`, `$SOL`), mint addresses, and target prices/multipliers locally on the phone.
3. **Zero API Keys in the APK (`proxy/`):** All CoinGecko Pro calls and Solana Mainnet RPC calls run strictly through the tiny Vercel backend proxy (`proxy/`). Neither `COINGECKO_API_KEY` nor any RPC credential is ever bundled in the Android APK.
4. **Live CoinGecko Pro Verification:**
   - **Wallet Flex / LARP Check:** Queries `/onchain/wallets/{addr}/pnl?networks=solana`, `/balances?networks=solana`, and `/trades` plus `.skr` reverse resolution to compare claimed PnL/balance against live on-chain reality.
   - **Token Call Check:** Queries live spot/24h/7d price, DEX pool TVL & 24h buy/sell pressure (`/pools`), top-10 holder concentration (`/top_holders`), 7-day holder velocity (`/holders_chart?days=7`), and `/insights`.
5. **Tactile Android Haptics + Solana Memo Receipt + Seeker Identity:** Fires distinct Android waveform haptics (`VERIFIED FLEX` vs `LARP ALERT`), connects via Mobile Wallet Adapter / Seeker Connect (`com.solanamobile:seeker-connect`), resolves `.skr` domains (`@solana-mobile/skr-domain`), verifies **Seeker Genesis Token (`SGT`)** ownership server-side via SIWS (`@solana-mobile/skr-genesis-token`), stamps a deterministic Solana Memo receipt on-chain, and shares a native **9:16 FLEXR Verified Reply Card** right back to X or Telegram.

## Repository Layout

- `android/`: Native Kotlin + Jetpack Compose Android app (`sh.kakarot.flexr`), scaffolded from `npx solana-mobile@latest create --template kotlin-compose-minimal`.
- `proxy/`: Zero-key-leak Next.js Vercel proxy serving CoinGecko Pro, SIWS + SGT verification, `.skr` resolution, and Solana blockhash endpoints.

## Running Locally

### 1. Backend Proxy (`proxy/`)

```bash
cd proxy
npm install
cp .env.example .env.local
# Add COINGECKO_API_KEY=CG-... inside proxy/.env.local
npm test
npm run dev
```

### 2. Native Android App (`android/`)

```bash
cd android
./gradlew testDebugUnitTest
./gradlew assembleRelease -PFLEXR_PROXY_URL=https://your-proxy.vercel.app
```

Built by `kakarot.sh` (`@0xkakarotsh`). Data via CoinGecko API and Solana Mainnet RPC.
