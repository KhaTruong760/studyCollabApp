"use client";

import { useRef, useState } from "react";
import type { PDFPageProxy } from "pdfjs-dist";

import { StatusBar } from "@/components/layout/status-bar";
import { AnnotationLayer } from "@/features/annotations/annotation-layer";
import { LiveCursors } from "@/features/annotations/live-cursors";
import { PdfPage } from "@/features/annotations/pdf-page";
import type { Annotation, Point } from "@/lib/realtime/messages";
import { useAnnotationStore } from "@/stores/annotation-store";
import { useConnectionStore } from "@/stores/connection-store";
import { usePresenceStore } from "@/stores/presence-store";

import { EditorToolbar } from "./editor-toolbar";
import { PageNavigation } from "./page-navigation";
import { ParticipantList } from "./participant-list";
import { useDocumentSocket } from "./use-document-socket";
import { usePdfDocument, usePdfPage } from "./use-pdf-document";
import { ViewOnlyBadge } from "./view-only-badge";
import { ZoomControls } from "./zoom-controls";

// Page width in CSS pixels at 100% zoom.
const PAGE_WIDTH_AT_FULL_ZOOM = 800;

// Send our cursor position at most this often. Mice report movement up to hundreds of times a
// second, which would flood the server; 20 updates a second still looks smooth to others.
const CURSOR_SEND_INTERVAL_MILLISECONDS = 50;

type DocumentViewerProps = {
  roomId: string;
  documentId: string;
  pdfUrl: string;
};

// The centre of the room: toolbar, the PDF page with its annotation layer and live cursors,
// and the connection status.
export function DocumentViewer({ roomId, documentId, pdfUrl }: DocumentViewerProps) {
  const { pdfDocument, errorMessage } = usePdfDocument(pdfUrl);
  const [pageNumber, setPageNumber] = useState(1);
  const [zoom, setZoom] = useState(1);
  const pdfPage = usePdfPage(pdfDocument, pageNumber);

  const sendMessage = useDocumentSocket(roomId, documentId);
  const connectionStatus = useConnectionStore((state) => state.status);
  const addAnnotation = useAnnotationStore((state) => state.addAnnotation);
  const myRole = usePresenceStore((state) => state.myRole);
  // False until the server has told us our role. The server checks the role on every edit too;
  // this only stops people drawing lines that would be rejected.
  const canEdit = myRole === "EDITOR" || myRole === "OWNER";
  const lastCursorSentAt = useRef(0);

  function handleAnnotationCreated(annotation: Annotation) {
    // Show the line straight away, without waiting for the server ("optimistic update").
    addAnnotation(annotation);
    sendMessage({
      type: "create_annotation",
      opId: crypto.randomUUID(),
      annotation: annotation,
    });
  }

  function handleCursorMove(point: Point) {
    if (pdfPage === null) {
      return;
    }
    const now = Date.now();
    const timeSinceLastSend = now - lastCursorSentAt.current;
    if (timeSinceLastSend < CURSOR_SEND_INTERVAL_MILLISECONDS) {
      return;
    }
    lastCursorSentAt.current = now;
    sendMessage({ type: "cursor_move", page: pdfPage.pageNumber, x: point[0], y: point[1] });
  }

  function handleCursorLeave() {
    sendMessage({ type: "cursor_leave" });
  }

  let pageCount = 1;
  if (pdfDocument !== null) {
    pageCount = pdfDocument.numPages;
  }

  return (
    <div className="flex h-screen flex-col">
      <header className="flex flex-wrap items-center justify-between gap-4 border-b px-4 py-2">
        {myRole === "VIEWER" ? <ViewOnlyBadge /> : <EditorToolbar />}
        <div className="flex items-center gap-4">
          <PageNavigation pageNumber={pageNumber} pageCount={pageCount} onPageChange={setPageNumber} />
          <ZoomControls zoom={zoom} onZoomChange={setZoom} />
        </div>
        <ParticipantList />
      </header>

      <main className="flex-1 overflow-auto bg-muted p-6">
        {errorMessage !== null && <p className="text-center text-destructive">{errorMessage}</p>}

        {errorMessage === null && pdfPage === null && (
          <p className="text-center text-muted-foreground">Loading document…</p>
        )}

        {pdfPage !== null && (
          <PageWithAnnotations
            pdfPage={pdfPage}
            zoom={zoom}
            canEdit={canEdit}
            onAnnotationCreated={handleAnnotationCreated}
            onCursorMove={handleCursorMove}
            onCursorLeave={handleCursorLeave}
          />
        )}
      </main>

      <StatusBar connectionStatus={connectionStatus} />
    </div>
  );
}

type PageWithAnnotationsProps = {
  pdfPage: PDFPageProxy;
  zoom: number;
  canEdit: boolean;
  onAnnotationCreated: (annotation: Annotation) => void;
  onCursorMove: (point: Point) => void;
  onCursorLeave: () => void;
};

// Stacks three layers of exactly the same size on top of each other:
// 1. the PDF page (canvas), 2. the annotations (SVG), 3. other people's cursors.
function PageWithAnnotations({
  pdfPage,
  zoom,
  canEdit,
  onAnnotationCreated,
  onCursorMove,
  onCursorLeave,
}: PageWithAnnotationsProps) {
  // Keep the page's real shape: work out the height from the width.
  const naturalSize = pdfPage.getViewport({ scale: 1 });
  const pageWidth = PAGE_WIDTH_AT_FULL_ZOOM * zoom;
  const pageHeight = naturalSize.height * (pageWidth / naturalSize.width);

  return (
    <div className="relative mx-auto bg-white shadow-md" style={{ width: pageWidth, height: pageHeight }}>
      <PdfPage page={pdfPage} width={pageWidth} height={pageHeight} />
      <AnnotationLayer
        pageNumber={pdfPage.pageNumber}
        width={pageWidth}
        height={pageHeight}
        canEdit={canEdit}
        onAnnotationCreated={onAnnotationCreated}
        onCursorMove={onCursorMove}
        onCursorLeave={onCursorLeave}
      />
      <LiveCursors pageNumber={pdfPage.pageNumber} width={pageWidth} height={pageHeight} />
    </div>
  );
}
