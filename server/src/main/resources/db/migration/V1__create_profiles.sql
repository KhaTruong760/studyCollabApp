-- One row per person who has signed in at least once.
--
-- Cognito owns the login (email, password, verification). This table owns everything
-- the app shows about a person: their handle and display name.
--
-- Other tables (room members, friendships, tasks) point at profiles.id, not at the Cognito ID,
-- so the rest of the schema does not depend on which login provider we use.

CREATE TABLE profiles (
    id           uuid        PRIMARY KEY,

    -- The "sub" claim from the Cognito token. It never changes, even if the user changes their email.
    cognito_sub  text        NOT NULL,

    -- The unique name shown as @handle and used in user search.
    -- Stored in lowercase only, so "Alice" and "alice" can never both exist.
    handle       text        NOT NULL,

    -- The free-form name shown on avatars and member lists. Does not need to be unique.
    display_name text        NOT NULL,

    created_at   timestamptz NOT NULL,
    updated_at   timestamptz NOT NULL,

    CONSTRAINT profiles_cognito_sub_key UNIQUE (cognito_sub),
    CONSTRAINT profiles_handle_key UNIQUE (handle),

    -- 3 to 30 characters: lowercase letters, digits and underscores.
    CONSTRAINT profiles_handle_format CHECK (handle ~ '^[a-z0-9_]{3,30}$'),

    -- Not empty after trimming spaces, and at most 50 characters.
    CONSTRAINT profiles_display_name_length CHECK (
        char_length(btrim(display_name)) >= 1
        AND char_length(display_name) <= 50
    )
);
