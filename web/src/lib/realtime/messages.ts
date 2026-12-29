import { z } from "zod";

// The WebSocket message protocol between the browser and the realtime server.
//
// Every message is a JSON object with a "type" field. Client messages are sent by the
// browser; server messages are sent by the server. The server code that handles these
// lives in server/src/main/java/com/studycollab/realtime/AnnotationSocketHandler.java.
//
// Positions are page-relative: x and y go from 0 (left/top edge of the page) to 1
// (right/bottom edge). That way an annotation lands on the same spot of the page no
// matter how big the page is drawn on each person's screen.

// ---- Building blocks ----

const pageRelativeNumber = z.number().min(0).max(1);

// One point of a freehand line: [x, y].
export const pointSchema = z.tuple([pageRelativeNumber, pageRelativeNumber]);

export const annotationKindSchema = z.enum(["stroke", "highlight"]);

export const annotationSchema = z.object({
  id: z.string().min(1),
  kind: annotationKindSchema,
  // Pages are numbered from 1, like in a PDF viewer.
  page: z.number().int().min(1),
  color: z.string().regex(/^#[0-9a-fA-F]{6}$/),
  // Line thickness as a fraction of the page width.
  size: z.number().positive().max(0.1),
  points: z.array(pointSchema).min(1).max(5000),
});

// The fields an update may change. Every field is optional.
export const annotationChangesSchema = annotationSchema
  .pick({ color: true, size: true, points: true })
  .partial();

export const participantSchema = z.object({
  userId: z.string(),
  name: z.string(),
  color: z.string(),
});

// What this person may do in the room. Matches RoomRole in the server code.
export const roomRoleSchema = z.enum(["VIEWER", "EDITOR", "OWNER"]);

// ---- Messages the browser sends ----

// Every change to an annotation carries an operation ID (opId), unique per change.
// Week 4 uses it on the server to ignore a change that was accidentally sent twice.

export const cursorMoveMessageSchema = z.object({
  type: z.literal("cursor_move"),
  page: z.number().int().min(1),
  x: pageRelativeNumber,
  y: pageRelativeNumber,
});

export const cursorLeaveMessageSchema = z.object({
  type: z.literal("cursor_leave"),
});

export const createAnnotationMessageSchema = z.object({
  type: z.literal("create_annotation"),
  opId: z.string().min(1),
  annotation: annotationSchema,
});

export const updateAnnotationMessageSchema = z.object({
  type: z.literal("update_annotation"),
  opId: z.string().min(1),
  annotationId: z.string().min(1),
  changes: annotationChangesSchema,
});

export const deleteAnnotationMessageSchema = z.object({
  type: z.literal("delete_annotation"),
  opId: z.string().min(1),
  annotationId: z.string().min(1),
});

export const clientMessageSchema = z.discriminatedUnion("type", [
  cursorMoveMessageSchema,
  cursorLeaveMessageSchema,
  createAnnotationMessageSchema,
  updateAnnotationMessageSchema,
  deleteAnnotationMessageSchema,
]);

// ---- Messages the server sends ----

// Sent once, right after connecting.
export const welcomeMessageSchema = z.object({
  type: z.literal("welcome"),
  you: participantSchema,
  role: roomRoleSchema,
  // Everyone connected to this document, including you.
  participants: z.array(participantSchema),
  // Everything drawn on this document so far.
  annotations: z.array(annotationSchema),
});

export const participantJoinedMessageSchema = z.object({
  type: z.literal("participant_joined"),
  participant: participantSchema,
});

export const participantLeftMessageSchema = z.object({
  type: z.literal("participant_left"),
  userId: z.string(),
});

export const cursorMovedMessageSchema = z.object({
  type: z.literal("cursor_moved"),
  userId: z.string(),
  page: z.number().int().min(1),
  x: pageRelativeNumber,
  y: pageRelativeNumber,
});

export const cursorLeftMessageSchema = z.object({
  type: z.literal("cursor_left"),
  userId: z.string(),
});

export const annotationCreatedMessageSchema = z.object({
  type: z.literal("annotation_created"),
  opId: z.string(),
  userId: z.string(),
  annotation: annotationSchema,
});

export const annotationUpdatedMessageSchema = z.object({
  type: z.literal("annotation_updated"),
  opId: z.string(),
  userId: z.string(),
  annotationId: z.string(),
  changes: annotationChangesSchema,
});

export const annotationDeletedMessageSchema = z.object({
  type: z.literal("annotation_deleted"),
  opId: z.string(),
  userId: z.string(),
  annotationId: z.string(),
});

// Sent when the room's owner changes our role while we are connected.
export const roleChangedMessageSchema = z.object({
  type: z.literal("role_changed"),
  role: roomRoleSchema,
});

export const errorMessageSchema = z.object({
  type: z.literal("error"),
  message: z.string(),
});

export const serverMessageSchema = z.discriminatedUnion("type", [
  welcomeMessageSchema,
  participantJoinedMessageSchema,
  participantLeftMessageSchema,
  cursorMovedMessageSchema,
  cursorLeftMessageSchema,
  annotationCreatedMessageSchema,
  annotationUpdatedMessageSchema,
  annotationDeletedMessageSchema,
  roleChangedMessageSchema,
  errorMessageSchema,
]);

// ---- TypeScript types, generated from the schemas above ----

export type Point = z.infer<typeof pointSchema>;
export type AnnotationKind = z.infer<typeof annotationKindSchema>;
export type Annotation = z.infer<typeof annotationSchema>;
export type AnnotationChanges = z.infer<typeof annotationChangesSchema>;
export type Participant = z.infer<typeof participantSchema>;
export type RoomRole = z.infer<typeof roomRoleSchema>;
export type ClientMessage = z.infer<typeof clientMessageSchema>;
export type ServerMessage = z.infer<typeof serverMessageSchema>;
