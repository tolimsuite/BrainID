# Database Patches

## `brainid_file_upload_instid.sql`

Apply this patch before deploying a build that reads and writes tenant-scoped
upload records. BrainID does not run migrations automatically.

The patch adds `brainid_file_upload.instid` and indexes it. Uploads created
before the patch have no institution and stay invisible to tenant-scoped reads.

For a single-institution deployment, backfill legacy rows before adding the
constraint:

```sql
UPDATE brainid_file_upload SET instid = '1' WHERE instid IS NULL;
ALTER TABLE brainid_file_upload ALTER COLUMN instid SET NOT NULL;
```

For a multi-institution deployment, map rows through the uploader, then add the
constraint:

```sql
UPDATE brainid_file_upload f
   SET instid = u.instid
  FROM brainid_userinfo u
 WHERE f.instid IS NULL
   AND f.createdby = u.username;
ALTER TABLE brainid_file_upload ALTER COLUMN instid SET NOT NULL;
```

Rows whose uploader is unknown or ambiguous remain null; purge them once they
are no longer needed. Adjust `VARCHAR(64)` if institution ids use a different
length, and keep the type aligned with `brainid_userinfo.instid`.
