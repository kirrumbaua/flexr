import { getSolanaEpochSlot } from "@/lib/solana";

export const dynamic = "force-dynamic";

export default async function HomePage() {
  const epoch = await getSolanaEpochSlot("mainnet");

  return (
    <main
      style={{
        minHeight: "100vh",
        maxWidth: 760,
        margin: "0 auto",
        padding: "48px 24px 64px",
        display: "flex",
        flexDirection: "column",
        gap: 32,
      }}
    >
      <header style={{ display: "flex", alignItems: "center", justifyContent: "space-between" }}>
        <div style={{ display: "flex", alignItems: "center", gap: 14 }}>
          <svg width="34" height="34" viewBox="0 0 100 100" fill="none" aria-label="FLEXR mark">
            <rect x="16" y="14" width="19" height="72" fill="#f2f3f5" />
            <polygon points="35,14 86,14 73,33 35,33" fill="#f2f3f5" />
            <polygon points="47,48 79,48 66,67 47,67" fill="#0d946c" />
          </svg>
          <span
            style={{
              fontSize: 22,
              fontWeight: 700,
              letterSpacing: "0.02em",
            }}
          >
            FLEXR
          </span>
        </div>
        <span
          className="mono"
          style={{
            fontSize: 13,
            color: "#969aa1",
            border: "1px solid #26292e",
            background: "#16191e",
            padding: "6px 12px",
            borderRadius: 8,
          }}
        >
          {epoch ? `Mainnet slot ${epoch.slot.toLocaleString()}` : "Solana Mainnet RPC"}
        </span>
      </header>

      <section style={{ display: "flex", flexDirection: "column", gap: 12 }}>
        <h1 style={{ fontSize: 34, fontWeight: 600, lineHeight: 1.18, letterSpacing: "-0.02em" }}>
          Server-side verification proxy for the FLEXR native Android app
        </h1>
        <p style={{ fontSize: 16, lineHeight: 1.55, color: "#9ea3ab" }}>
          Keeps CoinGecko Pro and Solana Mainnet RPC credentials off the APK while serving live
          token liquidity checks, wallet PnL flex verification, SIWS Seeker Genesis Token (SGT)
          checks, and .skr domain resolution.
        </p>
      </section>

      <section
        style={{
          background: "#16191e",
          border: "1px solid #26292e",
          borderRadius: 14,
          padding: 20,
          display: "flex",
          flexDirection: "column",
          gap: 12,
        }}
      >
        <div style={{ fontSize: 15, fontWeight: 600 }}>Live proxy endpoints</div>
        {[
          { method: "GET", path: "/api/health", desc: "CoinGecko Pro tier and Solana slot status" },
          {
            method: "GET",
            path: "/api/verify/token?query=BONK&claimedPct=300",
            desc: "Token price, DEX pool TVL, top-10 concentration, 7d holders, and insights",
          },
          {
            method: "GET",
            path: "/api/verify/wallet?address=4GQeEya6ZTwvXre4Br6ZfDyfe2WQMkcDz2QbkJZazVqS&claimedPnl=250000",
            desc: "Wallet realized PnL, live balances, .skr domain, and LARP verdict",
          },
          { method: "POST", path: "/api/siws/nonce", desc: "Server-issued single-use SIWS payload" },
          {
            method: "POST",
            path: "/api/siws/verify",
            desc: "Ed25519 SIWS signature check + mainnet Seeker Genesis Token (SGT) verification",
          },
          { method: "POST", path: "/api/resolve-address", desc: "Reverse .skr domain resolution" },
          { method: "GET", path: "/api/blockhash?cluster=devnet", desc: "Fresh Solana blockhash for Memo stamping" },
        ].map((r) => (
          <div
            key={r.path}
            style={{
              display: "flex",
              flexDirection: "column",
              gap: 4,
              paddingTop: 10,
              borderTop: "1px solid #22262c",
            }}
          >
            <div style={{ display: "flex", alignItems: "center", gap: 10, flexWrap: "wrap" }}>
              <span
                className="mono"
                style={{
                  fontSize: 12,
                  color: "#2cb386",
                  background: "rgba(13, 148, 108, 0.14)",
                  padding: "2px 7px",
                  borderRadius: 5,
                }}
              >
                {r.method}
              </span>
              <code style={{ fontSize: 13, color: "#f2f3f5", wordBreak: "break-all" }}>
                {r.path}
              </code>
            </div>
            <span style={{ fontSize: 13, color: "#8e939c" }}>{r.desc}</span>
          </div>
        ))}
      </section>

      <footer
        style={{
          display: "flex",
          justifyContent: "space-between",
          flexWrap: "wrap",
          gap: 12,
          fontSize: 13,
          color: "#7f858f",
          borderTop: "1px solid #1e2228",
          paddingTop: 20,
        }}
      >
        <span>Built by kakarot.sh (@0xkakarotsh)</span>
        <span>Data via CoinGecko API and Solana Mainnet RPC</span>
      </footer>
    </main>
  );
}
