CREATE TABLE IF NOT EXISTS brainid_user_tags
(
    id          varchar(45)  NOT NULL,
    instid      varchar(45)  NOT NULL,
    name        varchar(100) NOT NULL,
    color       varchar(32)  DEFAULT NULL,
    status      smallint     DEFAULT 1,
    createdby   varchar(64)  DEFAULT NULL,
    createddate timestamp    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_user_tags_instid_name
    ON brainid_user_tags (instid, name);

CREATE TABLE IF NOT EXISTS brainid_user_tag_assign
(
    id          varchar(45) NOT NULL,
    instid      varchar(45) NOT NULL,
    userid      varchar(45) NOT NULL,
    tagid       varchar(45) NOT NULL,
    createdby   varchar(64) DEFAULT NULL,
    createddate timestamp   DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_user_tag_assign_userid_tagid
    ON brainid_user_tag_assign (userid, tagid);

CREATE INDEX IF NOT EXISTS idx_brainid_user_tag_assign_instid_tagid
    ON brainid_user_tag_assign (instid, tagid);

CREATE INDEX IF NOT EXISTS idx_brainid_user_tag_assign_instid_userid
    ON brainid_user_tag_assign (instid, userid);

CREATE TABLE IF NOT EXISTS brainid_gdpr_requests
(
    id            varchar(45) NOT NULL,
    instid        varchar(45) NOT NULL,
    userid        varchar(45) NOT NULL,
    type          varchar(16) NOT NULL,
    status        varchar(16) NOT NULL,
    requesteddate timestamp   DEFAULT CURRENT_TIMESTAMP,
    completeddate timestamp   DEFAULT NULL,
    detail        text,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_gdpr_requests_instid_status
    ON brainid_gdpr_requests (instid, status);

CREATE INDEX IF NOT EXISTS idx_brainid_gdpr_requests_userid_requesteddate
    ON brainid_gdpr_requests (userid, requesteddate);