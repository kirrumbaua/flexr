import { NextRequest, NextResponse } from "next/server";
import { issueSiwsChallenge } from "@/lib/siws";

export const dynamic = "force-dynamic";

export async function POST(req: NextRequest) {
  const origin = req.nextUrl.origin;
  const challenge = issueSiwsChallenge(origin);
  return NextResponse.json(challenge, { status: 200 });
}
