import { create } from "zustand";

import type { Annotation, AnnotationChanges } from "@/lib/realtime/messages";

// Every annotation on the open document, from this browser and from everyone else.
// Kept in the order they were drawn, so later strokes are painted on top of earlier ones.

type AnnotationState = {
  annotations: Annotation[];

  replaceAll: (annotations: Annotation[]) => void;
  addAnnotation: (annotation: Annotation) => void;
  updateAnnotation: (annotationId: string, changes: AnnotationChanges) => void;
  removeAnnotation: (annotationId: string) => void;
};

export const useAnnotationStore = create<AnnotationState>()((set) => ({
  annotations: [],

  replaceAll: (annotations) => {
    set({ annotations: annotations });
  },

  // If an annotation with the same ID is already here (for example it arrived both in the
  // welcome snapshot and as a live message), the newer copy replaces it instead of being added twice.
  addAnnotation: (annotation) => {
    set((state) => {
      const otherAnnotations = state.annotations.filter((existing) => existing.id !== annotation.id);
      return { annotations: [...otherAnnotations, annotation] };
    });
  },

  updateAnnotation: (annotationId, changes) => {
    set((state) => {
      const updatedAnnotations = state.annotations.map((existing) => {
        if (existing.id !== annotationId) {
          return existing;
        }
        return { ...existing, ...changes };
      });
      return { annotations: updatedAnnotations };
    });
  },

  removeAnnotation: (annotationId) => {
    set((state) => ({
      annotations: state.annotations.filter((existing) => existing.id !== annotationId),
    }));
  },
}));
