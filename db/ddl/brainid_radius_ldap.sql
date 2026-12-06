CREATE TABLE IF NOT EXISTS brainid_radius_clients
(
    id                varchar(45)  NOT NULL,
    instid            varchar(45)  NOT NULL,
    name              varchar(100) NOT NULL,
    cidr              varchar(64)  NOT NULL,
    secret_ciphertext bytea        NOT NULL,
    status            smallint     DEFAULT 1,
    createddate       timestamp    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_radius_clients_instid_status
    ON brainid_radius_clients (instid, status);

CREATE TABLE IF NOT EXISTS brainid_radius_accounting
(
    id           varchar(45)  NOT NULL,
    instid       varchar(45)  NOT NULL,
    sessionid    varchar(128) NOT NULL,
    username     varchar(255) DEFAULT NULL,
    nasip        varchar(64)  DEFAULT NULL,
    nasport      integer      DEFAULT 0,
    status       varchar(16)  NOT NULL,
    inputoctets  bigint       DEFAULT 0,
    outputoctets bigint       DEFAULT 0,
    sessiontime  bigint       DEFAULT 0,
    eventtime    timestamp    NOT NULL,
    createddate  timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_radius_accounting_instid_sessionid
    ON brainid_radius_accounting (instid, sessionid);

CREATE INDEX IF NOT EXISTS idx_brainid_radius_accounting_instid_eventtime
    ON brainid_radius_accounting (instid, eventtime);