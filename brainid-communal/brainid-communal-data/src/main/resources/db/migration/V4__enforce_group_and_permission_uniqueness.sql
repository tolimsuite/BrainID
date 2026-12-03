DELETE FROM brainid_groups duplicate_row
USING brainid_groups retained_row
WHERE duplicate_row.id = retained_row.id
  AND duplicate_row.ctid > retained_row.ctid;

ALTER TABLE brainid_groups
    ADD CONSTRAINT pk_brainid_groups PRIMARY KEY (id);

WITH ranked_permissions AS (
    SELECT ctid,
           row_number() OVER (
               PARTITION BY instid, appid, groupid, resourceid
               ORDER BY createddate NULLS LAST, id, ctid
           ) AS duplicate_number
    FROM brainid_permission
    WHERE status = 1
)
UPDATE brainid_permission permission_row
SET status = 9
FROM ranked_permissions
WHERE permission_row.ctid = ranked_permissions.ctid
  AND ranked_permissions.duplicate_number > 1;

CREATE UNIQUE INDEX IF NOT EXISTS uk_brainid_permission_active_subject
    ON brainid_permission (instid, appid, groupid, resourceid)
    WHERE status = 1;
