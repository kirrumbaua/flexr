import { describe, expect, it } from "vitest";
import {
  buildMemoPayload,
  evaluateTokenClaim,
  evaluateWalletFlex,
  isValidSolanaAddress,
} from "../src/lib/verdict";

describe("FLEXR deterministic verdict engine", () => {
  it("validates Solana base58 addresses strictly", () => {
    expect(isValidSolanaAddress("4GQeEya6ZTwvXre4Br6ZfDyfe2WQMkcDz2QbkJZazVqS")).toBe(true);
    expect(isValidSolanaAddress("not-a-solana-wallet")).toBe(false);
    expect(isValidSolanaAddress("0OIlInvalidChars1111111111111111111111111")).toBe(false);
  });

  it("flags extreme overstated token price targets as LARP", () => {
    const res = evaluateTokenClaim(
      {
        symbol: "BONK",
        livePriceUsd: 0.000018,
        change24hPct: -3.2,
        change7dPct: -8.5,
        poolTvlUsd: 8_400_000,
        top10HolderPct: 24.5,
        holders7dDeltaPct: 1.4,
      },
      { claimedPriceUsd: 0.00006, claimedGainPct: 250 }
    );
    expect(res.verdict).toBe("LARP");
    expect(res.variancePct).toBeGreaterThan(200);
  });

  it("flags thin Solana DEX liquidity even when price matches", () => {
    const res = evaluateTokenClaim(
      {
        symbol: "MICRO",
        livePriceUsd: 0.02,
        change24hPct: 4.1,
        change7dPct: 6.0,
        poolTvlUsd: 42_000,
        top10HolderPct: 38.0,
        holders7dDeltaPct: 0.2,
      },
      { claimedPriceUsd: 0.021 }
    );
    expect(res.verdict).toBe("THIN_LIQUIDITY");
  });

  it("verifies grounded token calls matching CoinGecko spot and depth", () => {
    const res = evaluateTokenClaim(
      {
        symbol: "JUP",
        livePriceUsd: 0.88,
        change24hPct: 6.4,
        change7dPct: 14.2,
        poolTvlUsd: 24_000_000,
        top10HolderPct: 31.2,
        holders7dDeltaPct: 2.1,
      },
      { claimedPriceUsd: 0.89 }
    );
    expect(res.verdict).toBe("VERIFIED_FLEX");
  });

  it("catches wallet PnL LARP when live CoinGecko PnL is negative or tiny", () => {
    const res = evaluateWalletFlex(
      {
        address: "8sLbNZoA1cfnvMJLPfp98ZLAnFSYCFApfJKMbiXNLwxj",
        liveBalanceUsd: 1_540,
        realizedPnlUsd: -4_200,
        unrealizedPnlUsd: -800,
        totalPnlUsd: -5_000,
      },
      { claimedPnlUsd: 250_000 }
    );
    expect(res.verdict).toBe("LARP");
    expect(res.variancePct).toBe(-100);
  });

  it("verifies real whale flexes confirmed by live CoinGecko wallet PnL", () => {
    const res = evaluateWalletFlex(
      {
        address: "4GQeEya6ZTwvXre4Br6ZfDyfe2WQMkcDz2QbkJZazVqS",
        liveBalanceUsd: 3_620_000,
        realizedPnlUsd: 12_400_000,
        unrealizedPnlUsd: 400_000,
        totalPnlUsd: 12_800_000,
      },
      { claimedPnlUsd: 10_000_000, claimedBalanceUsd: 3_500_000 }
    );
    expect(res.verdict).toBe("VERIFIED_FLEX");
  });

  it("builds compact deterministic FLEXR memo payloads with SHA-256 hash", () => {
    const m1 = buildMemoPayload({
      kind: "wallet",
      subject: "4GQeEya6ZTwvXre4Br6ZfDyfe2WQMkcDz2QbkJZazVqS",
      verdict: "VERIFIED_FLEX",
      liveMetric: "BAL:$3.62M",
      checkedAtIso: "2026-12-06T10:00:00.000Z",
    });
    expect(m1.startsWith("FLEXR|v1|VERIFIED_FLEX|4GQeEy..zVqS|BAL:$3.62M|")).toBe(true);
    expect(m1.length).toBeLessThan(120);
  });
});
