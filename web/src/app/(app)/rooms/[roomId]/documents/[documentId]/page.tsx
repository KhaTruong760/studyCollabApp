import { Suspense } from "react";

import { DocumentViewer } from "@/features/editor/document-viewer";

// Week 2 prototype: every document shows the same sample PDF from web/public.
// Week 4 replaces this with the uploaded file for this documentId.
const SAMPLE_PDF_URL = "/sample.pdf";

// /rooms/:roomId/documents/:documentId
// Room members who open the same document see each other's drawings and cursors.
export default function DocumentPage({ params }: PageProps<"/rooms/[roomId]/documents/[documentId]">) {
  return (
    // The URL params are only known when a request arrives, so Next.js needs a
    // <Suspense> fallback to show while it reads them.
    <Suspense fallback={<p className="p-8 text-center text-muted-foreground">Loading…</p>}>
      {params.then((resolvedParams) => (
        <DocumentViewer
          roomId={resolvedParams.roomId}
          documentId={resolvedParams.documentId}
          pdfUrl={SAMPLE_PDF_URL}
        />
      ))}
    </Suspense>
  );
}
