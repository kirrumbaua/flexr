import { NextRequest, NextResponse } from "next/server";
import { verifyWalletOnCoinGecko } from "@/lib/coingecko";
import { reverseResolveSkr } from "@/lib/solana";
import { isValidSolanaAddress } from "@/lib/verdict";

export const dynamic = "force-dynamic";

function parseOptionalNumber(raw: string | null): number | null {
  if (!raw || raw.trim() === "") return null;
  const n = Number(raw);
  return Number.isFinite(n) ? n : null;
}

export async function GET(req: NextRequest) {
  const sp = req.nextUrl.searchParams;
  const address = sp.get("address")?.trim() ?? "";
  if (!isValidSolanaAddress(address)) {
    return NextResponse.json(
      { error: "Provide a valid base58 Solana wallet address in ?address=" },
      { status: 400 }
    );
  }

  try {
    const skrDomain = await reverseResolveSkr(address).catch(() => null);
    const result = await verifyWalletOnCoinGecko(
      address,
      {
        claimedPnlUsd: parseOptionalNumber(sp.get("claimedPnl")),
        claimedBalanceUsd: parseOptionalNumber(sp.get("claimedBalance")),
        rawClaimText: sp.get("rawClaim")?.slice(0, 240) ?? null,
      },
      skrDomain
    );
    return NextResponse.json(result, { status: 200 });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Failed to verify wallet PnL";
    return NextResponse.json({ error: message }, { status: 502 });
  }
}
