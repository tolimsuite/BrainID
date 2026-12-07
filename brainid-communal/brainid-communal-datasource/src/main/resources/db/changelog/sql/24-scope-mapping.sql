CREATE TABLE IF NOT EXISTS brainid_scope_permissions
(
    id             varchar(45)  NOT NULL,
    instid         varchar(45)  NOT NULL,
    appid          varchar(45)  NOT NULL,
    scope          varchar(100) NOT NULL,
    resourceid     varchar(50)  NOT NULL,
    permissioncode varchar(200) NOT NULL,
    createdby      varchar(45)  DEFAULT NULL,
    createddate    timestamp    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_scope_permissions_mapping
        UNIQUE (instid, appid, scope, resourceid, permissioncode)
);

CREATE INDEX IF NOT EXISTS idx_brainid_scope_permissions_instid_appid_scope
    ON brainid_scope_permissions (instid, appid, scope);