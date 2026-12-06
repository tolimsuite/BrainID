CREATE TABLE IF NOT EXISTS brainid_app_login_branding
(
    appid           varchar(45)  NOT NULL,
    instid          varchar(45)  NOT NULL,
    displayname     varchar(100) DEFAULT NULL,
    logourl         varchar(500) DEFAULT NULL,
    backgroundcolor varchar(32)  DEFAULT NULL,
    primarycolor    varchar(32)  DEFAULT NULL,
    footertext      varchar(200) DEFAULT NULL,
    customcss       text         DEFAULT NULL,
    updatedby       varchar(45)  DEFAULT NULL,
    updateddate     timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (appid, instid)
);