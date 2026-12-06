import type {
  ProvenanceCall,
  TokenClaimInput,
  TokenVerificationResult,
  WalletClaimInput,
  WalletHoldingSummary,
  WalletVerificationResult,
} from "./types";
import {
  buildMemoPayload,
  evaluateTokenClaim,
  evaluateWalletFlex,
  formatCompactUsd,
  isValidSolanaAddress,
} from "./verdict";

const PRO_BASE = "https://pro-api.coingecko.com/api/v3";

const KNOWN_SOLANA_TOKENS: Record<
  string,
  { mint: string; symbol: string; name: string; coinId: string }
> = {
  SOL: {
    mint: "So11111111111111111111111111111111111111112",
    symbol: "SOL",
    name: "Solana",
    coinId: "solana",
  },
  BONK: {
    mint: "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263",
    symbol: "BONK",
    name: "Bonk",
    coinId: "bonk",
  },
  JUP: {
    mint: "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN",
    symbol: "JUP",
    name: "Jupiter",
    coinId: "jupiter-exchange-solana",
  },
  WIF: {
    mint: "EKpQGSJtjMFqKZ9KQanSqYXRcF8fBopzLHYxdM65zcjm",
    symbol: "WIF",
    name: "dogwifhat",
    coinId: "dogwifcoin",
  },
  POPCAT: {
    mint: "7GCihgDB8fe6KNjn2MYtkzZcRjQy3t9GHdC8uHYmW2hr",
    symbol: "POPCAT",
    name: "Popcat",
    coinId: "popcat",
  },
  RAY: {
    mint: "4k3Dyjzvzp8eMZWUXbBCjEvwSkkk59S5iCNLY3QrkX6R",
    symbol: "RAY",
    name: "Raydium",
    coinId: "raydium",
  },
  PENGU: {
    mint: "2zMMhcVQEXDtdEjfvsFS7S7D5oUodfJHE8vd1gnBouau",
    symbol: "PENGU",
    name: "Pudgy Penguins",
    coinId: "pudgy-penguins",
  },
  ZEREBRO: {
    mint: "8x5VqbHA8D7NkD52uNuS5nnt3PwA8pLD34ymskeSo2Wn",
    symbol: "ZEREBRO",
    name: "Zerebro",
    coinId: "zerebro",
  },
  FARTCOIN: {
    mint: "9BB6NFEcjBCtnNLFko2FqVQBq8HHM13kCyYcdQbgpump",
    symbol: "FARTCOIN",
    name: "Fartcoin",
    coinId: "fartcoin",
  },
  TRUMP: {
    mint: "6p6xgHyF7AeE6TZkSmFsko444wqoP15icUSqi2jfGiPN",
    symbol: "TRUMP",
    name: "Official Trump",
    coinId: "official-trump",
  },
  JTO: {
    mint: "jtojtomepa8beP8AuQc6eXt5FriJwfFMwQx2v2f9mCL",
    symbol: "JTO",
    name: "Jito",
    coinId: "jito-governance-token",
  },
  PYTH: {
    mint: "HZ1JovNiVvGrGNiiYvEozEVgZ58xaU3RKwX8eACQBCt3",
    symbol: "PYTH",
    name: "Pyth Network",
    coinId: "pyth-network",
  },
  RENDER: {
    mint: "rndrizKT3MK1iimdxRdWabcF7Zg7AR5T4nud4EkHBof",
    symbol: "RENDER",
    name: "Render",
    coinId: "render-token",
  },
  HNT: {
    mint: "hntyVP6YFm1Hg25TN9WGLqM12b8TQmcknKrdu1oxWux",
    symbol: "HNT",
    name: "Helium",
    coinId: "helium",
  },
  MEW: {
    mint: "MEW1gQWJ3nEXg2qgERiKu7FAFj79PHvQVREQUzScPP5",
    symbol: "MEW",
    name: "cat in a dogs world",
    coinId: "cat-in-a-dogs-world",
  },
  DRIFT: {
    mint: "DriFtupJYLTosbwoN8koMbEYSx54aFAVLddWsbksjwg7",
    symbol: "DRIFT",
    name: "Drift Protocol",
    coinId: "drift-protocol",
  },
  ORCA: {
    mint: "orcaEKTdK7LKz57vaAYr9QeNsVEPfiu6QeMU1kektZE",
    symbol: "ORCA",
    name: "Orca",
    coinId: "orca",
  },
  JLP: {
    mint: "27G8MtK7VtTcCHkpASjSDdkWWYfoqT6ggEuKidVJidD4",
    symbol: "JLP",
    name: "Jupiter Perps LP",
    coinId: "jupiter-perpetuals-liquidity-provider-token",
  },
  JITOSOL: {
    mint: "J1toso1uCk3RLmjorhTtrVwY9HJ7X8V9yYac6Y7kGCPn",
    symbol: "JITOSOL",
    name: "Jito Staked SOL",
    coinId: "jito-staked-sol",
  },
  SKR: {
    mint: "SKRbvo6Gf7GondiT3BbTfuRDPqLWei4j2Qy2NPGZhW3",
    symbol: "SKR",
    name: "Seeker",
    coinId: "seeker",
  },
};

interface CacheEntry<T> {
  data: T;
  expiresAt: number;
}

const memCache = new Map<string, CacheEntry<unknown>>();

function getApiKey(): string {
  const key = process.env.COINGECKO_API_KEY?.trim();
  if (!key) {
    throw new Error("Server COINGECKO_API_KEY is not configured");
  }
  return key;
}

async function cgFetch<T>(
  path: string,
  provenance: ProvenanceCall[],
  note: string,
  ttlMs = 30_000
): Promise<T | null> {
  const now = Date.now();
  const cached = memCache.get(path);
  if (cached && cached.expiresAt > now) {
    provenance.push({ endpoint: path, status: 200, latencyMs: 1, note: `${note} (cache)` });
    return cached.data as T;
  }

  const started = Date.now();
  try {
    const res = await fetch(`${PRO_BASE}${path}`, {
      headers: {
        "x-cg-pro-api-key": getApiKey(),
        Accept: "application/json",
      },
      cache: "no-store",
    });
    const latencyMs = Date.now() - started;
    if (!res.ok) {
      provenance.push({ endpoint: path, status: res.status, latencyMs, note });
      return null;
    }
    const json = (await res.json()) as T;
    memCache.set(path, { data: json, expiresAt: now + ttlMs });
    provenance.push({ endpoint: path, status: res.status, latencyMs, note });
    return json;
  } catch {
    provenance.push({ endpoint: path, status: 503, latencyMs: Date.now() - started, note });
    return null;
  }
}

function toNum(v: unknown): number | null {
  if (typeof v === "number" && Number.isFinite(v)) return v;
  if (typeof v === "string" && v.trim() !== "") {
    const n = Number(v);
    return Number.isFinite(n) ? n : null;
  }
  return null;
}

export async function resolveTokenQuery(
  rawQuery: string,
  provenance: ProvenanceCall[]
): Promise<{ mint: string; symbol: string; name: string; coinId: string | null } | null> {
  const cleaned = rawQuery.trim().replace(/^\$/, "");
  if (!cleaned) return null;

  if (isValidSolanaAddress(cleaned)) {
    const onchain = await cgFetch<{
      data?: {
        attributes?: {
          symbol?: string;
          name?: string;
          coingecko_coin_id?: string | null;
        };
      };
    }>(
      `/onchain/networks/solana/tokens/${cleaned}`,
      provenance,
      "Resolve Solana mint metadata"
    );
    const attrs = onchain?.data?.attributes;
    if (!attrs) return null;
    return {
      mint: cleaned,
      symbol: (attrs.symbol ?? "TOKEN").toUpperCase(),
      name: attrs.name ?? cleaned.slice(0, 8),
      coinId: attrs.coingecko_coin_id ?? null,
    };
  }

  const upper = cleaned.toUpperCase();
  if (KNOWN_SOLANA_TOKENS[upper]) {
    return KNOWN_SOLANA_TOKENS[upper];
  }

  const search = await cgFetch<{
    coins?: Array<{ id?: string; symbol?: string; name?: string }>;
  }>(
    `/search?query=${encodeURIComponent(cleaned)}`,
    provenance,
    `Search CoinGecko token ${upper}`
  );
  const candidate =
    search?.coins?.find((c) => c.symbol?.toUpperCase() === upper) ?? search?.coins?.[0];
  if (!candidate?.id) return null;

  const detail = await cgFetch<{
    id?: string;
    symbol?: string;
    name?: string;
    platforms?: Record<string, string>;
  }>(
    `/coins/${encodeURIComponent(candidate.id)}?localization=false&tickers=false&market_data=false&community_data=false&developer_data=false`,
    provenance,
    `Resolve Solana platform mint for ${candidate.id}`
  );
  const solMint = detail?.platforms?.solana?.trim();
  if (!solMint || !isValidSolanaAddress(solMint)) return null;
  return {
    mint: solMint,
    symbol: (detail?.symbol ?? candidate.symbol ?? upper).toUpperCase(),
    name: detail?.name ?? candidate.name ?? upper,
    coinId: detail?.id ?? candidate.id,
  };
}

export async function verifyTokenOnCoinGecko(
  rawQuery: string,
  claim: TokenClaimInput
): Promise<TokenVerificationResult> {
  const provenance: ProvenanceCall[] = [];
  const resolved = await resolveTokenQuery(rawQuery, provenance);
  if (!resolved) {
    throw new Error(`Could not resolve Solana token for query "${rawQuery}"`);
  }

  const [tokenInfo, poolsRes, holdersRes, chartRes, coinMarketRes, insightsRes] =
    await Promise.all([
      cgFetch<{
        data?: {
          attributes?: {
            symbol?: string;
            name?: string;
            image_url?: string | null;
            price_usd?: string | number;
            fdv_usd?: string | number;
            market_cap_usd?: string | number;
            volume_usd?: { h24?: string | number };
            coingecko_coin_id?: string | null;
          };
        };
      }>(
        `/onchain/networks/solana/tokens/${resolved.mint}`,
        provenance,
        "Live Solana token price and volume"
      ),
      cgFetch<{
        data?: Array<{
          attributes?: {
            reserve_in_usd?: string | number;
            volume_usd?: { h24?: string | number };
            price_change_percentage?: { h24?: string | number };
            transactions?: {
              h24?: { buys?: number; sells?: number };
            };
          };
        }>;
      }>(
        `/onchain/networks/solana/tokens/${resolved.mint}/pools?page=1`,
        provenance,
        "Solana DEX pool liquidity and 24h order flow"
      ),
      cgFetch<{
        data?: {
          attributes?: {
            holders?: Array<{ percentage?: string | number }>;
          };
        };
      }>(
        `/onchain/networks/solana/tokens/${resolved.mint}/top_holders`,
        provenance,
        "Top 10 holder supply concentration"
      ),
      cgFetch<{
        data?: {
          attributes?: {
            token_holders_list?: Array<[string, number | string]>;
          };
        };
      }>(
        `/onchain/networks/solana/tokens/${resolved.mint}/holders_chart?days=7`,
        provenance,
        "7-day holder count velocity"
      ),
      resolved.coinId
        ? cgFetch<
            Array<{
              current_price?: number;
              market_cap?: number;
              price_change_percentage_24h?: number;
              price_change_percentage_7d_in_currency?: number;
              image?: string;
            }>
          >(
            `/coins/markets?vs_currency=usd&ids=${encodeURIComponent(resolved.coinId)}&price_change_percentage=24h,7d`,
            provenance,
            "Spot 24h and 7d market performance"
          )
        : Promise.resolve(null),
      resolved.coinId
        ? cgFetch<Array<{ title?: string }>>(
            `/insights?coin_id=${encodeURIComponent(resolved.coinId)}`,
            provenance,
            "Live CoinGecko insight feed"
          )
        : Promise.resolve(null),
    ]);

  const attrs = tokenInfo?.data?.attributes;
  const market = coinMarketRes?.[0];
  const livePriceUsd = toNum(attrs?.price_usd) ?? toNum(market?.current_price) ?? 0;
  if (livePriceUsd <= 0) {
    throw new Error(`No live CoinGecko price available for ${resolved.symbol}`);
  }

  const pools = poolsRes?.data ?? [];
  const topPools = pools.slice(0, 6);
  const poolTvlUsd =
    topPools.length > 0
      ? topPools.reduce((sum, p) => sum + (toNum(p.attributes?.reserve_in_usd) ?? 0), 0)
      : null;
  const poolBuys24h =
    topPools.length > 0
      ? topPools.reduce((sum, p) => sum + (p.attributes?.transactions?.h24?.buys ?? 0), 0)
      : null;
  const poolSells24h =
    topPools.length > 0
      ? topPools.reduce((sum, p) => sum + (p.attributes?.transactions?.h24?.sells ?? 0), 0)
      : null;

  const topHolders = holdersRes?.data?.attributes?.holders ?? [];
  const top10HolderPct =
    topHolders.length > 0
      ? Number(
          topHolders
            .slice(0, 10)
            .reduce((sum, h) => sum + (toNum(h.percentage) ?? 0), 0)
            .toFixed(1)
        )
      : null;

  const chartList = chartRes?.data?.attributes?.token_holders_list ?? [];
  let holdersCount: number | null = null;
  let holders7dDeltaPct: number | null = null;
  if (chartList.length >= 2) {
    const first = toNum(chartList[0][1]);
    const last = toNum(chartList[chartList.length - 1][1]);
    if (last != null) holdersCount = Math.round(last);
    if (first != null && last != null && first > 0) {
      holders7dDeltaPct = Number((((last - first) / first) * 100).toFixed(2));
    }
  }

  const change24hPct =
    toNum(market?.price_change_percentage_24h) ??
    toNum(pools[0]?.attributes?.price_change_percentage?.h24);
  const change7dPct = toNum(market?.price_change_percentage_7d_in_currency);

  const evalResult = evaluateTokenClaim(
    {
      symbol: resolved.symbol,
      livePriceUsd,
      change24hPct,
      change7dPct,
      poolTvlUsd,
      top10HolderPct,
      holders7dDeltaPct,
    },
    claim
  );

  const checkedAtIso = new Date().toISOString();
  const memoPayload = buildMemoPayload({
    kind: "token",
    subject: resolved.symbol,
    verdict: evalResult.verdict,
    liveMetric: formatCompactUsd(livePriceUsd),
    checkedAtIso,
  });

  return {
    kind: "token",
    query: rawQuery,
    mint: resolved.mint,
    symbol: resolved.symbol,
    name: attrs?.name ?? resolved.name,
    coinId: attrs?.coingecko_coin_id ?? resolved.coinId,
    imageUrl: attrs?.image_url ?? market?.image ?? null,
    livePriceUsd,
    change24hPct: change24hPct != null ? Number(change24hPct.toFixed(2)) : null,
    change7dPct: change7dPct != null ? Number(change7dPct.toFixed(2)) : null,
    marketCapUsd: toNum(attrs?.market_cap_usd) ?? toNum(market?.market_cap),
    fdvUsd: toNum(attrs?.fdv_usd),
    volume24hUsd: toNum(attrs?.volume_usd?.h24),
    poolTvlUsd: poolTvlUsd != null ? Number(poolTvlUsd.toFixed(2)) : null,
    poolBuys24h,
    poolSells24h,
    top10HolderPct,
    holdersCount,
    holders7dDeltaPct,
    insightTitle: Array.isArray(insightsRes) ? (insightsRes[0]?.title ?? null) : null,
    claim,
    verdict: evalResult.verdict,
    verdictHeadline: evalResult.headline,
    verdictReasons: evalResult.reasons,
    variancePct: evalResult.variancePct,
    memoPayload,
    attribution: "Data via CoinGecko API",
    checkedAtIso,
    provenance,
  };
}

export async function verifyWalletOnCoinGecko(
  address: string,
  claim: WalletClaimInput,
  skrDomain: string | null
): Promise<WalletVerificationResult> {
  const provenance: ProvenanceCall[] = [];
  const cleanAddr = address.trim();
  if (!isValidSolanaAddress(cleanAddr)) {
    throw new Error("Invalid Solana wallet address");
  }

  const [balancesRes, pnlRes, tradesRes] = await Promise.all([
    cgFetch<{
      data?: {
        attributes?: {
          total_value_usd?: string | number;
          balances?: Array<{
            symbol?: string;
            address?: string;
            value_usd?: string | number;
            price_usd?: string | number;
            h24_price_change_percentage?: string | number;
          }>;
        };
      };
    }>(
      `/onchain/wallets/${cleanAddr}/balances?networks=solana`,
      provenance,
      "Live Solana wallet holdings and USD balance"
    ),
    cgFetch<{
      data?: {
        attributes?: {
          total_realized_pnl_usd?: string | number;
          total_unrealized_pnl_usd?: string | number;
          total_tokens?: number;
        };
      };
    }>(
      `/onchain/wallets/${cleanAddr}/pnl?networks=solana`,
      provenance,
      "Live Solana wallet realized and unrealized PnL"
    ),
    cgFetch<{
      data?: Array<{
        attributes?: {
          kind?: string;
        };
      }>;
    }>(
      `/onchain/networks/solana/wallets/${cleanAddr}/trades`,
      provenance,
      "Recent Solana wallet swap flow"
    ),
  ]);

  const balAttrs = balancesRes?.data?.attributes;
  const pnlAttrs = pnlRes?.data?.attributes;
  const rawBalances = balAttrs?.balances ?? [];

  const liveBalanceUsd =
    toNum(balAttrs?.total_value_usd) ??
    rawBalances.reduce((sum, b) => sum + (toNum(b.value_usd) ?? 0), 0);
  const realizedPnlUsd = toNum(pnlAttrs?.total_realized_pnl_usd) ?? 0;
  const unrealizedPnlUsd = toNum(pnlAttrs?.total_unrealized_pnl_usd) ?? 0;
  const totalPnlUsd = realizedPnlUsd + unrealizedPnlUsd;

  const topHoldings: WalletHoldingSummary[] = rawBalances
    .map((b) => ({
      symbol: (b.symbol ?? "SPL").toUpperCase(),
      mint: b.address ?? "",
      valueUsd: toNum(b.value_usd) ?? 0,
      priceUsd: toNum(b.price_usd) ?? 0,
      change24hPct: toNum(b.h24_price_change_percentage),
    }))
    .filter((h) => h.valueUsd > 1)
    .sort((a, b) => b.valueUsd - a.valueUsd)
    .slice(0, 5);

  const trades = tradesRes?.data ?? [];
  const recentBuys = trades.filter((t) => t.attributes?.kind === "buy").length;
  const recentSells = trades.filter((t) => t.attributes?.kind === "sell").length;

  const evalResult = evaluateWalletFlex(
    {
      address: cleanAddr,
      liveBalanceUsd,
      realizedPnlUsd,
      unrealizedPnlUsd,
      totalPnlUsd,
    },
    claim
  );

  const checkedAtIso = new Date().toISOString();
  const memoPayload = buildMemoPayload({
    kind: "wallet",
    subject: cleanAddr,
    verdict: evalResult.verdict,
    liveMetric: `PNL:${formatCompactUsd(realizedPnlUsd)}|BAL:${formatCompactUsd(liveBalanceUsd)}`,
    checkedAtIso,
  });

  return {
    kind: "wallet",
    address: cleanAddr,
    skrDomain,
    liveBalanceUsd: Number(liveBalanceUsd.toFixed(2)),
    realizedPnlUsd: Number(realizedPnlUsd.toFixed(2)),
    unrealizedPnlUsd: Number(unrealizedPnlUsd.toFixed(2)),
    totalPnlUsd: Number(totalPnlUsd.toFixed(2)),
    totalTokens: pnlAttrs?.total_tokens ?? rawBalances.length,
    recentBuys,
    recentSells,
    topHoldings,
    claim,
    verdict: evalResult.verdict,
    verdictHeadline: evalResult.headline,
    verdictReasons: evalResult.reasons,
    variancePct: evalResult.variancePct,
    memoPayload,
    attribution: "Data via CoinGecko API",
    checkedAtIso,
    provenance,
  };
}
