ALTER TABLE brainid_userinfo ADD COLUMN IF NOT EXISTS orgid varchar(45) DEFAULT NULL;
ALTER TABLE brainid_apps ADD COLUMN IF NOT EXISTS orgid varchar(45) DEFAULT NULL;

CREATE INDEX IF NOT EXISTS idx_brainid_userinfo_orgid
    ON brainid_userinfo (orgid);

CREATE INDEX IF NOT EXISTS idx_brainid_apps_orgid
    ON brainid_apps (orgid);

CREATE TABLE IF NOT EXISTS brainid_org_domains
(
    id          varchar(45) NOT NULL,
    instid      varchar(45) NOT NULL,
    orgid       varchar(45) NOT NULL,
    domain      varchar(255) NOT NULL,
    verified    smallint    DEFAULT 0,
    createdby   varchar(45) DEFAULT NULL,
    createddate timestamp   DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_org_domains_domain UNIQUE (instid, domain)
);

CREATE INDEX IF NOT EXISTS idx_brainid_org_domains_orgid
    ON brainid_org_domains (orgid);

CREATE TABLE IF NOT EXISTS brainid_user_grants
(
    id          varchar(45) NOT NULL,
    instid      varchar(45) NOT NULL,
    userid      varchar(45) NOT NULL,
    appid       varchar(45) NOT NULL,
    orgid       varchar(45) DEFAULT NULL,
    roleid      varchar(45) NOT NULL,
    createdby   varchar(45) DEFAULT NULL,
    createddate timestamp   DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_user_grants_user_app_role UNIQUE (instid, userid, appid, roleid)
);

CREATE INDEX IF NOT EXISTS idx_brainid_user_grants_appid
    ON brainid_user_grants (appid);

CREATE TABLE IF NOT EXISTS brainid_project_grants
(
    id          varchar(45) NOT NULL,
    instid      varchar(45) NOT NULL,
    appid       varchar(45) NOT NULL,
    orgid       varchar(45) NOT NULL,
    roleid      varchar(45) NOT NULL,
    createdby   varchar(45) DEFAULT NULL,
    createddate timestamp   DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_project_grants_app_org_role UNIQUE (instid, appid, orgid, roleid)
);

CREATE INDEX IF NOT EXISTS idx_brainid_project_grants_orgid
    ON brainid_project_grants (orgid);

CREATE TABLE IF NOT EXISTS brainid_policy
(
    id            varchar(45)   NOT NULL,
    instid        varchar(45)   NOT NULL,
    ptype         varchar(8)    NOT NULL,
    v0            varchar(255)  NOT NULL,
    v1            varchar(255)  NOT NULL,
    v2            varchar(255)  NOT NULL,
    v3            varchar(255)  NOT NULL,
    v4            varchar(64)   DEFAULT NULL,
    v5            varchar(64)   DEFAULT NULL,
    conditionexpr varchar(2048) DEFAULT NULL,
    createdby     varchar(45)   DEFAULT NULL,
    createddate   timestamp     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_policy_rule UNIQUE (instid, ptype, v0, v1, v2, v3, v4, v5)
);

CREATE INDEX IF NOT EXISTS idx_brainid_policy_instid_ptype
    ON brainid_policy (instid, ptype);

CREATE INDEX IF NOT EXISTS idx_brainid_policy_v0
    ON brainid_policy (instid, ptype, v0);

CREATE INDEX IF NOT EXISTS idx_brainid_user_grants_instid_userid
    ON brainid_user_grants (instid, userid);

CREATE INDEX IF NOT EXISTS idx_brainid_project_grants_instid_appid
    ON brainid_project_grants (instid, appid);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_policy_rule_unique
    ON brainid_policy (instid, ptype, v0, v1, v2, v3, v4, v5) NULLS NOT DISTINCT;
