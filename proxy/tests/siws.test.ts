import { describe, expect, it } from "vitest";
import { consumeChallengeToken, issueSiwsChallenge, verifySiwsSignature } from "../src/lib/siws";

describe("FLEXR server-side SIWS challenge and replay protection", () => {
  it("issues mainnet SIWS challenge and rejects nonce replay", () => {
    const challenge = issueSiwsChallenge("https://flexr.vercel.app");
    expect(challenge.payload.chainId).toBe("solana:mainnet");
    expect(challenge.payload.domain).toBe("flexr.vercel.app");

    const consumed = consumeChallengeToken(challenge.token, challenge.payload.nonce);
    expect(consumed.nonce).toBe(challenge.payload.nonce);

    expect(() => consumeChallengeToken(challenge.token, challenge.payload.nonce)).toThrow(
      /already consumed/i
    );
  });

  it("rejects tampered challenge tokens", () => {
    const challenge = issueSiwsChallenge("https://flexr.vercel.app");
    expect(() =>
      consumeChallengeToken(`${challenge.token}tamper`, challenge.payload.nonce)
    ).toThrow(/signature/i);
  });

  it("rejects malformed signature or address before ed25519 check", () => {
    const challenge = issueSiwsChallenge("https://flexr.vercel.app");
    expect(() =>
      verifySiwsSignature(challenge.payload, {
        address: "4GQeEya6ZTwvXre4Br6ZfDyfe2WQMkcDz2QbkJZazVqS",
        signature: [1, 2, 3],
        signedMessage: [1, 2, 3],
      })
    ).toThrow(/Malformed signature/i);

    expect(() =>
      verifySiwsSignature(challenge.payload, {
        address: "bad",
        signature: new Array(64).fill(1),
        signedMessage: [1, 2, 3],
      })
    ).toThrow(/Malformed address/i);
  });
});
