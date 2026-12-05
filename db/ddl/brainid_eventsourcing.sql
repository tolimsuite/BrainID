CREATE TABLE IF NOT EXISTS brainid_domain_event
(
    id                varchar(45)  NOT NULL,
    seq               bigserial    NOT NULL,
    instid            varchar(45)  NOT NULL,
    aggregate_type    varchar(64)  NOT NULL,
    aggregate_id      varchar(64)  NOT NULL,
    aggregate_version bigint       NOT NULL,
    event_type        varchar(128) NOT NULL,
    payload           text         NOT NULL,
    metadata          text         DEFAULT NULL,
    actorid           varchar(45)  DEFAULT NULL,
    actorname         varchar(128) DEFAULT NULL,
    occurreddate      timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_domain_event_seq
    ON brainid_domain_event (seq);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_domain_event_aggregate_type_aggregate_id_aggregate_version
    ON brainid_domain_event (aggregate_type, aggregate_id, aggregate_version);

CREATE INDEX IF NOT EXISTS idx_brainid_domain_event_instid_occurreddate
    ON brainid_domain_event (instid, occurreddate);

CREATE INDEX IF NOT EXISTS idx_brainid_domain_event_instid_seq
    ON brainid_domain_event (instid, seq);

CREATE INDEX IF NOT EXISTS idx_brainid_domain_event_aggregate_type_aggregate_id
    ON brainid_domain_event (aggregate_type, aggregate_id);

CREATE INDEX IF NOT EXISTS idx_brainid_domain_event_event_type
    ON brainid_domain_event (event_type);

CREATE TABLE IF NOT EXISTS brainid_aggregate_snapshot
(
    aggregate_type varchar(64) NOT NULL,
    aggregate_id   varchar(64) NOT NULL,
    version        bigint      NOT NULL,
    state          text,
    updatedate     timestamp,
    PRIMARY KEY (aggregate_type, aggregate_id)
);

CREATE TABLE IF NOT EXISTS brainid_projection_checkpoint
(
    projector  varchar(64) NOT NULL,
    instid     varchar(45) NOT NULL,
    position   bigint      NOT NULL DEFAULT 0,
    updatedate timestamp,
    PRIMARY KEY (projector, instid)
);

ALTER TABLE brainid_projection_checkpoint
    ADD COLUMN IF NOT EXISTS instid varchar(45);

UPDATE brainid_projection_checkpoint
SET instid = (SELECT min(instid) FROM brainid_domain_event)
WHERE instid IS NULL
  AND (SELECT count(DISTINCT instid) FROM brainid_domain_event) = 1;

ALTER TABLE brainid_projection_checkpoint
    ALTER COLUMN instid SET NOT NULL;

ALTER TABLE brainid_projection_checkpoint
    DROP CONSTRAINT IF EXISTS brainid_projection_checkpoint_pkey;

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_projection_checkpoint_projector_instid
    ON brainid_projection_checkpoint (projector, instid);

CREATE TABLE IF NOT EXISTS brainid_projection_failure
(
    id          varchar(45) NOT NULL,
    projector   varchar(64) NOT NULL,
    eventid     varchar(45) NOT NULL,
    error       varchar(1000) DEFAULT NULL,
    createddate timestamp     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_projection_failure_projector_createddate
    ON brainid_projection_failure (projector, createddate);