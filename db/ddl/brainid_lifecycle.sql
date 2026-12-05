DROP TABLE IF EXISTS brainid_register;

CREATE TABLE IF NOT EXISTS brainid_invitations
(
    id           varchar(45)  NOT NULL,
    instid       varchar(45)  NOT NULL,
    orgid        varchar(45)  DEFAULT NULL,
    email        varchar(255) NOT NULL,
    tokenhash    varchar(128) NOT NULL,
    status       varchar(16)  NOT NULL,
    expires      timestamp    NOT NULL,
    invitedby    varchar(64)  DEFAULT NULL,
    createddate  timestamp    DEFAULT CURRENT_TIMESTAMP,
    accepteddate timestamp    DEFAULT NULL,
    PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_invitations_tokenhash
    ON brainid_invitations (tokenhash);

CREATE INDEX IF NOT EXISTS idx_brainid_invitations_instid_email
    ON brainid_invitations (instid, email);

CREATE TABLE IF NOT EXISTS brainid_verification
(
    id          varchar(45)  NOT NULL,
    instid      varchar(45)  NOT NULL,
    userid      varchar(45)  NOT NULL,
    type        varchar(16)  NOT NULL,
    destination varchar(255) NOT NULL,
    codehash    varchar(128) NOT NULL,
    purpose     varchar(16)  NOT NULL,
    expires     timestamp    NOT NULL,
    consumed    smallint     DEFAULT 0,
    attempts    smallint     DEFAULT 0,
    createddate timestamp    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_verification_userid_type_purpose
    ON brainid_verification (userid, type, purpose);
