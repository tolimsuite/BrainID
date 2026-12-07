CREATE TABLE IF NOT EXISTS brainid_notification_template
(
    id          varchar(45)  NOT NULL,
    instid      varchar(45)  NOT NULL,
    code        varchar(64)  NOT NULL,
    channel     varchar(16)  NOT NULL,
    locale      varchar(16)  NOT NULL,
    subject     varchar(255) DEFAULT NULL,
    body        text         NOT NULL,
    status      smallint     DEFAULT 1,
    createdby   varchar(45)  DEFAULT NULL,
    createddate timestamp    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_notification_template_instid_code_channel_locale
    ON brainid_notification_template (instid, code, channel, locale);

CREATE INDEX IF NOT EXISTS idx_brainid_notification_template_instid_code
    ON brainid_notification_template (instid, code);

CREATE TABLE IF NOT EXISTS brainid_notification_log
(
    id           varchar(45)   NOT NULL,
    instid       varchar(45)   NOT NULL,
    channel      varchar(16)   NOT NULL,
    recipient    varchar(255)  NOT NULL,
    templatecode varchar(64)   NOT NULL,
    status       varchar(16)   NOT NULL,
    error        varchar(1000) DEFAULT NULL,
    createddate  timestamp     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_notification_log_instid_createddate
    ON brainid_notification_log (instid, createddate);