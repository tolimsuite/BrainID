CREATE TABLE IF NOT EXISTS brainid_mgpt_quick_action
(
    id           varchar(45)  NOT NULL,
    instid       varchar(45)  NOT NULL,
    userid       varchar(45)  NOT NULL,
    label        varchar(100) NOT NULL,
    description  varchar(255) DEFAULT NULL,
    icon         varchar(64)  DEFAULT NULL,
    target       varchar(500) NOT NULL,
    type         varchar(16)  NOT NULL,
    sortindex    integer      NOT NULL DEFAULT 0,
    createdby    varchar(45)  DEFAULT NULL,
    createddate  timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modifiedby   varchar(45)  DEFAULT NULL,
    modifieddate timestamp    DEFAULT NULL,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_mgpt_quick_action_userid
    ON brainid_mgpt_quick_action (instid, userid, sortindex);