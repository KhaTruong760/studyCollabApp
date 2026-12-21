-- Study rooms and who belongs to them.
--
-- Membership is the only thing that gives access to a room. Every member has exactly one role:
--   owner:  everything an editor can do, plus renaming the room and managing members. One per room.
--   editor: can upload, annotate and edit tasks.
--   viewer: can only look.

CREATE TABLE study_rooms (
    id         uuid        PRIMARY KEY,
    name       text        NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,

    -- Not empty after trimming spaces, and at most 80 characters.
    CONSTRAINT study_rooms_name_length CHECK (
        char_length(btrim(name)) >= 1
        AND char_length(name) <= 80
    )
);

CREATE TABLE room_members (
    id         uuid        PRIMARY KEY,

    -- Deleting a room or a profile deletes the memberships that point at it.
    room_id    uuid        NOT NULL REFERENCES study_rooms (id) ON DELETE CASCADE,
    profile_id uuid        NOT NULL REFERENCES profiles (id) ON DELETE CASCADE,

    role       text        NOT NULL,
    joined_at  timestamptz NOT NULL,

    -- A person can be in a room only once.
    CONSTRAINT room_members_room_profile_key UNIQUE (room_id, profile_id),

    -- Matches the RoomRole enum in the Java code.
    CONSTRAINT room_members_role_check CHECK (role IN ('OWNER', 'EDITOR', 'VIEWER'))
);

-- At most one owner per room. The index only covers owner rows, so it allows any number of editors and viewers.
CREATE UNIQUE INDEX room_members_one_owner_per_room ON room_members (room_id) WHERE role = 'OWNER';

-- Makes "which rooms am I in?" fast. Lookups by room already use the unique constraint above.
CREATE INDEX room_members_profile_id_idx ON room_members (profile_id);
