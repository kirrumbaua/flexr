import { NextRequest, NextResponse } from "next/server";
import { getLatestBlockhashForCluster } from "@/lib/solana";

export const dynamic = "force-dynamic";

export async function GET(req: NextRequest) {
  const raw = req.nextUrl.searchParams.get("cluster")?.toLowerCase();
  const cluster: "devnet" | "mainnet" = raw === "mainnet" ? "mainnet" : "devnet";
  try {
    const data = await getLatestBlockhashForCluster(cluster);
    return NextResponse.json({ cluster, ...data }, { status: 200 });
  } catch {
    return NextResponse.json(
      { error: `Unable to fetch Solana ${cluster} blockhash.` },
      { status: 503 }
    );
  }
}
