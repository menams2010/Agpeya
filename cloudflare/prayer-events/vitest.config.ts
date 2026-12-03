import { cloudflareTest } from "@cloudflare/vitest-plugin";
import { defineConfig } from "vitest/config";

export default defineConfig({
    plugins: [
        cloudflareTest({
            wrangler: { configPath: "./wrangler.jsonc" },
            miniflare: {
                bindings: {
                    FIREBASE_PROJECT_ID: "test-agpeya-project",
                    DAILY_REQUEST_LIMIT: "40",
                    DAILY_WRITE_LIMIT: "12",
                    MAX_EVENTS: "100",
                    MAX_DATABASE_BYTES: "2048",
                },
            },
        }),
    ],
    test: {
        include: ["test/**/*.test.ts"],
        fileParallelism: false,
        testTimeout: 30_000,
    },
});
