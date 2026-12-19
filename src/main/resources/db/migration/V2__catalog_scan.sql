CREATE TABLE catalog_scan (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    scope jsonb NOT NULL,
    scanned_at timestamptz NOT NULL,
    status text NOT NULL CHECK (status IN ('COMPLETE','PARTIAL','FAILED')),
    object_count integer NOT NULL,
    field_count integer NOT NULL,
    snapshot jsonb,
    CHECK ((status = 'FAILED') = (snapshot IS NULL))
);
CREATE INDEX catalog_scan_latest ON catalog_scan (id DESC);
