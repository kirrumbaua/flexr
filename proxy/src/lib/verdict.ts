import crypto from "node:crypto";
import type { FlexVerdict, TokenClaimInput, WalletClaimInput } from "./types";

const BASE58_RE = /^[1-9A-HJ-NP-Za-km-z]{32,44}$/;

export function isValidSolanaAddress(value: string): boolean {
  return BASE58_RE.test(value.trim());
}

export function formatCompactUsd(value: number): string {
  const abs = Math.abs(value);
  const sign = value < 0 ? "-" : "";
  if (abs >= 1_000_000_000) return `${sign}$${(abs / 1_000_000_000).toFixed(2)}B`;
  if (abs >= 1_000_000) return `${sign}$${(abs / 1_000_000).toFixed(2)}M`;
  if (abs >= 1_000) return `${sign}$${(abs / 1_000).toFixed(1)}K`;
  if (abs >= 1) return `${sign}$${abs.toFixed(2)}`;
  if (abs >= 0.01) return `${sign}$${abs.toFixed(4)}`;
  if (abs === 0) return "$0.00";
  return `${sign}$${abs.toPrecision(3)}`;
}

export function buildMemoPayload(params: {
  kind: "token" | "wallet";
  subject: string;
  verdict: FlexVerdict;
  liveMetric: string;
  checkedAtIso: string;
}): string {
  const raw = `${params.kind}|${params.subject}|${params.verdict}|${params.liveMetric}|${params.checkedAtIso}`;
  const hash = crypto.createHash("sha256").update(raw).digest("hex").slice(0, 12);
  const shortSubject =
    params.subject.length > 16
      ? `${params.subject.slice(0, 6)}..${params.subject.slice(-4)}`
      : params.subject;
  return `FLEXR|v1|${params.verdict}|${shortSubject}|${params.liveMetric}|${hash}`;
}

export interface TokenEvaluationMetrics {
  symbol: string;
  livePriceUsd: number;
  change24hPct: number | null;
  change7dPct: number | null;
  poolTvlUsd: number | null;
  top10HolderPct: number | null;
  holders7dDeltaPct: number | null;
}

export function evaluateTokenClaim(
  metrics: TokenEvaluationMetrics,
  claim: TokenClaimInput
): {
  verdict: FlexVerdict;
  headline: string;
  reasons: string[];
  variancePct: number | null;
} {
  const reasons: string[] = [];
  let variancePct: number | null = null;
  let scoreLarp = 0;
  let scoreOverstated = 0;

  if (claim.claimedPriceUsd != null && claim.claimedPriceUsd > 0 && metrics.livePriceUsd > 0) {
    const gap = ((claim.claimedPriceUsd - metrics.livePriceUsd) / metrics.livePriceUsd) * 100;
    variancePct = Number(gap.toFixed(1));
    if (gap > 100) {
      scoreLarp += 2;
      reasons.push(
        `Claimed price ${formatCompactUsd(claim.claimedPriceUsd)} is ${gap.toFixed(0)}% above live CoinGecko spot (${formatCompactUsd(metrics.livePriceUsd)})`
      );
    } else if (gap > 20) {
      scoreOverstated += 1;
      reasons.push(
        `Claimed price ${formatCompactUsd(claim.claimedPriceUsd)} sits ${gap.toFixed(1)}% above live spot (${formatCompactUsd(metrics.livePriceUsd)})`
      );
    } else if (Math.abs(gap) <= 15) {
      reasons.push(
        `Claimed price ${formatCompactUsd(claim.claimedPriceUsd)} matches live CoinGecko spot (${formatCompactUsd(metrics.livePriceUsd)}) within ${Math.abs(gap).toFixed(1)}%`
      );
    } else {
      reasons.push(
        `Live CoinGecko spot (${formatCompactUsd(metrics.livePriceUsd)}) is ${Math.abs(gap).toFixed(1)}% higher than the screenshot price`
      );
    }
  }

  if (claim.claimedGainPct != null && claim.claimedGainPct > 0) {
    const refChange = metrics.change7dPct ?? metrics.change24hPct;
    if (refChange != null) {
      if (claim.claimedGainPct >= 100 && refChange < 15) {
        scoreLarp += 2;
        reasons.push(
          `Screenshot flexes +${claim.claimedGainPct.toFixed(0)}% gain, while live CoinGecko price action is ${refChange >= 0 ? "+" : ""}${refChange.toFixed(1)}%`
        );
      } else if (claim.claimedGainPct > Math.max(25, refChange * 2.5)) {
        scoreOverstated += 1;
        reasons.push(
          `Claimed +${claim.claimedGainPct.toFixed(0)}% gain exceeds live CoinGecko move (${refChange >= 0 ? "+" : ""}${refChange.toFixed(1)}%)`
        );
      } else {
        reasons.push(
          `Live CoinGecko trend (${refChange >= 0 ? "+" : ""}${refChange.toFixed(1)}%) supports the stated direction`
        );
      }
    }
  }

  if (claim.claimedMultiplier != null && claim.claimedMultiplier >= 2) {
    const requiredPct = (claim.claimedMultiplier - 1) * 100;
    const refChange = metrics.change7dPct ?? metrics.change24hPct ?? 0;
    if (refChange < requiredPct * 0.25) {
      scoreLarp += 1;
      reasons.push(
        `Post calls for ${claim.claimedMultiplier}x (+${requiredPct.toFixed(0)}%) while recent CoinGecko action is ${refChange >= 0 ? "+" : ""}${refChange.toFixed(1)}%`
      );
    }
  }

  const thinLiquidity = metrics.poolTvlUsd != null && metrics.poolTvlUsd < 100_000;
  if (thinLiquidity && metrics.poolTvlUsd != null) {
    reasons.push(
      `Thin Solana DEX pool liquidity: only ${formatCompactUsd(metrics.poolTvlUsd)} total reserve`
    );
  } else if (metrics.poolTvlUsd != null) {
    reasons.push(`Solana DEX pool liquidity verified at ${formatCompactUsd(metrics.poolTvlUsd)}`);
  }

  if (metrics.top10HolderPct != null && metrics.top10HolderPct >= 55) {
    scoreOverstated += 1;
    reasons.push(
      `High concentration risk: top 10 holders control ${metrics.top10HolderPct.toFixed(1)}% of supply`
    );
  } else if (metrics.top10HolderPct != null) {
    reasons.push(`Top 10 holder concentration is ${metrics.top10HolderPct.toFixed(1)}%`);
  }

  if (metrics.holders7dDeltaPct != null && metrics.holders7dDeltaPct <= -5) {
    scoreOverstated += 1;
    reasons.push(
      `7-day holder base contracted ${metrics.holders7dDeltaPct.toFixed(1)}% on CoinGecko`
    );
  }

  const hasClaim =
    claim.claimedPriceUsd != null ||
    claim.claimedGainPct != null ||
    claim.claimedMultiplier != null;

  if (scoreLarp >= 2) {
    return {
      verdict: "LARP",
      headline: `${metrics.symbol} claim does not match live CoinGecko data`,
      reasons,
      variancePct,
    };
  }
  if (thinLiquidity) {
    return {
      verdict: "THIN_LIQUIDITY",
      headline: `${metrics.symbol} sits on thin Solana DEX liquidity`,
      reasons,
      variancePct,
    };
  }
  if (scoreLarp >= 1 || scoreOverstated >= 1) {
    return {
      verdict: "OVERSTATED",
      headline: `${metrics.symbol} call carries overstated target or supply risk`,
      reasons,
      variancePct,
    };
  }
  if (hasClaim) {
    return {
      verdict: "VERIFIED_FLEX",
      headline: `${metrics.symbol} call lines up with live CoinGecko data`,
      reasons,
      variancePct,
    };
  }
  return {
    verdict: "VERIFIED_FLEX",
    headline: `${metrics.symbol} live CoinGecko market and liquidity snapshot`,
    reasons,
    variancePct,
  };
}

export interface WalletEvaluationMetrics {
  address: string;
  liveBalanceUsd: number;
  realizedPnlUsd: number;
  unrealizedPnlUsd: number;
  totalPnlUsd: number;
}

export function evaluateWalletFlex(
  metrics: WalletEvaluationMetrics,
  claim: WalletClaimInput
): {
  verdict: FlexVerdict;
  headline: string;
  reasons: string[];
  variancePct: number | null;
} {
  const reasons: string[] = [];
  let variancePct: number | null = null;
  let larpFlags = 0;
  let overstatedFlags = 0;

  if (claim.claimedPnlUsd != null && claim.claimedPnlUsd > 0) {
    const bestLivePnl = Math.max(metrics.realizedPnlUsd, metrics.totalPnlUsd);
    if (bestLivePnl <= 0) {
      larpFlags += 2;
      variancePct = -100;
      reasons.push(
        `Screenshot flexes +${formatCompactUsd(claim.claimedPnlUsd)} PnL, but live CoinGecko wallet PnL is ${formatCompactUsd(metrics.totalPnlUsd)} (realized ${formatCompactUsd(metrics.realizedPnlUsd)})`
      );
    } else {
      const ratio = bestLivePnl / claim.claimedPnlUsd;
      variancePct = Number(((ratio - 1) * 100).toFixed(1));
      if (ratio < 0.35) {
        larpFlags += 2;
        reasons.push(
          `Claimed +${formatCompactUsd(claim.claimedPnlUsd)} PnL is far above live CoinGecko on-chain PnL (${formatCompactUsd(bestLivePnl)})`
        );
      } else if (ratio < 0.8) {
        overstatedFlags += 1;
        reasons.push(
          `Claimed +${formatCompactUsd(claim.claimedPnlUsd)} PnL is overstated vs live CoinGecko PnL (${formatCompactUsd(bestLivePnl)})`
        );
      } else {
        reasons.push(
          `Live CoinGecko wallet PnL (${formatCompactUsd(bestLivePnl)}) confirms the +${formatCompactUsd(claim.claimedPnlUsd)} flex`
        );
      }
    }
  }

  if (claim.claimedBalanceUsd != null && claim.claimedBalanceUsd > 0) {
    const ratio = metrics.liveBalanceUsd / claim.claimedBalanceUsd;
    if (variancePct == null) {
      variancePct = Number(((ratio - 1) * 100).toFixed(1));
    }
    if (ratio < 0.35) {
      larpFlags += 2;
      reasons.push(
        `Claimed ${formatCompactUsd(claim.claimedBalanceUsd)} portfolio vs live Solana balance of ${formatCompactUsd(metrics.liveBalanceUsd)}`
      );
    } else if (ratio < 0.8) {
      overstatedFlags += 1;
      reasons.push(
        `Live Solana balance (${formatCompactUsd(metrics.liveBalanceUsd)}) trails the claimed ${formatCompactUsd(claim.claimedBalanceUsd)} screenshot`
      );
    } else {
      reasons.push(
        `Live Solana balance (${formatCompactUsd(metrics.liveBalanceUsd)}) confirms the ${formatCompactUsd(claim.claimedBalanceUsd)} portfolio flex`
      );
    }
  }

  if (reasons.length === 0) {
    reasons.push(
      `Live CoinGecko Solana balance: ${formatCompactUsd(metrics.liveBalanceUsd)}`
    );
    reasons.push(
      `Lifetime realized PnL: ${formatCompactUsd(metrics.realizedPnlUsd)} | Unrealized: ${formatCompactUsd(metrics.unrealizedPnlUsd)}`
    );
  }

  if (larpFlags >= 2) {
    return {
      verdict: "LARP",
      headline: "Wallet PnL flex contradicted by live CoinGecko data",
      reasons,
      variancePct,
    };
  }
  if (overstatedFlags >= 1) {
    return {
      verdict: "OVERSTATED",
      headline: "Wallet flex overstated compared to live on-chain balance",
      reasons,
      variancePct,
    };
  }
  return {
    verdict: "VERIFIED_FLEX",
    headline:
      claim.claimedPnlUsd != null || claim.claimedBalanceUsd != null
        ? "On-chain wallet flex verified by CoinGecko Pro"
        : "Live Solana wallet PnL and balance audit",
    reasons,
    variancePct,
  };
}
