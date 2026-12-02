import path from "node:path"
import { defineConfig } from "vitest/config"

// Unit and component tests. Playwright end-to-end tests live in e2e/ and are not run by Vitest.
export default defineConfig({
  esbuild: {
    // Use React's automatic JSX runtime, so test files do not need to import React.
    jsx: "automatic",
  },
  resolve: {
    alias: {
      // Same "@/..." import alias as tsconfig.json.
      "@": path.resolve(__dirname, "src"),
    },
  },
  test: {
    environment: "jsdom",
    include: ["src/**/*.test.{ts,tsx}"],
  },
})
