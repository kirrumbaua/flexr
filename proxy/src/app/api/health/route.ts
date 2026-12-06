import { NextResponse } from "next/server";
import { getSolanaEpochSlot } from "@/lib/solana";

export const dynamic = "force-dynamic";

export async function GET() {
  const epoch = await getSolanaEpochSlot("mainnet");
  return NextResponse.json({
    status: "ok",
    app: "flexr",
    coingeckoTier: process.env.COINGECKO_API_KEY ? "pro" : "missing",
    solanaSlot: epoch?.slot ?? null,
    solanaEpoch: epoch?.epoch ?? null,
    attribution: "Data via CoinGecko API",
    timestampIso: new Date().toISOString(),
  });
}
