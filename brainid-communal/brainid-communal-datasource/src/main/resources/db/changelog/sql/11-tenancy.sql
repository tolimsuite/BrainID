ALTER TABLE brainid_groups ADD COLUMN IF NOT EXISTS parentid varchar(45) DEFAULT NULL;
ALTER TABLE brainid_groups ADD COLUMN IF NOT EXISTS codepath varchar(1000) DEFAULT NULL;

CREATE INDEX IF NOT EXISTS idx_brainid_groups_parentid
    ON brainid_groups (parentid);

CREATE INDEX IF NOT EXISTS idx_brainid_groups_codepath
    ON brainid_groups (instid, codepath);

UPDATE brainid_groups
SET codepath = '/' || id || '/'
WHERE codepath IS NULL;