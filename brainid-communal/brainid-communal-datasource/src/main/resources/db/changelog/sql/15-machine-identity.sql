CREATE TABLE IF NOT EXISTS brainid_oauth_client_keys
(
    id           varchar(45)  NOT NULL,
    instid       varchar(45)  NOT NULL,
    clientid     varchar(45)  NOT NULL,
    kid          varchar(128) NOT NULL,
    alg          varchar(16)  NOT NULL,
    publickey    text         NOT NULL,
    status       varchar(16)  NOT NULL,
    createddate  timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modifieddate timestamp    DEFAULT NULL,
    PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_oauth_client_keys_clientid_kid
    ON brainid_oauth_client_keys (clientid, kid);

CREATE INDEX IF NOT EXISTS idx_brainid_oauth_client_keys_clientid_status
    ON brainid_oauth_client_keys (clientid, status);

CREATE TABLE IF NOT EXISTS brainid_oauth_jwt_replay
(
    jti       varchar(128) NOT NULL,
    clientid  varchar(45)  NOT NULL,
    instid    varchar(45)  DEFAULT NULL,
    expiresat timestamp    NOT NULL,
    PRIMARY KEY (clientid, jti)
);

CREATE INDEX IF NOT EXISTS idx_brainid_oauth_jwt_replay_expiresat
    ON brainid_oauth_jwt_replay (expiresat);

CREATE TABLE IF NOT EXISTS brainid_personal_access_tokens
(
    id          varchar(45)   NOT NULL,
    instid      varchar(45)   NOT NULL,
    userid      varchar(45)   NOT NULL,
    name        varchar(200)  NOT NULL,
    tokenprefix varchar(64)   NOT NULL,
    tokenhash   varchar(128)  NOT NULL,
    scopes      varchar(1000) DEFAULT NULL,
    expiresat   timestamp     NOT NULL,
    lastused    timestamp     DEFAULT NULL,
    status      varchar(16)   NOT NULL,
    createddate timestamp     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_personal_access_tokens_tokenprefix UNIQUE (tokenprefix)
);

CREATE INDEX IF NOT EXISTS idx_brainid_personal_access_tokens_userid_instid
    ON brainid_personal_access_tokens (userid, instid);

CREATE INDEX IF NOT EXISTS idx_brainid_personal_access_tokens_expiresat
    ON brainid_personal_access_tokens (expiresat);

ALTER TABLE brainid_apps_oauth_client_details
    ADD COLUMN IF NOT EXISTS post_logout_redirect_uris varchar(1024) DEFAULT NULL;