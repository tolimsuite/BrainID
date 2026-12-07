ALTER TABLE brainid_organizations
    ADD COLUMN IF NOT EXISTS basicprofile     text DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS passwordpolicy   text DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS accountitems     text DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS securitypolicy   text DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS enterprisepolicy text DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS advancedpolicy   text DEFAULT NULL;