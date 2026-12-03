ALTER TABLE brainid_apps
    ADD COLUMN IF NOT EXISTS accessmode varchar(20) NOT NULL DEFAULT 'OPEN';

ALTER TABLE brainid_apps
    ADD COLUMN IF NOT EXISTS datadefault varchar(20) NOT NULL DEFAULT 'ALL';

ALTER TABLE brainid_apps
    ALTER COLUMN accessmode SET DEFAULT 'OPEN';

ALTER TABLE brainid_apps
    ALTER COLUMN datadefault SET DEFAULT 'ALL';

UPDATE brainid_apps
SET accessmode = 'OPEN'
WHERE accessmode IS NULL;

UPDATE brainid_apps
SET datadefault = 'ALL'
WHERE datadefault IS NULL;

ALTER TABLE brainid_apps
    ALTER COLUMN accessmode SET NOT NULL;

ALTER TABLE brainid_apps
    ALTER COLUMN datadefault SET NOT NULL;

ALTER TABLE brainid_access
    ADD COLUMN IF NOT EXISTS subject_type varchar(20);

ALTER TABLE brainid_access
    ADD COLUMN IF NOT EXISTS subject_id varchar(45);

ALTER TABLE brainid_access
    ADD COLUMN IF NOT EXISTS include_descendants smallint NOT NULL DEFAULT 0;

ALTER TABLE brainid_access
    ADD COLUMN IF NOT EXISTS status smallint NOT NULL DEFAULT 1;

UPDATE brainid_access
SET subject_type = 'GROUP'
WHERE subject_type IS NULL;

UPDATE brainid_access
SET subject_id = groupid
WHERE subject_id IS NULL;

ALTER TABLE brainid_access
    ALTER COLUMN subject_type SET NOT NULL;

ALTER TABLE brainid_access
    ALTER COLUMN subject_id SET NOT NULL;

ALTER TABLE brainid_access
    ALTER COLUMN groupid DROP NOT NULL;

CREATE OR REPLACE FUNCTION brainid_access_fill_legacy_subject()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.subject_type IS NULL AND NEW.groupid IS NOT NULL THEN
        NEW.subject_type := 'GROUP';
    END IF;

    IF NEW.subject_id IS NULL AND NEW.groupid IS NOT NULL THEN
        NEW.subject_id := NEW.groupid;
    END IF;

    IF TG_OP = 'UPDATE'
        AND NEW.groupid IS NOT NULL
        AND NEW.groupid IS DISTINCT FROM OLD.groupid
        AND OLD.subject_type = 'GROUP'
        AND OLD.subject_id = OLD.groupid
        AND NEW.subject_id IS NOT DISTINCT FROM OLD.subject_id THEN
        NEW.subject_id := NEW.groupid;
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_brainid_access_fill_legacy_subject ON brainid_access;

CREATE TRIGGER trg_brainid_access_fill_legacy_subject
BEFORE INSERT OR UPDATE OF groupid, subject_type, subject_id
ON brainid_access
FOR EACH ROW
EXECUTE FUNCTION brainid_access_fill_legacy_subject();

DROP INDEX IF EXISTS idx_brainid_access_instid_appid_subject;

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_access_instid_appid_subject
    ON brainid_access (instid, appid, subject_type, subject_id)
    WHERE status = 1;

DO $$
DECLARE
    constraint_name text;
BEGIN
    FOR constraint_name IN
        SELECT c.conname
        FROM pg_constraint c
        WHERE c.conrelid = 'brainid_access'::regclass
          AND c.contype = 'u'
          AND ARRAY(
              SELECT a.attname::text
              FROM unnest(c.conkey) AS k(attnum)
              JOIN pg_attribute a
                ON a.attrelid = c.conrelid
               AND a.attnum = k.attnum
              ORDER BY a.attname
          ) = ARRAY['appid', 'groupid']
    LOOP
        EXECUTE format('ALTER TABLE brainid_access DROP CONSTRAINT %I', constraint_name);
    END LOOP;
END;
$$;

CREATE TABLE IF NOT EXISTS brainid_authz_version
(
    instid      varchar(45) NOT NULL,
    scope       varchar(10) NOT NULL,
    scopeid     varchar(45) NOT NULL,
    version     bigint      NOT NULL DEFAULT 1,
    updateddate timestamp   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (instid, scope, scopeid)
);

INSERT INTO brainid_authz_version (instid, scope, scopeid, version, updateddate)
SELECT DISTINCT instid, 'TENANT', instid, 1, CURRENT_TIMESTAMP
FROM brainid_apps
WHERE instid IS NOT NULL
ON CONFLICT (instid, scope, scopeid) DO NOTHING;

INSERT INTO brainid_authz_version (instid, scope, scopeid, version, updateddate)
SELECT instid, 'APP', id, 1, CURRENT_TIMESTAMP
FROM brainid_apps
WHERE instid IS NOT NULL
ON CONFLICT (instid, scope, scopeid) DO NOTHING;

CREATE TABLE IF NOT EXISTS brainid_data_policy
(
    id                  varchar(50) NOT NULL,
    instid              varchar(45) NOT NULL,
    appid               varchar(45) NOT NULL,
    dataset             varchar(100) NOT NULL,
    scope               varchar(20)  NOT NULL DEFAULT 'ALL',
    action              varchar(20)  NOT NULL DEFAULT '*',
    subject_type        varchar(20)  NOT NULL,
    subject_id          varchar(45)  NOT NULL,
    effect              varchar(10)  NOT NULL DEFAULT 'ALLOW',
    priority            integer      NOT NULL DEFAULT 100,
    condition_json      jsonb,
    row_filter_json     jsonb,
    column_masks_json   jsonb,
    status              smallint     NOT NULL DEFAULT 1,
    createdby           varchar(45),
    createddate         timestamp    DEFAULT CURRENT_TIMESTAMP,
    modifiedby          varchar(45),
    modifieddate        timestamp,
    PRIMARY KEY (id),
    CONSTRAINT ck_brainid_data_policy_effect
        CHECK (effect IN ('ALLOW', 'DENY')),
    CONSTRAINT ck_brainid_data_policy_subject_type
        CHECK (subject_type IN ('ALL', 'GROUP', 'ROLE', 'USER')),
    CONSTRAINT ck_brainid_data_policy_scope
        CHECK (scope IN ('SELF', 'DEPT', 'DEPT_TREE', 'CUSTOM', 'ALL', 'NONE'))
);

ALTER TABLE brainid_data_policy
    ADD COLUMN IF NOT EXISTS scope varchar(20) NOT NULL DEFAULT 'ALL';

ALTER TABLE brainid_data_policy
    ALTER COLUMN scope SET DEFAULT 'ALL';

UPDATE brainid_data_policy
SET scope = 'ALL'
WHERE scope IS NULL;

ALTER TABLE brainid_data_policy
    ALTER COLUMN scope SET NOT NULL;

ALTER TABLE brainid_data_policy
    DROP CONSTRAINT IF EXISTS ck_brainid_data_policy_scope;

ALTER TABLE brainid_data_policy
    ADD CONSTRAINT ck_brainid_data_policy_scope
    CHECK (scope IN ('SELF', 'DEPT', 'DEPT_TREE', 'CUSTOM', 'ALL', 'NONE'));

ALTER TABLE brainid_data_policy
    DROP CONSTRAINT IF EXISTS ck_brainid_data_policy_effect;

ALTER TABLE brainid_data_policy
    ADD CONSTRAINT ck_brainid_data_policy_effect
    CHECK (effect IN ('ALLOW', 'DENY'));

ALTER TABLE brainid_data_policy
    DROP CONSTRAINT IF EXISTS ck_brainid_data_policy_subject_type;

ALTER TABLE brainid_data_policy
    ADD CONSTRAINT ck_brainid_data_policy_subject_type
    CHECK (subject_type IN ('ALL', 'GROUP', 'ROLE', 'USER'));

CREATE INDEX IF NOT EXISTS idx_brainid_data_policy_instid_appid_dataset
    ON brainid_data_policy (instid, appid, dataset, status);

CREATE INDEX IF NOT EXISTS idx_brainid_data_policy_instid_appid_subject
    ON brainid_data_policy (instid, appid, subject_type, subject_id);

CREATE INDEX IF NOT EXISTS idx_brainid_permission_role_instid_appid_roleid
    ON brainid_permission_role (instid, appid, roleid, status);

CREATE INDEX IF NOT EXISTS idx_brainid_role_member_instid_memberid
    ON brainid_role_member (instid, memberid, type);

CREATE INDEX IF NOT EXISTS idx_brainid_group_member_instid_memberid
    ON brainid_group_member (instid, memberid);

CREATE INDEX IF NOT EXISTS idx_brainid_resources_instid_appid_status
    ON brainid_resources (instid, appid, status);

UPDATE brainid_resources
SET permission = left(
        'legacy:' || regexp_replace(lower(id), '[^a-z0-9_.:-]', '-', 'g'),
        200)
WHERE permission IS NULL OR btrim(permission) = '';

WITH ranked_resources AS (
    SELECT ctid,
           row_number() OVER (
               PARTITION BY instid, appid, permission
               ORDER BY createddate NULLS LAST, id, ctid
           ) AS duplicate_number
    FROM brainid_resources
    WHERE status = '1'
)
UPDATE brainid_resources resource_row
SET status = '9'
FROM ranked_resources
WHERE resource_row.ctid = ranked_resources.ctid
  AND ranked_resources.duplicate_number > 1;

ALTER TABLE brainid_resources
    ALTER COLUMN permission SET NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_resources_instid_appid_permission
    ON brainid_resources (instid, appid, permission)
    WHERE status = '1';
