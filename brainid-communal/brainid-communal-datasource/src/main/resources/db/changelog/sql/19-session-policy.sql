CREATE TABLE IF NOT EXISTS brainid_session_policies
(
    id                       varchar(45) NOT NULL,
    instid                   varchar(45) NOT NULL,
    max_concurrent           integer     NOT NULL,
    idle_timeout_seconds     integer     NOT NULL,
    absolute_timeout_seconds integer     NOT NULL,
    status                   smallint    NOT NULL DEFAULT 1,
    createdby                varchar(45)  DEFAULT NULL,
    createddate              timestamp    DEFAULT CURRENT_TIMESTAMP,
    modifiedby               varchar(45)  DEFAULT NULL,
    modifieddate             timestamp    DEFAULT NULL,
    PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_session_policies_instid
    ON brainid_session_policies (instid);