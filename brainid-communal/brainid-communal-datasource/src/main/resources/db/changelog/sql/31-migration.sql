CREATE TABLE IF NOT EXISTS brainid_migration_jobs
(
    id            varchar(45)  NOT NULL,
    instid        varchar(45)  NOT NULL,
    name          varchar(100) NOT NULL,
    source_type   varchar(16)  NOT NULL,
    config        text         DEFAULT NULL,
    mapping       text         DEFAULT NULL,
    status        varchar(16)  NOT NULL DEFAULT 'PENDING',
    summary       text         DEFAULT NULL,
    createdby     varchar(64)  DEFAULT NULL,
    createddate   timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    starteddate   timestamp    DEFAULT NULL,
    completeddate timestamp    DEFAULT NULL,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_migration_jobs_instid_createddate
    ON brainid_migration_jobs (instid, createddate);