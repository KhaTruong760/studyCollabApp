# web

Next.js (App Router, TypeScript) frontend. UI only: it calls the Spring API with the user's Cognito access token and never talks to the database directly.

## Layout

```
src/
├── app/
│   ├── (auth)/sign-in/                              Sign-in and sign-up screens
│   ├── (app)/rooms/                                 Room list
│   ├── (app)/rooms/[roomId]/                        Room overview: materials, questions, tasks
│   ├── (app)/rooms/[roomId]/documents/[documentId]/ Document editor (PDF + annotation layer)
│   └── invite/[token]/                              Accept an invite link
├── components/
│   ├── ui/            shadcn/ui components
│   └── layout/        App shell, top bar, sidebars
├── features/
│   ├── editor/        Editor layout, toolbar, page navigation, zoom
│   ├── annotations/   PDF.js rendering, SVG overlay, pen/highlighter tools
│   ├── rooms/         Room and membership screens, invites
│   ├── materials/     Upload flow and document list
│   ├── questions/     Unresolved questions and question → task flow
│   └── notes/         Tiptap shared notes
├── lib/
│   ├── api/           Generated OpenAPI client and fetch wrapper
│   ├── realtime/      WebSocket client: reconnect, revision catch-up, Zod message schemas
│   └── auth/          Cognito session and token helpers
└── stores/            Zustand stores (active tool, presence, pending ops)

public/                Static assets
e2e/                   Playwright tests (two-browser collaboration, access control)
```
