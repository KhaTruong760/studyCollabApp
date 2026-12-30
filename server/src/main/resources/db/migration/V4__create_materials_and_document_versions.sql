-- The documents in a room, and the uploaded files behind them.
--
-- A material is what people see in the documents list. The files are document versions:
-- replacing a file adds a new version, and annotations stay on the version they were drawn on.
--
-- The files themselves are in S3. A row is only added here once an upload is finished and checked.

CREATE TABLE materials (
    id          uuid        PRIMARY KEY,

    -- Deleting a room deletes its documents. The files in S3 have to be deleted separately.
    room_id     uuid        NOT NULL REFERENCES study_rooms (id) ON DELETE CASCADE,

    title       text        NOT NULL,

    -- Empty if that person's profile was deleted. The document belongs to the room, so it stays.
    uploaded_by uuid        REFERENCES profiles (id) ON DELETE SET NULL,

    created_at  timestamptz NOT NULL,
    updated_at  timestamptz NOT NULL,

    -- Not empty after trimming spaces, and at most 200 characters.
    CONSTRAINT materials_title_length CHECK (
        char_length(btrim(title)) >= 1
        AND char_length(title) <= 200
    )
);

-- Makes "list the documents in this room" fast.
CREATE INDEX materials_room_id_idx ON materials (room_id);

CREATE TABLE document_versions (
    id                uuid        PRIMARY KEY,

    material_id       uuid        NOT NULL REFERENCES materials (id) ON DELETE CASCADE,

    -- 1 for the first upload, 2 for the file that replaced it, and so on.
    version_number    integer     NOT NULL,

    -- Where the file is in the S3 bucket.
    storage_key       text        NOT NULL,

    content_type      text        NOT NULL,
    size_bytes        bigint      NOT NULL,

    -- The SHA-256 checksum of the file, as 64 lowercase hex characters.
    checksum_sha256   text        NOT NULL,

    -- Empty if that person's profile was deleted.
    uploaded_by       uuid        REFERENCES profiles (id) ON DELETE SET NULL,

    -- How far the background worker is with this file:
    --   PROCESSING: waiting for the worker, or being worked on.
    --   READY:      the page count and thumbnail are filled in.
    --   FAILED:     the worker could not read the file.
    processing_status text        NOT NULL,

    -- Filled in by the worker, so both are empty at first.
    page_count        integer,
    thumbnail_key     text,

    -- Goes up by 1 for every saved annotation change on this version. 0 means nothing was drawn yet.
    current_revision  bigint      NOT NULL DEFAULT 0,

    created_at        timestamptz NOT NULL,

    -- Two uploads at the same moment can't both become version 2.
    CONSTRAINT document_versions_material_version_key UNIQUE (material_id, version_number),

    -- Finishing the same upload twice can't create two versions.
    CONSTRAINT document_versions_storage_key_key UNIQUE (storage_key),

    CONSTRAINT document_versions_version_number_check CHECK (version_number >= 1),
    CONSTRAINT document_versions_content_type_check CHECK (
        content_type IN ('application/pdf', 'image/png', 'image/jpeg')
    ),
    CONSTRAINT document_versions_size_check CHECK (size_bytes > 0),
    CONSTRAINT document_versions_checksum_format CHECK (checksum_sha256 ~ '^[0-9a-f]{64}$'),
    CONSTRAINT document_versions_status_check CHECK (processing_status IN ('PROCESSING', 'READY', 'FAILED')),
    CONSTRAINT document_versions_page_count_check CHECK (page_count >= 1),
    CONSTRAINT document_versions_current_revision_check CHECK (current_revision >= 0),

    -- A version is only ready once the worker has filled in its results.
    CONSTRAINT document_versions_ready_check CHECK (
        processing_status <> 'READY'
        OR (page_count IS NOT NULL AND thumbnail_key IS NOT NULL)
    )
);
