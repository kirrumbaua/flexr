import { NextRequest, NextResponse } from "next/server";
import { reverseResolveSkr } from "@/lib/solana";
import { isValidSolanaAddress } from "@/lib/verdict";

export const dynamic = "force-dynamic";

export async function POST(req: NextRequest) {
  try {
    const body = (await req.json()) as { address?: string };
    const addr = body.address?.trim() ?? "";
    if (!isValidSolanaAddress(addr)) {
      return NextResponse.json({ error: "Invalid Solana address." }, { status: 400 });
    }
    try {
      const domain = await reverseResolveSkr(addr);
      if (!domain) {
        return NextResponse.json({ domain: null }, { status: 404 });
      }
      return NextResponse.json({ address: addr, domain }, { status: 200 });
    } catch {
      return NextResponse.json({ error: "Solana Mainnet RPC failed." }, { status: 503 });
    }
  } catch {
    return NextResponse.json({ error: "Malformed JSON body." }, { status: 400 });
  }
}
