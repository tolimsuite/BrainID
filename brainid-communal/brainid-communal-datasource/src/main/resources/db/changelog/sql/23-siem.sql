CREATE TABLE IF NOT EXISTS brainid_siem_targets
(
    id          varchar(45)   NOT NULL,
    instid      varchar(45)   NOT NULL,
    name        varchar(128)  NOT NULL,
    host        varchar(255)  NOT NULL,
    port        integer       NOT NULL,
    protocol    varchar(8)    NOT NULL,
    format      varchar(16)   NOT NULL,
    facility    integer       NOT NULL DEFAULT 1,
    tls         smallint      NOT NULL DEFAULT 0,
    status      smallint      NOT NULL DEFAULT 1,
    createdby   varchar(64)   DEFAULT NULL,
    createddate timestamp     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_siem_targets_instid_status
    ON brainid_siem_targets (instid, status);

CREATE TABLE IF NOT EXISTS brainid_siem_checkpoints
(
    id              varchar(45) NOT NULL,
    instid          varchar(45) NOT NULL,
    targetid        varchar(45) NOT NULL,
    lasteventid     varchar(45) DEFAULT NULL,
    lastcreateddate timestamp   DEFAULT NULL,
    PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_siem_checkpoints_instid_targetid
    ON brainid_siem_checkpoints (instid, targetid);