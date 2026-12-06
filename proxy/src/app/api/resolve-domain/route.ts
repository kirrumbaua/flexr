import { NextRequest, NextResponse } from "next/server";
import { forwardResolveSkr } from "@/lib/solana";

export const dynamic = "force-dynamic";

export async function POST(req: NextRequest) {
  try {
    const body = (await req.json()) as { domain?: string };
    const raw = body.domain?.trim() ?? "";
    if (!raw) {
      return NextResponse.json({ error: "Missing .skr domain name." }, { status: 400 });
    }
    try {
      const resolved = await forwardResolveSkr(raw);
      if (!resolved) {
        return NextResponse.json({ error: "Domain not registered or expired." }, { status: 404 });
      }
      return NextResponse.json(
        { domain: resolved.normalized, address: resolved.owner },
        { status: 200 }
      );
    } catch (err) {
      const msg = err instanceof Error ? err.message : "Resolution error";
      if (msg.toLowerCase().includes("invalid") || msg.toLowerCase().includes("subdomain")) {
        return NextResponse.json({ error: msg }, { status: 400 });
      }
      return NextResponse.json({ error: "Solana Mainnet RPC failed." }, { status: 503 });
    }
  } catch {
    return NextResponse.json({ error: "Malformed JSON body." }, { status: 400 });
  }
}
