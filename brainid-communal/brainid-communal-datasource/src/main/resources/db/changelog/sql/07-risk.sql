CREATE TABLE IF NOT EXISTS brainid_ip_rules
(
    id          varchar(45)  NOT NULL,
    instid      varchar(45)  NOT NULL,
    name        varchar(100) NOT NULL,
    ruletype    varchar(8)   NOT NULL,
    cidr        varchar(64)  NOT NULL,
    status      smallint     DEFAULT 1,
    description varchar(500) DEFAULT NULL,
    createdby   varchar(45)  DEFAULT NULL,
    createddate timestamp    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_ip_rules_instid_status
    ON brainid_ip_rules (instid, status);

CREATE TABLE IF NOT EXISTS brainid_rate_limits
(
    id            varchar(45)  NOT NULL,
    instid        varchar(45)  NOT NULL,
    name          varchar(100) NOT NULL,
    scope         varchar(32)  NOT NULL,
    limitcount    integer      NOT NULL,
    windowseconds integer      NOT NULL,
    status        smallint     DEFAULT 1,
    createdby     varchar(45)  DEFAULT NULL,
    createddate   timestamp    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_rate_limits_instid_scope
    ON brainid_rate_limits (instid, scope);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_rate_limits_instid_scope_enabled
    ON brainid_rate_limits (instid, scope)
    WHERE status = 1;

CREATE TABLE IF NOT EXISTS brainid_quotas
(
    id          varchar(45)  NOT NULL,
    instid      varchar(45)  NOT NULL,
    quota_key   varchar(64)  NOT NULL,
    maxvalue    bigint       NOT NULL,
    status      smallint     DEFAULT 1,
    createdby   varchar(45)  DEFAULT NULL,
    createddate timestamp    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_quotas_instid_quota_key
    ON brainid_quotas (instid, quota_key);

CREATE TABLE IF NOT EXISTS brainid_login_risk
(
    id          varchar(45)  NOT NULL,
    instid      varchar(45)  DEFAULT NULL,
    userid      varchar(45)  NOT NULL,
    username    varchar(200) NOT NULL,
    ip          varchar(64)  DEFAULT NULL,
    score       integer      NOT NULL,
    level       varchar(16)  NOT NULL,
    factors     text,
    createddate timestamp    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_login_risk_instid_createddate
    ON brainid_login_risk (instid, createddate);

CREATE INDEX IF NOT EXISTS idx_brainid_login_risk_userid_createddate
    ON brainid_login_risk (userid, createddate);