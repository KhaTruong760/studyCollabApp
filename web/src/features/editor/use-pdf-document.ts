"use client";

import { useEffect, useState } from "react";
import type { PDFDocumentLoadingTask, PDFDocumentProxy, PDFPageProxy } from "pdfjs-dist";

type PdfDocumentResult = {
  pdfDocument: PDFDocumentProxy | null;
  errorMessage: string | null;
};

// Downloads and opens a PDF file with pdf.js.
export function usePdfDocument(url: string): PdfDocumentResult {
  const [pdfDocument, setPdfDocument] = useState<PDFDocumentProxy | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  useEffect(() => {
    // Set to true when the component goes away or the URL changes, so a slow load
    // that finishes late does not overwrite newer state.
    let isCancelled = false;
    let loadingTask: PDFDocumentLoadingTask | null = null;

    async function loadDocument() {
      // pdf.js only works in the browser, so it is loaded here rather than imported at the top
      // of the file (which would also run during server rendering).
      const pdfjs = await import("pdfjs-dist");

      // pdf.js reads PDFs in a background "worker" thread so the page does not freeze.
      // This tells it where the worker script is.
      pdfjs.GlobalWorkerOptions.workerSrc = new URL(
        "pdfjs-dist/build/pdf.worker.min.mjs",
        import.meta.url,
      ).toString();

      if (isCancelled) {
        return;
      }

      loadingTask = pdfjs.getDocument({ url: url });
      try {
        const loadedDocument = await loadingTask.promise;
        if (!isCancelled) {
          setPdfDocument(loadedDocument);
        }
      } catch (error) {
        if (!isCancelled) {
          console.error("Could not open the PDF", error);
          setErrorMessage("This document could not be opened.");
        }
      }
    }

    loadDocument();

    return () => {
      isCancelled = true;
      // Do not keep a reference to a document that is about to be destroyed. Next.js can hide
      // this page and show it again later with its old state, and a destroyed document crashes
      // when it is used.
      setPdfDocument(null);
      if (loadingTask !== null) {
        // Frees the worker and the memory used by the document.
        loadingTask.destroy();
      }
    };
  }, [url]);

  return { pdfDocument, errorMessage };
}

// Loads one page of an open PDF. Pages are numbered from 1.
export function usePdfPage(pdfDocument: PDFDocumentProxy | null, pageNumber: number): PDFPageProxy | null {
  const [pdfPage, setPdfPage] = useState<PDFPageProxy | null>(null);

  useEffect(() => {
    if (pdfDocument === null) {
      return;
    }

    let isCancelled = false;

    async function loadPage(openDocument: PDFDocumentProxy) {
      try {
        const loadedPage = await openDocument.getPage(pageNumber);
        if (!isCancelled) {
          setPdfPage(loadedPage);
        }
      } catch (error) {
        if (!isCancelled) {
          console.error("Could not load the PDF page", error);
        }
      }
    }

    loadPage(pdfDocument);

    return () => {
      isCancelled = true;
    };
  }, [pdfDocument, pageNumber]);

  // When the document closes or changes, forget the page that belonged to it.
  // This is a separate effect so that changing pages keeps the old page visible until the new
  // one is ready.
  useEffect(() => {
    return () => {
      setPdfPage(null);
    };
  }, [pdfDocument]);

  return pdfPage;
}
