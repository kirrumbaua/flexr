import { address, createSolanaRpc } from "@solana/kit";
import {
  getPrimarySkrDomain,
  getSkrDomains,
  normalizeSkrName,
  resolveSkrDomain,
} from "@solana-mobile/skr-domain";
import { getSeekerGenesisTokens } from "@solana-mobile/skr-genesis-token";

const MAINNET_RPC_DEFAULT = "https://api.mainnet-beta.solana.com";
const DEVNET_RPC_DEFAULT = "https://api.devnet.solana.com";

function getMainnetRpcUrl(): string {
  return process.env.SOLANA_MAINNET_RPC_URL?.trim() || MAINNET_RPC_DEFAULT;
}

function getDevnetRpcUrl(): string {
  return process.env.SOLANA_DEVNET_RPC_URL?.trim() || DEVNET_RPC_DEFAULT;
}

export function createMainnetRpc() {
  return createSolanaRpc(getMainnetRpcUrl());
}

export function createClusterRpc(cluster: "devnet" | "mainnet") {
  return createSolanaRpc(cluster === "mainnet" ? getMainnetRpcUrl() : getDevnetRpcUrl());
}

// Reverse-lookup cache (address -> domain, 1 hour TTL per seeker-domains skill)
const reverseCache = new Map<string, { domain: string | null; expiresAt: number }>();

export async function reverseResolveSkr(walletAddress: string): Promise<string | null> {
  const now = Date.now();
  const cached = reverseCache.get(walletAddress);
  if (cached && cached.expiresAt > now) {
    return cached.domain;
  }

  const rpc = createMainnetRpc();
  const wallet = address(walletAddress);
  // Prefer primary domain; fall back to first owned domain for display only
  const primary = await getPrimarySkrDomain(rpc, wallet);
  let domain: string | null = primary;
  if (!domain) {
    try {
      const owned = await getSkrDomains(rpc, wallet);
      domain = owned[0] ?? null;
    } catch {
      // Some public RPC nodes disable getProgramAccounts; primary check still works
      domain = null;
    }
  }
  reverseCache.set(walletAddress, { domain, expiresAt: now + 3_600_000 });
  return domain;
}

export async function forwardResolveSkr(rawDomain: string): Promise<{
  normalized: string;
  owner: string;
} | null> {
  // Always validate input before touching RPC, and never cache positive forward lookups
  const normalized = normalizeSkrName(rawDomain);
  const rpc = createMainnetRpc();
  const result = await resolveSkrDomain(rpc, normalized);
  if (!result) return null;
  return { normalized, owner: String(result.owner) };
}

export async function getWalletSGTMints(walletAddress: string): Promise<string[]> {
  const rpc = createMainnetRpc();
  const tokens = await getSeekerGenesisTokens(rpc, address(walletAddress));
  return tokens.map((token) => String(token.mint));
}

export async function getSolanaEpochSlot(cluster: "devnet" | "mainnet" = "mainnet"): Promise<{
  slot: number;
  epoch: number;
} | null> {
  try {
    const rpc = createClusterRpc(cluster);
    const info = await rpc.getEpochInfo().send();
    return {
      slot: Number(info.absoluteSlot),
      epoch: Number(info.epoch),
    };
  } catch {
    return null;
  }
}

export async function getLatestBlockhashForCluster(cluster: "devnet" | "mainnet") {
  const rpc = createClusterRpc(cluster);
  const res = await rpc.getLatestBlockhash({ commitment: "confirmed" }).send();
  return {
    blockhash: String(res.value.blockhash),
    lastValidBlockHeight: Number(res.value.lastValidBlockHeight),
    minContextSlot: Number(res.context.slot),
  };
}
