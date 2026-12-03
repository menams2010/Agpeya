import { env } from "cloudflare:workers";
import { describe, expect, it } from "vitest";
import { createWorker, verifyFirebaseToken } from "../src";

const PROJECT = "test-agpeya-project";
const NOW = 1_798_900_000;

interface TestJwk extends JsonWebKey {
    kid?: string;
    alg?: string;
}

function base64Url(value: Uint8Array | string): string {
    const bytes = typeof value === "string" ? new TextEncoder().encode(value) : value;
    let binary = "";
    for (const byte of bytes) binary += String.fromCharCode(byte);
    return btoa(binary).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
}

async function signedToken(overrides: Record<string, unknown> = {}) {
    const pair = await crypto.subtle.generateKey(
        { name: "RSASSA-PKCS1-v1_5", modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: "SHA-256" },
        true,
        ["sign", "verify"],
    ) as CryptoKeyPair;
    const jwk = await crypto.subtle.exportKey("jwk", pair.publicKey) as TestJwk;
    jwk.kid = "test-key";
    jwk.alg = "RS256";
    const header = base64Url(JSON.stringify({ alg: "RS256", typ: "JWT", kid: "test-key" }));
    const claims = base64Url(JSON.stringify({
        aud: PROJECT,
        iss: `https://securetoken.google.com/${PROJECT}`,
        sub: "anonymous-user",
        exp: NOW + 3600,
        iat: NOW,
        firebase: { sign_in_provider: "anonymous" },
        ...overrides,
    }));
    const unsigned = `${header}.${claims}`;
    const signature = await crypto.subtle.sign(
        "RSASSA-PKCS1-v1_5", pair.privateKey, new TextEncoder().encode(unsigned),
    );
    return {
        token: `${unsigned}.${base64Url(new Uint8Array(signature))}`,
        jwk,
        keyProvider: async () => ({ keys: [jwk] }),
    };
}

function id(number: number): string {
    return number.toString(16).padStart(32, "0");
}

function event(hostId: string, title = "Shared prayer") {
    return {
        hostId,
        title,
        startsAt: Date.now() + 86_400_000,
        prayers: { Prime: 0, Terce: 30 },
        eventReminderMinutes: 15,
        prayerReminders: true,
        cancelled: false,
    };
}

describe("Firebase token verification and shared event budget", () => {
    it("validates Firebase identities and enforces atomic project-wide request/write caps", async () => {
        const signed = await signedToken();
        await expect(verifyFirebaseToken(signed.token, PROJECT, signed.keyProvider, NOW))
            .resolves.toBe("anonymous-user");
        const [header, claims] = signed.token.split(".");
        await expect(verifyFirebaseToken(
            `${header}.${claims}.${base64Url(new Uint8Array(256))}`,
            PROJECT,
            signed.keyProvider,
            NOW,
        )).rejects.toThrow("invalid_token_signature");
        await expect(verifyFirebaseToken(signed.token, "different-project", signed.keyProvider, NOW))
            .rejects.toThrow("invalid_token_claims");

        const nonAnonymous = await signedToken({
            firebase: { sign_in_provider: "google.com" },
        });
        await expect(verifyFirebaseToken(nonAnonymous.token, PROJECT, nonAnonymous.keyProvider, NOW))
            .rejects.toThrow("invalid_token_claims");
        await expect(verifyFirebaseToken(signed.token, PROJECT, async () => {
            throw new Error("offline");
        }, NOW)).rejects.toThrow("firebase_signing_keys_unavailable");

        const stub = env.EVENTS.get(env.EVENTS.idFromName("global-prayer-events-quota-v1"));
        const worker = createWorker(async (token) => {
            if (token === "verified-test-token") return "verified-user";
            throw new Error("invalid token");
        });
        const request = (method: string, eventId: string, user?: string, body?: unknown) =>
            stub.fetch(new Request(`https://test.local/v1/events/${eventId}`, {
                method,
                headers: {
                    ...(user ? { "x-authenticated-user": user } : {}),
                    ...(body ? { "Content-Type": "application/json" } : {}),
                },
                ...(body ? { body: JSON.stringify(body) } : {}),
            }));

        expect((await request("GET", id(1))).status).toBe(401);
        const invalidToken = await worker.fetch(new Request(`https://test.local/v1/events/${id(1)}`, {
            headers: { Authorization: "Bearer invalid-token" },
        }), env);
        expect(invalidToken.status).toBe(401);
        const spoofed = await worker.fetch(new Request(`https://test.local/v1/events/${id(5)}`, {
            method: "PUT",
            headers: {
                Authorization: "Bearer verified-test-token",
                "x-authenticated-user": "spoofed-user",
                "Content-Type": "application/json",
            },
            body: JSON.stringify({ event: event("spoofed-user"), expected: null }),
        }), env);
        expect(spoofed.status).toBe(403);
        const authenticated = event("verified-user");
        const routed = await worker.fetch(new Request(`https://test.local/v1/events/${id(5)}`, {
            method: "PUT",
            headers: {
                Authorization: "Bearer verified-test-token",
                "x-authenticated-user": "spoofed-user",
                "Content-Type": "application/json",
            },
            body: JSON.stringify({ event: authenticated, expected: null }),
        }), env);
        expect(routed.status).toBe(200);
        const first = event("anonymous-user");
        expect((await request("PUT", id(1), "anonymous-user", { event: first, expected: null })).status).toBe(200);
        expect((await request("GET", id(1), "participant")).status).toBe(200);
        expect((await request("GET", id(2), "participant")).status).toBe(404);
        expect((await request("PUT", id(1), "participant", { event: first, expected: first })).status).toBe(403);

        const updated = { ...first, title: "Edited prayer" };
        expect((await request("PUT", id(1), "anonymous-user", {
            event: updated,
            expected: first,
        })).status).toBe(200);
        expect((await request("PUT", id(1), "anonymous-user", {
            event: { ...updated, title: "Stale edit" },
            expected: first,
        })).status).toBe(409);

        const cancelled = { ...updated, cancelled: true };
        expect((await request("PUT", id(1), "anonymous-user", {
            event: cancelled,
            expected: updated,
        })).status).toBe(200);
        expect((await request("PUT", id(1), "anonymous-user", {
            event: updated,
            expected: cancelled,
        })).status).toBe(409);

        expect((await request("PUT", id(9), "anonymous-user", {
            event: { ...event("anonymous-user"), prayers: { Prime: 30, Terce: 0 } },
            expected: null,
        })).status).toBe(400);

        const writes = await Promise.all(Array.from({ length: 4 }, (_, index) => {
            const fresh = event("anonymous-user", `Shared prayer ${index}`);
            return request("PUT", id(index + 10), "anonymous-user", {
                event: fresh,
                expected: null,
            });
        }));
        expect(writes.map((response) => response.status).sort()).toEqual([200, 200, 200, 429]);

        const reads = await Promise.all(Array.from({ length: 27 }, (_, index) =>
            request("GET", id(index + 100), "another-participant")));
        expect(reads.map((response) => response.status).sort()).toEqual([
            ...Array(26).fill(404), 429,
        ]);

        const storage = env.EVENTS.get(env.EVENTS.idFromName("storage-limit-test"));
        let accepted = 0;
        let storageStatus = 0;
        for (let index = 0; index < 20; index++) {
            const eventId = id(index + 2_000);
            const large = event("storage-user", "x".repeat(100));
            const response = await storage.fetch(new Request(`https://test.local/v1/events/${eventId}`, {
                method: "PUT",
                headers: { "x-authenticated-user": "storage-user", "Content-Type": "application/json" },
                body: JSON.stringify({ event: large, expected: null }),
            }));
            if (response.status === 507) {
                storageStatus = response.status;
                break;
            }
            expect(response.status).toBe(200);
            accepted++;
        }
        expect(accepted).toBeGreaterThan(0);
        expect(storageStatus).toBe(507);
    });
});
