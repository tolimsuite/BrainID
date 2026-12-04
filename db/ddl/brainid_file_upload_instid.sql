ALTER TABLE brainid_file_upload ADD COLUMN IF NOT EXISTS instid VARCHAR(64);

CREATE INDEX IF NOT EXISTS idx_brainid_file_upload_instid
    ON brainid_file_upload (instid);
