import { NextRequest, NextResponse } from "next/server";
import { consumeChallengeToken, verifySiwsSignature } from "@/lib/siws";
import { getWalletSGTMints, reverseResolveSkr } from "@/lib/solana";
import { isValidSolanaAddress } from "@/lib/verdict";

export const dynamic = "force-dynamic";

export async function POST(req: NextRequest) {
  try {
    const body = (await req.json()) as {
      address?: string;
      nonce?: string;
      token?: string;
      signature?: unknown;
      signedMessage?: unknown;
    };

    const walletAddress = body.address?.trim() ?? "";
    if (!isValidSolanaAddress(walletAddress)) {
      return NextResponse.json({ error: "Invalid Solana address." }, { status: 400 });
    }
    if (!body.nonce || !body.token) {
      return NextResponse.json({ error: "Missing nonce or challenge token." }, { status: 400 });
    }

    const issued = consumeChallengeToken(body.token, body.nonce);
    const valid = verifySiwsSignature(issued, {
      address: walletAddress,
      signature: body.signature,
      signedMessage: body.signedMessage,
    });
    if (!valid) {
      return NextResponse.json({ error: "Invalid SIWS signature." }, { status: 401 });
    }

    // Check SGT strictly against the verified wallet address on mainnet
    let mintAddresses: string[];
    try {
      mintAddresses = await getWalletSGTMints(walletAddress);
    } catch {
      return NextResponse.json(
        { error: "Solana Mainnet RPC unavailable during SGT check." },
        { status: 503 }
      );
    }

    const skrDomain = await reverseResolveSkr(walletAddress).catch(() => null);
    return NextResponse.json(
      {
        verified: true,
        address: walletAddress,
        skrDomain,
        hasSeekerGenesisToken: mintAddresses.length > 0,
        sgtMints: mintAddresses,
      },
      { status: 200 }
    );
  } catch (err) {
    const message = err instanceof Error ? err.message : "SIWS verification failed.";
    return NextResponse.json({ error: message }, { status: 400 });
  }
}
