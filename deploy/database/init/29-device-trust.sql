CREATE TABLE IF NOT EXISTS brainid_trusted_devices
(
    id          varchar(45)  NOT NULL,
    instid      varchar(45)  NOT NULL,
    userid      varchar(45)  NOT NULL,
    deviceid    varchar(128) NOT NULL,
    name        varchar(100) DEFAULT NULL,
    platform    varchar(64)  DEFAULT NULL,
    truststate  varchar(16)  NOT NULL DEFAULT 'untrusted',
    lastseen    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    createddate timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revokeddate timestamp    DEFAULT NULL,
    PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_trusted_devices_instid_userid_deviceid
    ON brainid_trusted_devices (instid, userid, deviceid);

CREATE INDEX IF NOT EXISTS idx_brainid_trusted_devices_deviceid_truststate
    ON brainid_trusted_devices (deviceid, truststate);

CREATE TABLE IF NOT EXISTS brainid_device_posture
(
    id           varchar(45)  NOT NULL,
    instid       varchar(45)  NOT NULL,
    deviceid     varchar(128) NOT NULL,
    encrypted    boolean      NOT NULL DEFAULT false,
    firewall     boolean      NOT NULL DEFAULT false,
    osversion    varchar(64)  DEFAULT NULL,
    reporteddate timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    detail       text         DEFAULT NULL,
    PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_device_posture_instid_deviceid
    ON brainid_device_posture (instid, deviceid);