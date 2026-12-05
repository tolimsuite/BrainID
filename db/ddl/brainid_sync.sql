CREATE TABLE IF NOT EXISTS brainid_sync_checkpoints
(
    id         varchar(45)  NOT NULL,
    instid     varchar(45)  NOT NULL,
    syncid     varchar(50)  NOT NULL,
    resource   varchar(32)  NOT NULL,
    lastvalue  varchar(255) DEFAULT NULL,
    updatedate timestamp    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_sync_checkpoints_scope UNIQUE (instid, syncid, resource)
);

CREATE INDEX IF NOT EXISTS idx_brainid_sync_checkpoints_instid_syncid
    ON brainid_sync_checkpoints (instid, syncid);

ALTER TABLE brainid_synchronizers
    ADD COLUMN IF NOT EXISTS incremental_column varchar(64) DEFAULT NULL;

ALTER TABLE brainid_history_synchronizer
    ADD COLUMN IF NOT EXISTS detail varchar(1000) DEFAULT NULL;

CREATE TABLE IF NOT EXISTS brainid_scim_connections
(
    id          varchar(45)   NOT NULL,
    instid      varchar(45)   NOT NULL,
    name        varchar(128)  NOT NULL,
    endpoint    varchar(1024) NOT NULL,
    authmode    varchar(16)   NOT NULL,
    token       varchar(1024) DEFAULT NULL,
    username    varchar(255)  DEFAULT NULL,
    password    varchar(1024) DEFAULT NULL,
    enabled     smallint      DEFAULT 0,
    lastrun     timestamp     DEFAULT NULL,
    status      varchar(16)   DEFAULT NULL,
    createdby   varchar(64)   DEFAULT NULL,
    createddate timestamp     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_scim_connections_instid_name
    ON brainid_scim_connections (instid, name);

CREATE TABLE IF NOT EXISTS brainid_scim_sync_state
(
    id           varchar(45)  NOT NULL,
    instid       varchar(45)  NOT NULL,
    connectionid varchar(45)  NOT NULL,
    resource     varchar(16)  NOT NULL,
    lastvalue    varchar(255) DEFAULT NULL,
    updatedate   timestamp    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_scim_sync_state_scope UNIQUE (instid, connectionid, resource)
);

CREATE TABLE IF NOT EXISTS brainid_scim_sync_log
(
    id           varchar(45)   NOT NULL,
    instid       varchar(45)   NOT NULL,
    connectionid varchar(45)   NOT NULL,
    resource     varchar(16)   NOT NULL,
    status       varchar(16)   NOT NULL,
    created      integer       DEFAULT 0,
    updated      integer       DEFAULT 0,
    skipped      integer       DEFAULT 0,
    failed       integer       DEFAULT 0,
    message      varchar(1000) DEFAULT NULL,
    createddate  timestamp     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_scim_sync_log_connectionid_createddate
    ON brainid_scim_sync_log (connectionid, createddate);