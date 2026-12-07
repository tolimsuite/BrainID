ALTER TABLE brainid_roles ADD COLUMN IF NOT EXISTS parentid varchar(45) DEFAULT NULL;
ALTER TABLE brainid_roles ADD COLUMN IF NOT EXISTS codepath varchar(1000) DEFAULT NULL;

CREATE INDEX IF NOT EXISTS idx_brainid_roles_parentid
    ON brainid_roles (parentid);

CREATE INDEX IF NOT EXISTS idx_brainid_roles_codepath
    ON brainid_roles (instid, codepath);

CREATE INDEX IF NOT EXISTS idx_brainid_role_member_roleid_type
    ON brainid_role_member (roleid, type);

UPDATE brainid_roles
SET codepath = '/' || id || '/'
WHERE codepath IS NULL;