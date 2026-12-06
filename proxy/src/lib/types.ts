export type FlexVerdict =
  | "VERIFIED_FLEX"
  | "OVERSTATED"
  | "LARP"
  | "THIN_LIQUIDITY"
  | "UNVERIFIED_CLAIM";

export interface TokenClaimInput {
  claimedPriceUsd?: number | null;
  claimedMultiplier?: number | null;
  claimedGainPct?: number | null;
  rawClaimText?: string | null;
}

export interface WalletClaimInput {
  claimedPnlUsd?: number | null;
  claimedBalanceUsd?: number | null;
  claimedWinRatePct?: number | null;
  rawClaimText?: string | null;
}

export interface ProvenanceCall {
  endpoint: string;
  status: number;
  latencyMs: number;
  note: string;
}

export interface TokenVerificationResult {
  kind: "token";
  query: string;
  mint: string;
  symbol: string;
  name: string;
  coinId: string | null;
  imageUrl: string | null;
  livePriceUsd: number;
  change24hPct: number | null;
  change7dPct: number | null;
  marketCapUsd: number | null;
  fdvUsd: number | null;
  volume24hUsd: number | null;
  poolTvlUsd: number | null;
  poolBuys24h: number | null;
  poolSells24h: number | null;
  top10HolderPct: number | null;
  holdersCount: number | null;
  holders7dDeltaPct: number | null;
  insightTitle: string | null;
  claim: TokenClaimInput;
  verdict: FlexVerdict;
  verdictHeadline: string;
  verdictReasons: string[];
  variancePct: number | null;
  memoPayload: string;
  attribution: string;
  checkedAtIso: string;
  provenance: ProvenanceCall[];
}

export interface WalletHoldingSummary {
  symbol: string;
  mint: string;
  valueUsd: number;
  priceUsd: number;
  change24hPct: number | null;
}

export interface WalletVerificationResult {
  kind: "wallet";
  address: string;
  skrDomain: string | null;
  liveBalanceUsd: number;
  realizedPnlUsd: number;
  unrealizedPnlUsd: number;
  totalPnlUsd: number;
  totalTokens: number;
  recentBuys: number;
  recentSells: number;
  topHoldings: WalletHoldingSummary[];
  claim: WalletClaimInput;
  verdict: FlexVerdict;
  verdictHeadline: string;
  verdictReasons: string[];
  variancePct: number | null;
  memoPayload: string;
  attribution: string;
  checkedAtIso: string;
  provenance: ProvenanceCall[];
}
