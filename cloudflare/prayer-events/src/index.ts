import { DurableObject } from "cloudflare:workers";

const EVENT_ID = /^[a-f0-9]{32}$/;
const MAX_BODY_BYTES = 8_192;
const MAX_EVENT_BYTES = 4_096;
const MAX_TITLE_LENGTH = 100;
const MAX_UID_LENGTH = 128;
const MAX_TIMESTAMP = 253_402_214_400_000;
const MAX_DAILY_REQUESTS = 80_000;
const MAX_DAILY_WRITES = 500;
const MAX_EVENTS = 10_000;
const MAX_DATABASE_BYTES = 128 * 1024 * 1024;
const PRAYERS = new Set([
    "Prime", "Terce", "Sext", "None", "Vespers", "Compline",
    "Midnight_1", "Midnight_2", "Midnight_3",
]);
const ORDERED_PRAYERS = [
    "Prime", "Terce", "Sext", "None", "Vespers", "Compline",
    "Midnight_1", "Midnight_2", "Midnight_3",
];
const JWKS_URL = "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";

export interface Env {
    EVENTS: DurableObjectNamespace<GlobalEvents>;
    FIREBASE_PROJECT_ID: string;
    DAILY_REQUEST_LIMIT?: string;
    DAILY_WRITE_LIMIT?: string;
    MAX_EVENTS?: string;
    MAX_DATABASE_BYTES?: string;
}

interface PrayerEvent {
    hostId: string;
    title: string;
    startsAt: number;
    prayers: Record<string, number>;
    eventReminderMinutes: number;
    prayerReminders: boolean;
    cancelled: boolean;
}

interface FirebaseClaims {
    sub?: unknown;
    aud?: unknown;
    iss?: unknown;
    exp?: unknown;
    iat?: unknown;
    nbf?: unknown;
    firebase?: { sign_in_provider?: unknown };
}

interface JsonWebKeySet {
    keys: FirebaseJwk[];
}

interface FirebaseJwk extends JsonWebKey {
    kid?: string;
    alg?: string;
}

let cachedKeys: JsonWebKeySet | undefined;
let cachedUntil = 0;

function json(data: unknown, status = 200): Response {
    return new Response(JSON.stringify(data), {
        status,
        headers: {
            "Content-Type": "application/json; charset=utf-8",
            "Cache-Control": "no-store",
            "X-Content-Type-Options": "nosniff",
        },
    });
}

function fail(status: number, error: string): Response {
    return json({ error }, status);
}

function decodeBase64Url(value: string): Uint8Array {
    if (!/^[A-Za-z0-9_-]+$/.test(value)) throw new Error("malformed_token");
    const base64 = value.replace(/-/g, "+").replace(/_/g, "/");
    const binary = atob(base64.padEnd(Math.ceil(base64.length / 4) * 4, "="));
    return Uint8Array.from(binary, (character) => character.charCodeAt(0));
}

function decodeJson<T>(value: string): T {
    return JSON.parse(new TextDecoder().decode(decodeBase64Url(value))) as T;
}

async function loadKeys(force: boolean): Promise<JsonWebKeySet> {
    if (!force && cachedKeys && cachedUntil > Date.now()) return cachedKeys;
    let keys: JsonWebKeySet;
    let maxAge: string | undefined;
    try {
        const response = await fetch(JWKS_URL, { headers: { Accept: "application/json" } });
        if (!response.ok) throw new Error("key_service_unavailable");
        keys = await response.json() as JsonWebKeySet;
        if (!Array.isArray(keys.keys) || keys.keys.length === 0 || keys.keys.length > 10) {
            throw new Error("invalid_signing_keys");
        }
        maxAge = response.headers.get("Cache-Control")?.match(/max-age=(\d+)/i)?.[1];
    } catch {
        throw new Error("firebase_signing_keys_unavailable");
    }
    cachedKeys = keys;
    cachedUntil = Date.now() + Math.min(Math.max(Number(maxAge ?? 3600), 300), 21_600) * 1000;
    return keys;
}

export async function verifyFirebaseToken(
    token: string,
    projectId: string,
    keyProvider: (force: boolean) => Promise<JsonWebKeySet> = loadKeys,
    nowSeconds = Math.floor(Date.now() / 1000),
): Promise<string> {
    const parts = token.split(".");
    if (parts.length !== 3) throw new Error("invalid_token");
    const header = decodeJson<{ alg?: unknown; kid?: unknown }>(parts[0]);
    const claims = decodeJson<FirebaseClaims>(parts[1]);
    if (header.alg !== "RS256" || typeof header.kid !== "string" ||
        typeof claims.sub !== "string" || claims.sub.length < 1 ||
        claims.sub.length > MAX_UID_LENGTH || claims.aud !== projectId ||
        claims.iss !== `https://securetoken.google.com/${projectId}` ||
        claims.firebase?.sign_in_provider !== "anonymous" ||
        typeof claims.exp !== "number" || !Number.isSafeInteger(claims.exp) || claims.exp <= nowSeconds ||
        typeof claims.iat !== "number" || !Number.isSafeInteger(claims.iat) ||
        claims.iat < nowSeconds - 3600 || claims.iat > nowSeconds + 60 ||
        (claims.nbf !== undefined && (typeof claims.nbf !== "number" || claims.nbf > nowSeconds + 60))) {
        throw new Error("invalid_token_claims");
    }

    let jwk: FirebaseJwk | undefined;
    try {
        jwk = (await keyProvider(false)).keys.find((key) => key.kid === header.kid);
        if (!jwk) jwk = (await keyProvider(true)).keys.find((key) => key.kid === header.kid);
    } catch {
        throw new Error("firebase_signing_keys_unavailable");
    }
    if (!jwk || jwk.kty !== "RSA" || (jwk.alg && jwk.alg !== "RS256") ||
        (jwk.use && jwk.use !== "sig")) {
        throw new Error("unknown_signing_key");
    }
    const key = await crypto.subtle.importKey(
        "jwk", jwk, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["verify"],
    );
    const valid = await crypto.subtle.verify(
        "RSASSA-PKCS1-v1_5",
        key,
        decodeBase64Url(parts[2]),
        new TextEncoder().encode(`${parts[0]}.${parts[1]}`),
    );
    if (!valid) throw new Error("invalid_token_signature");
    return claims.sub;
}

function validId(id: string): boolean {
    return EVENT_ID.test(id);
}

function validPrayerMap(value: unknown): value is Record<string, number> {
    if (!value || typeof value !== "object" || Array.isArray(value)) return false;
    const prayers = value as Record<string, unknown>;
    const keys = Object.keys(prayers);
    if (keys.length < 1 || keys.length > PRAYERS.size ||
        !keys.every((key) => PRAYERS.has(key))) return false;
    const offsets: number[] = [];
    for (const key of ORDERED_PRAYERS) {
        if (!Object.prototype.hasOwnProperty.call(prayers, key)) continue;
        const offset = prayers[key];
        if (typeof offset !== "number" || !Number.isInteger(offset) || offset < 0 || offset > 1440) {
            return false;
        }
        offsets.push(offset);
    }
    return offsets.length === keys.length && offsets[0] === 0 &&
        offsets.every((offset, index) => index === 0 || offset >= offsets[index - 1]);
}

function validateEvent(value: unknown): value is PrayerEvent {
    if (!value || typeof value !== "object" || Array.isArray(value)) return false;
    const event = value as Record<string, unknown>;
    const allowed = [
        "hostId", "title", "startsAt", "prayers", "eventReminderMinutes", "prayerReminders", "cancelled",
    ];
    if (Object.keys(event).length !== allowed.length || Object.keys(event).some((key) => !allowed.includes(key))) {
        return false;
    }
    return typeof event.hostId === "string" && event.hostId.length > 0 && event.hostId.length <= MAX_UID_LENGTH &&
        typeof event.title === "string" && event.title.trim().length > 0 &&
        event.title.length <= MAX_TITLE_LENGTH &&
        typeof event.startsAt === "number" && Number.isSafeInteger(event.startsAt) &&
        event.startsAt > 0 && event.startsAt <= MAX_TIMESTAMP &&
        validPrayerMap(event.prayers) &&
        typeof event.eventReminderMinutes === "number" &&
        [-1, 0, 5, 15, 30, 60].includes(event.eventReminderMinutes) &&
        typeof event.prayerReminders === "boolean" && typeof event.cancelled === "boolean";
}

function sameEvent(left: PrayerEvent, right: PrayerEvent): boolean {
    if (left.hostId !== right.hostId || left.title !== right.title || left.startsAt !== right.startsAt ||
        left.eventReminderMinutes !== right.eventReminderMinutes ||
        left.prayerReminders !== right.prayerReminders || left.cancelled !== right.cancelled) return false;
    return [...PRAYERS].every((key) => (left.prayers[key] ?? null) === (right.prayers[key] ?? null));
}

function limits(env: Env): { requests: number; writes: number; eventCount: number; databaseBytes: number } {
    const bounded = (value: string | undefined, maximum: number, fallback: number): number => {
        const parsed = Number(value);
        return Number.isSafeInteger(parsed) && parsed > 0 ? Math.min(parsed, maximum) : fallback;
    };
    return {
        requests: bounded(env.DAILY_REQUEST_LIMIT, MAX_DAILY_REQUESTS, MAX_DAILY_REQUESTS),
        writes: bounded(env.DAILY_WRITE_LIMIT, MAX_DAILY_WRITES, MAX_DAILY_WRITES),
        eventCount: bounded(env.MAX_EVENTS, MAX_EVENTS, MAX_EVENTS),
        databaseBytes: bounded(env.MAX_DATABASE_BYTES, MAX_DATABASE_BYTES, MAX_DATABASE_BYTES),
    };
}

export class GlobalEvents extends DurableObject<Env> {
    private readonly sql: SqlStorage;

    constructor(ctx: DurableObjectState, env: Env) {
        super(ctx, env);
        this.sql = ctx.storage.sql;
        this.sql.exec(`
            CREATE TABLE IF NOT EXISTS prayer_events (
                id TEXT PRIMARY KEY NOT NULL,
                host_id TEXT NOT NULL,
                event_json TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            );
        `);
        this.sql.exec(`
            CREATE TABLE IF NOT EXISTS daily_usage (
                id INTEGER PRIMARY KEY CHECK (id = 1),
                day TEXT NOT NULL,
                requests INTEGER NOT NULL,
                writes INTEGER NOT NULL
            );
        `);
    }

    async fetch(request: Request): Promise<Response> {
        const uid = request.headers.get("x-authenticated-user");
        if (!uid || uid.length > MAX_UID_LENGTH) return fail(401, "unauthenticated");
        const url = new URL(request.url);
        const match = /^\/v1\/events\/([a-f0-9]{32})$/.exec(url.pathname);
        if (!match) return fail(404, "not_found");
        if (request.method !== "GET" && request.method !== "PUT") return fail(405, "method_not_allowed");

        const id = match[1];
        const write = request.method === "PUT";
        const allowed = this.reserveDailyBudget(write);
        if (!allowed) return fail(429, "daily_limit_reached");

        if (!write) {
            const row = this.sql.exec<{ event_json: string }>(
                "SELECT event_json FROM prayer_events WHERE id = ? LIMIT 1", id,
            ).toArray()[0];
            return row ? json({ event: JSON.parse(row.event_json) }) : json({ missing: true }, 404);
        }

        const contentLength = Number(request.headers.get("content-length") ?? 0);
        if (contentLength > MAX_BODY_BYTES) return fail(413, "request_too_large");
        if (!request.headers.get("content-type")?.toLowerCase().startsWith("application/json")) {
            return fail(415, "json_required");
        }
        let raw: string;
        try {
            raw = await readBoundedBody(request, MAX_BODY_BYTES);
        } catch (error) {
            if (error instanceof Error && error.message === "body_too_large") {
                return fail(413, "request_too_large");
            }
            return fail(400, "invalid_json");
        }
        let body: unknown;
        try {
            body = JSON.parse(raw);
        } catch {
            return fail(400, "invalid_json");
        }
        if (!body || typeof body !== "object" || Array.isArray(body)) return fail(400, "invalid_request");
        const input = body as Record<string, unknown>;
        if (Object.keys(input).length !== 2 ||
            !Object.prototype.hasOwnProperty.call(input, "event") ||
            !Object.prototype.hasOwnProperty.call(input, "expected")) return fail(400, "invalid_request");
        if (!validateEvent(input.event)) return fail(400, "invalid_event");
        const event = input.event;
        if (event.hostId !== uid) return fail(403, "host_mismatch");
        const serialized = JSON.stringify(event);
        const serializedBytes = new TextEncoder().encode(serialized).length;
        if (serializedBytes > MAX_EVENT_BYTES) return fail(413, "event_too_large");

        const timestamp = Date.now();
        const result = this.writeEvent(id, uid, event, input.expected, serialized, serializedBytes, timestamp);
        return result.error ? fail(result.status, result.error) : json({ saved: true });
    }

    private writeEvent(
        id: string,
        uid: string,
        event: PrayerEvent,
        expected: unknown,
        serialized: string,
        serializedBytes: number,
        timestamp: number,
    ): { status: number; error: string | null } {
        const row = this.sql.exec<{ host_id: string; event_json: string }>(
            "SELECT host_id, event_json FROM prayer_events WHERE id = ? LIMIT 1", id,
        ).toArray()[0];
        if (!row) {
            if (expected !== null) return { status: 409, error: "event_changed" };
            if (event.cancelled || event.startsAt <= timestamp) return { status: 400, error: "event_not_future" };
            const count = this.sql.exec<{ count: number }>(
                "SELECT COUNT(*) AS count FROM prayer_events",
            ).one().count;
            if (count >= limits(this.env).eventCount) return { status: 507, error: "storage_limit_reached" };
            const storedBytes = Number(this.sql.exec<{ bytes: number }>(
                "SELECT COALESCE(SUM(length(id) + length(host_id) + " +
                "length(CAST(event_json AS BLOB))), 0) AS bytes " +
                "FROM prayer_events",
            ).one().bytes);
            if (storedBytes + serializedBytes + id.length + uid.length > limits(this.env).databaseBytes) {
                return { status: 507, error: "storage_limit_reached" };
            }
            this.sql.exec(
                "INSERT INTO prayer_events (id, host_id, event_json, created_at, updated_at) VALUES (?, ?, ?, ?, ?)",
                id, uid, serialized, timestamp, timestamp,
            );
            return { status: 200, error: null };
        }

        if (row.host_id !== uid || !validateEvent(expected) || expected.hostId !== uid) {
            return { status: 403, error: "host_mismatch" };
        }
        const current = JSON.parse(row.event_json) as PrayerEvent;
        if (!sameEvent(current, expected) || current.cancelled) {
            return { status: 409, error: "event_changed" };
        }
        const storedBytes = Number(this.sql.exec<{ bytes: number }>(
            "SELECT COALESCE(SUM(length(id) + length(host_id) + " +
            "length(CAST(event_json AS BLOB))), 0) AS bytes " +
            "FROM prayer_events",
        ).one().bytes);
        const oldBytes = new TextEncoder().encode(row.event_json).length;
        if (storedBytes - oldBytes + serializedBytes + id.length + uid.length >
            limits(this.env).databaseBytes) {
            return { status: 507, error: "storage_limit_reached" };
        }
        if (event.cancelled) {
            const unchanged = { ...event, cancelled: false };
            if (!sameEvent(current, unchanged)) return { status: 400, error: "invalid_cancellation" };
        } else if (event.startsAt <= timestamp) {
            return { status: 400, error: "event_not_future" };
        }
        this.sql.exec(
            "UPDATE prayer_events SET event_json = ?, updated_at = ? WHERE id = ?",
            serialized, timestamp, id,
        );
        return { status: 200, error: null };
    }

    private reserveDailyBudget(write: boolean): boolean {
        const today = new Date().toISOString().slice(0, 10);
        const usage = this.sql.exec<{ day: string; requests: number; writes: number }>(
            "SELECT day, requests, writes FROM daily_usage WHERE id = 1",
        ).toArray()[0];
        let requests = 0;
        let writes = 0;
        if (usage?.day === today) {
            requests = Number(usage.requests);
            writes = Number(usage.writes);
        } else {
            this.sql.exec(
                "INSERT INTO daily_usage (id, day, requests, writes) VALUES (1, ?, 0, 0) " +
                "ON CONFLICT(id) DO UPDATE SET day = excluded.day, requests = 0, writes = 0",
                today,
            );
        }
        const maximum = limits(this.env);
        if (requests >= maximum.requests || (write && writes >= maximum.writes)) return false;
        this.sql.exec(
            "UPDATE daily_usage SET requests = requests + 1, writes = writes + ? WHERE id = 1",
            write ? 1 : 0,
        );
        return true;
    }
}

async function readBoundedBody(request: Request, maximum: number): Promise<string> {
    if (!request.body) throw new Error("missing_body");
    const reader = request.body.getReader();
    const decoder = new TextDecoder();
    let bytes = 0;
    let text = "";
    while (true) {
        const part = await reader.read();
        if (part.done) break;
        bytes += part.value.byteLength;
        if (bytes > maximum) {
            await reader.cancel();
            throw new Error("body_too_large");
        }
        text += decoder.decode(part.value, { stream: true });
    }
    return text + decoder.decode();
}

export function createWorker(
    authenticate: typeof verifyFirebaseToken = verifyFirebaseToken,
) {
    return {
        async fetch(request: Request, env: Env): Promise<Response> {
            const url = new URL(request.url);
            const match = /^\/v1\/events\/([a-f0-9]{32})$/.exec(url.pathname);
            if (!match) return fail(404, "not_found");
            if (request.method !== "GET" && request.method !== "PUT") return fail(405, "method_not_allowed");
            const authorization = request.headers.get("Authorization");
            const token = authorization?.match(/^Bearer ([A-Za-z0-9._-]+)$/)?.[1];
            if (!token || token.length > 8_192 ||
                !env.FIREBASE_PROJECT_ID || env.FIREBASE_PROJECT_ID.startsWith("replace-")) {
                return fail(401, "unauthenticated");
            }
            let uid: string;
            try {
                uid = await authenticate(token, env.FIREBASE_PROJECT_ID);
            } catch (error) {
                if (error instanceof Error && error.message === "firebase_signing_keys_unavailable") {
                    return fail(503, "authentication_temporarily_unavailable");
                }
                return fail(401, "invalid_firebase_token");
            }
            const id = env.EVENTS.idFromName("global-prayer-events-quota-v1");
            const stub = env.EVENTS.get(id);
            const headers = new Headers(request.headers);
            headers.delete("Authorization");
            headers.delete("x-authenticated-user");
            headers.set("x-authenticated-user", uid);
            return stub.fetch(new Request(request, { headers }));
        },
    };
}

export default createWorker();
