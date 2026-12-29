-- Invite links. Anyone signed in who has the link can join the room until the link expires.
-- One link can be used by many people, so the owner can send the same link to the whole group.

CREATE TABLE room_invites (
    id         uuid        PRIMARY KEY,

    -- Deleting a room or the inviter's profile deletes the invites that point at it.
    room_id    uuid        NOT NULL REFERENCES study_rooms (id) ON DELETE CASCADE,
    invited_by uuid        NOT NULL REFERENCES profiles (id) ON DELETE CASCADE,

    -- The SHA-256 hash of the token in the link, never the token itself.
    -- Someone who can read this table still can't use it to join rooms.
    token_hash text        NOT NULL,

    -- The role people get when they join with this link.
    role       text        NOT NULL,

    created_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL,

    CONSTRAINT room_invites_token_hash_key UNIQUE (token_hash),

    -- A link can never make someone an owner.
    CONSTRAINT room_invites_role_check CHECK (role IN ('EDITOR', 'VIEWER')),

    CONSTRAINT room_invites_expiry_check CHECK (expires_at > created_at)
);

-- Makes "delete every invite for this room" fast.
CREATE INDEX room_invites_room_id_idx ON room_invites (room_id);
