"use client";

import { useEffect, useRef } from "react";
import type { PDFPageProxy } from "pdfjs-dist";

type PdfPageProps = {
  page: PDFPageProxy;
  // Size the page is shown at on screen, in CSS pixels.
  width: number;
  height: number;
};

// Draws one PDF page onto a <canvas> using pdf.js.
export function PdfPage({ page, width, height }: PdfPageProps) {
  const canvasRef = useRef<HTMLCanvasElement>(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (canvas === null) {
      return;
    }

    // High-resolution ("retina") screens have 2 or more real pixels per CSS pixel.
    // Drawing at that density keeps the text sharp instead of blurry.
    const pixelRatio = window.devicePixelRatio || 1;
    const viewportAtNaturalSize = page.getViewport({ scale: 1 });
    const scale = (width / viewportAtNaturalSize.width) * pixelRatio;
    const viewport = page.getViewport({ scale: scale });

    canvas.width = Math.floor(viewport.width);
    canvas.height = Math.floor(viewport.height);

    const renderTask = page.render({ canvas: canvas, viewport: viewport });
    renderTask.promise.catch((error: unknown) => {
      // Cancelling happens on purpose when the page or zoom changes mid-render, so it is not an error.
      const wasCancelled = error instanceof Error && error.name === "RenderingCancelledException";
      if (!wasCancelled) {
        console.error("Could not draw the PDF page", error);
      }
    });

    // If the page or zoom changes before drawing finishes, stop the old drawing first.
    return () => {
      renderTask.cancel();
    };
  }, [page, width]);

  return <canvas ref={canvasRef} className="block" style={{ width: width, height: height }} />;
}
