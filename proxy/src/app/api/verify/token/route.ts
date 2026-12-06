import { NextRequest, NextResponse } from "next/server";
import { verifyTokenOnCoinGecko } from "@/lib/coingecko";

export const dynamic = "force-dynamic";

function parseOptionalNumber(raw: string | null): number | null {
  if (!raw || raw.trim() === "") return null;
  const n = Number(raw);
  return Number.isFinite(n) ? n : null;
}

export async function GET(req: NextRequest) {
  const sp = req.nextUrl.searchParams;
  const query = sp.get("query")?.trim() ?? "";
  if (!query || query.length > 64) {
    return NextResponse.json(
      { error: "Provide a valid Solana token ticker or mint address in ?query=" },
      { status: 400 }
    );
  }

  try {
    const result = await verifyTokenOnCoinGecko(query, {
      claimedPriceUsd: parseOptionalNumber(sp.get("claimedPrice")),
      claimedMultiplier: parseOptionalNumber(sp.get("claimedMult")),
      claimedGainPct: parseOptionalNumber(sp.get("claimedPct")),
      rawClaimText: sp.get("rawClaim")?.slice(0, 240) ?? null,
    });
    return NextResponse.json(result, { status: 200 });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Failed to verify token";
    const status = message.includes("Could not resolve") ? 404 : 502;
    return NextResponse.json({ error: message }, { status });
  }
}
