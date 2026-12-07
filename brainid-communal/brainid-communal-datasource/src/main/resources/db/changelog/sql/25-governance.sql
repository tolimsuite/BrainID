CREATE TABLE IF NOT EXISTS brainid_sod_rules
(
    id          varchar(45)  NOT NULL,
    instid      varchar(45)  NOT NULL,
    name        varchar(100) NOT NULL,
    rolea       varchar(45)  NOT NULL,
    roleb       varchar(45)  NOT NULL,
    severity    varchar(16)  NOT NULL,
    status      smallint     DEFAULT 1,
    createdby   varchar(64)  DEFAULT NULL,
    createddate timestamp    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_sod_rules_instid
    ON brainid_sod_rules (instid);

CREATE INDEX IF NOT EXISTS idx_brainid_sod_rules_instid_rolea_roleb
    ON brainid_sod_rules (instid, rolea, roleb);

CREATE TABLE IF NOT EXISTS brainid_access_reviews
(
    id          varchar(45)  NOT NULL,
    instid      varchar(45)  NOT NULL,
    name        varchar(100) NOT NULL,
    status      varchar(16)  NOT NULL,
    duedate     timestamp    DEFAULT NULL,
    createdby   varchar(64)  DEFAULT NULL,
    createddate timestamp    DEFAULT CURRENT_TIMESTAMP,
    closeddate  timestamp    DEFAULT NULL,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_access_reviews_instid_status
    ON brainid_access_reviews (instid, status);

CREATE TABLE IF NOT EXISTS brainid_access_review_items
(
    id          varchar(45)   NOT NULL,
    reviewid    varchar(45)   NOT NULL,
    userid      varchar(45)   NOT NULL,
    roleid      varchar(45)   NOT NULL,
    decision    varchar(16)   NOT NULL DEFAULT 'PENDING',
    reviewer    varchar(64)   DEFAULT NULL,
    decideddate timestamp     DEFAULT NULL,
    detail      varchar(1000) DEFAULT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_access_review_items_reviewid_userid_roleid
        UNIQUE (reviewid, userid, roleid)
);

CREATE INDEX IF NOT EXISTS idx_brainid_access_review_items_reviewid_decision
    ON brainid_access_review_items (reviewid, decision);