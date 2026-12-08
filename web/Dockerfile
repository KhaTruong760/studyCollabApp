# Builds the Next.js app into a small production image.
# Uses Next.js "standalone" output (see next.config.ts), which bundles only the files the server needs.

# ---- Dependencies stage: install packages from the lockfile ----
FROM node:22-alpine AS deps
WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci

# ---- Build stage: create the production build ----
FROM node:22-alpine AS build
WORKDIR /app

ENV NEXT_TELEMETRY_DISABLED=1

COPY --from=deps /app/node_modules ./node_modules
COPY . .
RUN npm run build

# ---- Run stage: only the standalone server, static files and public assets ----
FROM node:22-alpine
WORKDIR /app

ENV NODE_ENV=production
ENV NEXT_TELEMETRY_DISABLED=1
# Listen on all network interfaces so the app is reachable from outside the container.
ENV HOSTNAME=0.0.0.0
ENV PORT=3000

# Run as a normal user instead of root.
RUN addgroup -S app && adduser -S app -G app
USER app

COPY --from=build --chown=app:app /app/public ./public
COPY --from=build --chown=app:app /app/.next/standalone ./
COPY --from=build --chown=app:app /app/.next/static ./.next/static

EXPOSE 3000

CMD ["node", "server.js"]
