DO
$$
    BEGIN
        IF EXISTS (SELECT 1
                   FROM information_schema.columns
                   WHERE table_schema = current_schema()
                     AND table_name = 'brainid_event'
                     AND column_name = 'previoushash')
            AND NOT EXISTS (SELECT 1
                            FROM information_schema.columns
                            WHERE table_schema = current_schema()
                              AND table_name = 'brainid_event'
                              AND column_name = 'prevhash') THEN
            ALTER TABLE brainid_event RENAME COLUMN previoushash TO prevhash;
        END IF;
    END
$$;

ALTER TABLE IF EXISTS brainid_event
    ADD COLUMN IF NOT EXISTS prevhash varchar(64) DEFAULT NULL;

ALTER TABLE IF EXISTS brainid_event
    ADD COLUMN IF NOT EXISTS hash varchar(64) DEFAULT NULL;

ALTER INDEX IF EXISTS idx_brainid_event_instid_previoushash
    RENAME TO idx_brainid_event_instid_prevhash;

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_event_instid_prevhash
    ON brainid_event (instid, prevhash);

CREATE INDEX IF NOT EXISTS idx_brainid_event_instid_seq
    ON brainid_event (instid, seq);