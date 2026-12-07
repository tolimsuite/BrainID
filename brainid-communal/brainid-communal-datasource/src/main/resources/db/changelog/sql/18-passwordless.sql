CREATE TABLE IF NOT EXISTS brainid_magic_links
(
    id          varchar(45)  NOT NULL,
    instid      varchar(45)  NOT NULL,
    userid      varchar(45)  NOT NULL,
    email       varchar(255) NOT NULL,
    tokenhash   varchar(128) NOT NULL,
    expiresat   timestamp    NOT NULL,
    used        smallint     DEFAULT 0,
    createddate timestamp    DEFAULT CURRENT_TIMESTAMP,
    useddate    timestamp    DEFAULT NULL,
    PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_magic_links_tokenhash
    ON brainid_magic_links (tokenhash);

CREATE INDEX IF NOT EXISTS idx_brainid_magic_links_userid
    ON brainid_magic_links (userid);

CREATE INDEX IF NOT EXISTS idx_brainid_magic_links_expiresat
    ON brainid_magic_links (expiresat);