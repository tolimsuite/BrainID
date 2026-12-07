CREATE TABLE IF NOT EXISTS brainid_actions
(
    id          varchar(45)  NOT NULL,
    instid      varchar(45)  NOT NULL,
    appid       varchar(45)  DEFAULT NULL,
    name        varchar(128) NOT NULL,
    hooktype    varchar(32)  NOT NULL,
    expression  text         NOT NULL,
    enabled     smallint     NOT NULL DEFAULT 1,
    sortindex   integer      NOT NULL DEFAULT 0,
    createdby   varchar(64)  DEFAULT NULL,
    createddate timestamp    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_actions_scope UNIQUE (instid, appid, hooktype, name)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_actions_instid_hooktype_name
    ON brainid_actions (instid, hooktype, name)
    WHERE appid IS NULL;

CREATE INDEX IF NOT EXISTS idx_brainid_actions_instid_enabled
    ON brainid_actions (instid, enabled);