CREATE TABLE IF NOT EXISTS brainid_recovery_codes
(
    id          varchar(45)  NOT NULL,
    instid      varchar(45)  NOT NULL,
    userid      varchar(45)  NOT NULL,
    codehash    varchar(255) NOT NULL,
    used        smallint     DEFAULT 0,
    batch       varchar(45)  DEFAULT NULL,
    createddate timestamp    DEFAULT CURRENT_TIMESTAMP,
    useddate    timestamp    DEFAULT NULL,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_recovery_codes_userid_used
    ON brainid_recovery_codes (userid, used);