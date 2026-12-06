import crypto from "node:crypto";
import { getBase58Encoder } from "@solana/kit";
import { verifySignIn } from "@solana/wallet-standard-util";

export interface IssuedSiwsPayload {
  chainId: "solana:mainnet";
  domain: string;
  expirationTime: string;
  issuedAt: string;
  nonce: string;
  statement: string;
  uri: string;
  version: "1";
}

export interface IssuedSiwsChallenge {
  payload: IssuedSiwsPayload;
  token: string;
}

const TTL_MS = 300_000; // 5 minutes
const usedNonces = new Map<string, number>();

function getSigningSecret(): string {
  return (
    process.env.SIWS_NONCE_SECRET?.trim() ||
    process.env.COINGECKO_API_KEY?.trim() ||
    "flexr-dev-siws-secret"
  );
}

function pruneExpiredNonces(now: number) {
  for (const [n, exp] of usedNonces.entries()) {
    if (exp <= now) usedNonces.delete(n);
  }
}

function signPayloadToken(payload: IssuedSiwsPayload): string {
  const encoded = Buffer.from(JSON.stringify(payload), "utf8").toString("base64url");
  const sig = crypto
    .createHmac("sha256", getSigningSecret())
    .update(encoded)
    .digest("base64url");
  return `${encoded}.${sig}`;
}

export function issueSiwsChallenge(originUrl: string): IssuedSiwsChallenge {
  const url = new URL(originUrl);
  const issuedAt = new Date();
  const nonce = crypto.randomBytes(16).toString("hex");
  const payload: IssuedSiwsPayload = {
    chainId: "solana:mainnet",
    domain: url.host,
    expirationTime: new Date(issuedAt.getTime() + TTL_MS).toISOString(),
    issuedAt: issuedAt.toISOString(),
    nonce,
    statement: "Sign in to FLEXR to verify Solana Seeker ownership",
    uri: url.origin,
    version: "1",
  };
  return {
    payload,
    token: signPayloadToken(payload),
  };
}

export function consumeChallengeToken(token: string, expectedNonce: string): IssuedSiwsPayload {
  const now = Date.now();
  pruneExpiredNonces(now);

  const parts = token.split(".");
  if (parts.length !== 2) {
    throw new Error("Malformed challenge token.");
  }
  const [encoded, providedSig] = parts;
  const expectedSig = crypto
    .createHmac("sha256", getSigningSecret())
    .update(encoded)
    .digest("base64url");

  const a = Buffer.from(providedSig, "utf8");
  const b = Buffer.from(expectedSig, "utf8");
  if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) {
    throw new Error("Invalid challenge token signature.");
  }

  const payload = JSON.parse(
    Buffer.from(encoded, "base64url").toString("utf8")
  ) as IssuedSiwsPayload;

  if (payload.nonce !== expectedNonce) {
    throw new Error("Nonce mismatch.");
  }
  const expMs = Date.parse(payload.expirationTime);
  if (!Number.isFinite(expMs) || expMs <= now) {
    throw new Error("Expired nonce.");
  }
  if (usedNonces.has(payload.nonce)) {
    throw new Error("Nonce already consumed.");
  }
  usedNonces.set(payload.nonce, expMs);
  return payload;
}

export function verifySiwsSignature(
  issued: IssuedSiwsPayload,
  params: {
    address: string;
    signature: unknown;
    signedMessage: unknown;
  }
): boolean {
  if (!Array.isArray(params.signature) || params.signature.length !== 64) {
    throw new Error("Malformed signature.");
  }
  if (!Array.isArray(params.signedMessage) || params.signedMessage.length === 0) {
    throw new Error("Malformed signed message.");
  }
  if (typeof params.address !== "string" || params.address.trim().length < 32) {
    throw new Error("Malformed address.");
  }

  // Derive the verifying key strictly from the address, NEVER from client account objects
  const publicKey = getBase58Encoder().encode(params.address);
  if (publicKey.length !== 32) {
    throw new Error("Malformed address.");
  }

  return verifySignIn(
    { ...issued, address: params.address },
    {
      account: {
        address: params.address,
        chains: [],
        features: [],
        publicKey,
      },
      signature: new Uint8Array(params.signature as number[]),
      signedMessage: new Uint8Array(params.signedMessage as number[]),
    }
  );
}
