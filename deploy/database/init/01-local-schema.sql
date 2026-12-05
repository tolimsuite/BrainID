DROP TABLE IF EXISTS brainid_access;
CREATE TABLE brainid_access
(
    id          varchar(45) NOT NULL,
    groupid     varchar(45) NOT NULL,
    appid       varchar(45) NOT NULL,
    createddate timestamp DEFAULT CURRENT_TIMESTAMP,
    instid      varchar(45) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_access_groupid_appid UNIQUE (groupid, appid)
);

DROP TABLE IF EXISTS brainid_accounts;
CREATE TABLE brainid_accounts
(
    id              varchar(45) NOT NULL,
    userid          varchar(45)          DEFAULT NULL,
    username        varchar(45)          DEFAULT NULL,
    displayname     varchar(45)          DEFAULT NULL,
    strategyname    varchar(200)         DEFAULT NULL,
    strategyid      varchar(45)          DEFAULT NULL,
    appid           varchar(45)          DEFAULT NULL,
    appname         varchar(100)         DEFAULT NULL,
    relatedusername varchar(200)         DEFAULT NULL,
    relatedpassword varchar(500)         DEFAULT NULL,
    createtype      varchar(45)          DEFAULT 'automatic',
    status          integer              DEFAULT NULL,
    createdby       varchar(45)          DEFAULT NULL,
    createddate     timestamp            DEFAULT CURRENT_TIMESTAMP,
    modifiedby      varchar(45)          DEFAULT NULL,
    modifieddate    timestamp   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    instid          varchar(45) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_accounts_username_appid_relatedusername_userid UNIQUE (username, appid, relatedusername, userid)
);

DROP TABLE IF EXISTS brainid_apps;
CREATE TABLE brainid_apps
(
    id             varchar(45)  NOT NULL,
    appname        varchar(300) NOT NULL,
    loginurl       varchar(300) NOT NULL,
    category       varchar(45)   DEFAULT NULL,
    secret         varchar(500)  DEFAULT NULL,
    protocol       varchar(300)  DEFAULT NULL,
    icon           bytea,
    status         smallint      DEFAULT NULL,
    createdby      varchar(45)   DEFAULT NULL,
    createddate    timestamp NULL DEFAULT CURRENT_TIMESTAMP,
    modifiedby     varchar(45)   DEFAULT NULL,
    modifieddate   timestamp     DEFAULT NULL,
    description    varchar(400)  DEFAULT NULL,
    vendor         varchar(45)   DEFAULT NULL,
    vendorurl      varchar(200)  DEFAULT NULL,
    credential     varchar(45)   DEFAULT 'none',
    sharedusername varchar(100)  DEFAULT NULL,
    sharedpassword varchar(500)  DEFAULT NULL,
    systemuserattr varchar(45)   DEFAULT NULL,
    isextendattr   varchar(4)    DEFAULT NULL,
    extendattr     varchar(4000) DEFAULT NULL,
    sortindex      integer       DEFAULT '0',
    issignature    smallint      DEFAULT '0',
    visible        smallint      DEFAULT '0',
    isadapter      smallint      DEFAULT '0',
    adapterid      varchar(45)   DEFAULT NULL,
    adaptername    varchar(100)  DEFAULT NULL,
    adapter        varchar(500)  DEFAULT NULL,
    principal      varchar(45)   DEFAULT NULL,
    credentials    varchar(500)  DEFAULT NULL,
    userpropertys  varchar(4000) DEFAULT NULL,
    inducer        varchar(50)   DEFAULT 'IDP',
    logouturl      varchar(300)  DEFAULT NULL,
    logouttype     integer       DEFAULT NULL,
    instid         varchar(45)  NOT NULL,
    frequently     varchar(45)   DEFAULT 'no',
    resourcemgt    varchar(10)   DEFAULT 'n',
    openapiright   varchar(10)   DEFAULT 'read',
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_apps_adapters;
CREATE TABLE brainid_apps_adapters
(
    id           varchar(50) NOT NULL,
    name         varchar(100) DEFAULT NULL,
    protocol     varchar(300) DEFAULT NULL,
    adapter      varchar(500) DEFAULT NULL,
    sortindex    integer      DEFAULT NULL,
    createdby    varchar(45)  DEFAULT NULL,
    createddate  timestamp    DEFAULT CURRENT_TIMESTAMP,
    modifiedby   varchar(45)  DEFAULT NULL,
    modifieddate timestamp    DEFAULT NULL,
    description  varchar(500) DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_apps_cas_details;
CREATE TABLE brainid_apps_cas_details
(
    id          varchar(45)  NOT NULL,
    service     varchar(400) NOT NULL,
    callbackurl varchar(400) NOT NULL,
    expires     integer     DEFAULT NULL,
    instid      varchar(45)  NOT NULL,
    casuser     varchar(45) DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_apps_form_based_details;
CREATE TABLE brainid_apps_form_based_details
(
    id                varchar(45) NOT NULL,
    usernamemapping   varchar(45)  DEFAULT NULL,
    passwordmapping   varchar(45)  DEFAULT NULL,
    redirecturi       varchar(400) DEFAULT NULL,
    authorizeview     varchar(100) DEFAULT NULL,
    passwordalgorithm varchar(45)  DEFAULT NULL,
    instid            varchar(45) NOT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_apps_jwt_details;
CREATE TABLE brainid_apps_jwt_details
(
    id               varchar(45)  NOT NULL,
    issuer           varchar(200) DEFAULT NULL,
    subject          varchar(100) DEFAULT NULL,
    audience         varchar(200) DEFAULT NULL,
    algorithmkey     text         NOT NULL,
    algorithm        varchar(45)  NOT NULL,
    encryptionmethod varchar(45)  DEFAULT NULL,
    signature        varchar(45)  DEFAULT NULL,
    signaturekey     text,
    expires          integer      DEFAULT '0',
    redirecturi      varchar(400) NOT NULL,
    jwtname          varchar(45)  DEFAULT NULL,
    tokentype        varchar(20)  DEFAULT NULL,
    instid           varchar(45)  NOT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_apps_oauth_client_details;
CREATE TABLE brainid_apps_oauth_client_details
(
    client_id               varchar(45) NOT NULL,
    resource_ids            varchar(256)  DEFAULT NULL,
    client_secret           varchar(500)  DEFAULT NULL,
    scope                   varchar(256)  DEFAULT NULL,
    authorized_grant_types  varchar(256)  DEFAULT NULL,
    web_server_redirect_uri varchar(512)  DEFAULT NULL,
    authorities             varchar(256)  DEFAULT NULL,
    access_token_validity   integer       DEFAULT NULL,
    refresh_token_validity  integer       DEFAULT NULL,
    additional_information  varchar(4096) DEFAULT NULL,
    approvalprompt          varchar(45)   DEFAULT 'force',
    autoapprove             varchar(256)  DEFAULT NULL,
    pkce                    varchar(45)   DEFAULT NULL,
    protocol                varchar(45)   DEFAULT NULL,
    instid                  varchar(45) NOT NULL,
    issuer                  varchar(200)  DEFAULT NULL,
    audience                varchar(200)  DEFAULT NULL,
    algorithmkey            text,
    algorithm               varchar(45)   DEFAULT NULL,
    encryptionmethod        varchar(45)   DEFAULT NULL,
    signature               varchar(45)   DEFAULT NULL,
    signaturekey            text,
    userinforesponse        varchar(45)   DEFAULT 'Normal',
    subject                 varchar(45)   DEFAULT 'username',
    PRIMARY KEY (client_id)
);

DROP TABLE IF EXISTS brainid_apps_saml_v20_details;
CREATE TABLE brainid_apps_saml_v20_details
(
    id               varchar(45)  NOT NULL,
    certissuer       varchar(200) DEFAULT NULL,
    certsubject      varchar(200) DEFAULT NULL,
    certexpiration   varchar(100) DEFAULT NULL,
    keystore         bytea,
    spacsurl         varchar(200) NOT NULL,
    issuer           varchar(300) DEFAULT NULL,
    entityid         varchar(300) DEFAULT NULL,
    validityinterval integer      DEFAULT NULL,
    nameidformat     varchar(45)  DEFAULT NULL,
    nameidconvert    varchar(45)  DEFAULT NULL,
    nameidsuffix     varchar(150) DEFAULT NULL,
    audience         varchar(300) DEFAULT NULL,
    encrypted        varchar(45)  DEFAULT NULL,
    binding          varchar(45)  DEFAULT NULL,
    signature        varchar(45)  DEFAULT NULL,
    digestmethod     varchar(45)  DEFAULT NULL,
    metaurl          varchar(500) DEFAULT NULL,
    instid           varchar(45)  NOT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_apps_token_based_details;
CREATE TABLE brainid_apps_token_based_details
(
    id           varchar(45)  NOT NULL,
    algorithmkey varchar(500) NOT NULL,
    algorithm    varchar(45)  NOT NULL,
    expires      integer     DEFAULT '0',
    redirecturi  varchar(400) NOT NULL,
    cookiename   varchar(45) DEFAULT NULL,
    tokentype    varchar(20) DEFAULT NULL,
    instid       varchar(45)  NOT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_cnf_email_senders;
CREATE TABLE brainid_cnf_email_senders
(
    id           varchar(50) NOT NULL,
    smtphost     varchar(45)  DEFAULT NULL,
    port         integer      DEFAULT NULL,
    account      varchar(45)  DEFAULT NULL,
    credentials  varchar(500) DEFAULT NULL,
    sslswitch    integer      DEFAULT NULL,
    sender       varchar(45)  DEFAULT NULL,
    protocol     varchar(45)  DEFAULT NULL,
    encoding     varchar(45)  DEFAULT NULL,
    status       integer      DEFAULT NULL,
    instid       varchar(45)  DEFAULT NULL,
    description  varchar(45)  DEFAULT NULL,
    createdby    varchar(45)  DEFAULT NULL,
    createddate  timestamp    DEFAULT CURRENT_TIMESTAMP,
    modifiedby   varchar(45)  DEFAULT NULL,
    modifieddate timestamp    DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_cnf_ldap_context;
CREATE TABLE brainid_cnf_ldap_context
(
    id                 varchar(50) NOT NULL,
    product            varchar(45)  DEFAULT NULL,
    sslswitch          varchar(45)  DEFAULT NULL,
    providerurl        varchar(200) DEFAULT NULL,
    principal          varchar(100) DEFAULT NULL,
    credentials        varchar(500) DEFAULT NULL,
    basedn             varchar(500) DEFAULT NULL,
    filters            varchar(500) DEFAULT NULL,
    truststore         varchar(500) DEFAULT NULL,
    truststorepassword varchar(100) DEFAULT NULL,
    msaddomain         varchar(100) DEFAULT NULL,
    accountmapping     varchar(45)  DEFAULT 'YES',
    status             integer      DEFAULT NULL,
    description        varchar(500) DEFAULT NULL,
    instid             varchar(45)  DEFAULT NULL,
    createdby          varchar(45)  DEFAULT NULL,
    createddate        timestamp    DEFAULT CURRENT_TIMESTAMP,
    modifiedby         varchar(45)  DEFAULT NULL,
    modifieddate       timestamp    DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_cnf_password_policy;
CREATE TABLE brainid_cnf_password_policy
(
    id           varchar(45) NOT NULL,
    minlength    smallint    DEFAULT '0',
    maxlength    smallint    DEFAULT '0',
    lowercase    smallint    DEFAULT '0',
    uppercase    smallint    DEFAULT '0',
    digits       smallint    DEFAULT '0',
    specialchar  smallint    DEFAULT '0',
    attempts     smallint    DEFAULT '0',
    duration     smallint    DEFAULT '0',
    expiration   smallint    DEFAULT '0',
    username     smallint    DEFAULT '0',
    history      smallint    DEFAULT '0',
    dictionary   smallint    DEFAULT NULL,
    alphabetical smallint    DEFAULT NULL,
    numerical    smallint    DEFAULT NULL,
    qwerty       smallint    DEFAULT NULL,
    occurances   smallint    DEFAULT NULL,
    createdby    varchar(45) DEFAULT NULL,
    createddate  timestamp   DEFAULT CURRENT_TIMESTAMP,
    modifiedby   varchar(45) DEFAULT NULL,
    modifieddate timestamp   DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_cnf_sms_provider;
CREATE TABLE brainid_cnf_sms_provider
(
    id           varchar(50) NOT NULL,
    provider     varchar(100) DEFAULT NULL,
    providername varchar(45)  DEFAULT NULL,
    message      varchar(500) DEFAULT NULL,
    appkey       varchar(100) DEFAULT NULL,
    appsecret    varchar(500) DEFAULT NULL,
    templateid   varchar(45)  DEFAULT NULL,
    signname     varchar(45)  DEFAULT NULL,
    smssdkappid  varchar(45)  DEFAULT NULL,
    status       integer      DEFAULT NULL,
    description  varchar(500) DEFAULT NULL,
    instid       varchar(45)  DEFAULT NULL,
    createdby    varchar(45)  DEFAULT NULL,
    createddate  timestamp    DEFAULT CURRENT_TIMESTAMP,
    modifiedby   varchar(45)  DEFAULT NULL,
    modifieddate timestamp    DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_connectors;
CREATE TABLE brainid_connectors
(
    id           varchar(50) NOT NULL,
    connname     varchar(200) DEFAULT NULL,
    justintime   smallint     DEFAULT NULL,
    scheduler    varchar(45)  DEFAULT NULL,
    providerurl  varchar(400) DEFAULT NULL,
    principal    varchar(200) DEFAULT NULL,
    credentials  varchar(500) DEFAULT NULL,
    filters      varchar(400) DEFAULT NULL,
    status       varchar(45)  DEFAULT NULL,
    createdby    varchar(45)  DEFAULT NULL,
    createddate  timestamp    DEFAULT CURRENT_TIMESTAMP,
    modifiedby   varchar(45)  DEFAULT NULL,
    modifieddate timestamp    DEFAULT NULL,
    description  varchar(45)  DEFAULT NULL,
    instid       varchar(45) NOT NULL,
    appid        varchar(45)  DEFAULT NULL,
    appname      varchar(45)  DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_file_upload;
CREATE TABLE brainid_file_upload
(
    id          varchar(100) NOT NULL,
    filename    varchar(400) DEFAULT NULL,
    uploaded    bytea        NOT NULL,
    contentsize integer      DEFAULT NULL,
    contenttype varchar(100) DEFAULT NULL,
    createdby   varchar(45)  DEFAULT NULL,
    createddate timestamp    DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_group_member;
CREATE TABLE brainid_group_member
(
    id          varchar(100) NOT NULL DEFAULT '',
    groupid     varchar(100) NOT NULL,
    memberid    varchar(100) NOT NULL,
    type        varchar(45)  NOT NULL,
    createddate timestamp             DEFAULT CURRENT_TIMESTAMP,
    instid      varchar(45)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_group_member_groupid_memberid_type UNIQUE (groupid, memberid, type)
);

DROP TABLE IF EXISTS brainid_groups;
CREATE TABLE brainid_groups
(
    id           varchar(45) NOT NULL,
    groupcode    varchar(45)  DEFAULT NULL,
    groupname    varchar(100) DEFAULT NULL,
    category     varchar(20)  DEFAULT NULL,
    filters      text,
    orgidslist   text,
    resumetime   varchar(45)  DEFAULT NULL,
    suspendtime  varchar(45)  DEFAULT NULL,
    status       smallint     DEFAULT NULL,
    createdby    varchar(45)  DEFAULT NULL,
    isdefault    smallint     DEFAULT NULL,
    createddate  timestamp    DEFAULT CURRENT_TIMESTAMP,
    modifiedby   varchar(45)  DEFAULT NULL,
    modifieddate timestamp    DEFAULT NULL,
    description  varchar(500) DEFAULT NULL,
    instid       varchar(45) NOT NULL
);

DROP TABLE IF EXISTS brainid_history_connector;
CREATE TABLE brainid_history_connector
(
    id          varchar(45) NOT NULL,
    conname     varchar(200)  DEFAULT NULL,
    sourceid    varchar(45)   DEFAULT NULL,
    sourcename  varchar(500)  DEFAULT NULL,
    objectid    varchar(45)   DEFAULT NULL,
    objectname  varchar(500)  DEFAULT NULL,
    description varchar(1000) DEFAULT NULL,
    synctime    timestamp     DEFAULT CURRENT_TIMESTAMP,
    result      varchar(45)   DEFAULT NULL,
    instid      varchar(45) NOT NULL,
    topic       varchar(45)   DEFAULT NULL,
    actiontype  varchar(45)   DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_history_event;
CREATE TABLE brainid_history_event
(
    id              bigint      NOT NULL GENERATED BY DEFAULT AS IDENTITY,
    eventname       varchar(45) DEFAULT NULL,
    datatype        varchar(45) DEFAULT NULL,
    datacount       integer     DEFAULT NULL,
    executedatetime timestamp   DEFAULT CURRENT_TIMESTAMP,
    instid          varchar(45) NOT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_history_login;
CREATE TABLE brainid_history_login
(
    id            varchar(45)  NOT NULL,
    category      smallint              DEFAULT '1',
    sessionid     varchar(45)           DEFAULT NULL,
    userid        varchar(45)  NOT NULL,
    username      varchar(200) NOT NULL,
    displayname   varchar(45)           DEFAULT NULL,
    message       varchar(200)          DEFAULT NULL,
    sourceip      varchar(300)          DEFAULT NULL,
    country       varchar(100)          DEFAULT NULL,
    province      varchar(100)          DEFAULT NULL,
    city          varchar(100)          DEFAULT NULL,
    location      varchar(500)          DEFAULT NULL,
    logintype     varchar(45)           DEFAULT NULL,
    code          varchar(45)           DEFAULT NULL,
    provider      varchar(45)           DEFAULT NULL,
    browser       varchar(45)           DEFAULT NULL,
    platform      varchar(45)           DEFAULT NULL,
    application   varchar(45)           DEFAULT NULL,
    loginurl      varchar(450)          DEFAULT NULL,
    logintime     timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    logouttime    timestamp    NOT NULL DEFAULT '1970-01-01 00:00:00',
    sessionstatus integer               DEFAULT '1',
    instid        varchar(45)           DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_history_login_apps;
CREATE TABLE brainid_history_login_apps
(
    id          varchar(45) NOT NULL,
    sessionid   varchar(45)          DEFAULT NULL,
    logintime   timestamp   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    appid       varchar(45) NOT NULL,
    appname     varchar(45)          DEFAULT NULL,
    userid      varchar(45)          DEFAULT NULL,
    username    varchar(45)          DEFAULT NULL,
    displayname varchar(45)          DEFAULT NULL,
    instid      varchar(45) NOT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_history_provisions;
CREATE TABLE brainid_history_provisions
(
    id         varchar(50) NOT NULL,
    topic      varchar(45) DEFAULT NULL,
    actiontype varchar(45) DEFAULT NULL,
    content    text,
    sendtime   timestamp   DEFAULT CURRENT_TIMESTAMP,
    connected  smallint    DEFAULT NULL,
    instid     integer     DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_history_synchronizer;
CREATE TABLE brainid_history_synchronizer
(
    id         varchar(45) NOT NULL,
    syncid     varchar(45) NOT NULL,
    syncname   varchar(45)          DEFAULT NULL,
    objectid   varchar(45)          DEFAULT NULL,
    objectname varchar(45)          DEFAULT NULL,
    objecttype varchar(45)          DEFAULT NULL,
    synctime   timestamp   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    result     varchar(45)          DEFAULT NULL,
    instid     varchar(45) NOT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_history_system_logs;
CREATE TABLE brainid_history_system_logs
(
    id            varchar(45) NOT NULL,
    topic         varchar(100)         DEFAULT NULL,
    message       varchar(200)         DEFAULT NULL,
    messageaction varchar(45)          DEFAULT NULL,
    messageresult varchar(45)          DEFAULT NULL,
    userid        varchar(45)          DEFAULT NULL,
    username      varchar(45)          DEFAULT NULL,
    displayname   varchar(45)          DEFAULT NULL,
    executetime   timestamp   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    instid        varchar(45) NOT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_institutions;
CREATE TABLE brainid_institutions
(
    id            varchar(45)  NOT NULL,
    name          varchar(200) NOT NULL,
    fullname      varchar(100) DEFAULT NULL,
    division      varchar(45)  DEFAULT NULL,
    country       varchar(45)  DEFAULT NULL,
    region        varchar(45)  DEFAULT NULL,
    locality      varchar(45)  DEFAULT NULL,
    street        varchar(45)  DEFAULT NULL,
    contact       varchar(45)  DEFAULT NULL,
    address       varchar(200) DEFAULT NULL,
    postalcode    varchar(45)  DEFAULT NULL,
    phone         varchar(200) DEFAULT NULL,
    fax           varchar(200) DEFAULT NULL,
    email         varchar(45)  DEFAULT NULL,
    sortindex     integer      DEFAULT '0',
    logo          varchar(500) DEFAULT NULL,
    domain        varchar(200) DEFAULT NULL,
    fronttitle    varchar(200) DEFAULT NULL,
    consoledomain varchar(45)  DEFAULT NULL,
    consoletitle  varchar(200) DEFAULT NULL,
    captcha       varchar(45)  DEFAULT 'NONE,TEXT,ARITHMETIC',
    defaulturi    varchar(200) DEFAULT NULL,
    status        smallint     DEFAULT NULL,
    description   varchar(200) DEFAULT NULL,
    instid        varchar(45)  DEFAULT NULL,
    createdby     varchar(45)  DEFAULT NULL,
    createddate   timestamp    DEFAULT CURRENT_TIMESTAMP,
    modifiedby    varchar(45)  DEFAULT NULL,
    modifieddate  timestamp    DEFAULT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_institutions_domain UNIQUE (domain)
);

DROP TABLE IF EXISTS brainid_localization;
CREATE TABLE brainid_localization
(
    id          varchar(45) NOT NULL,
    property    varchar(200) DEFAULT NULL,
    status      integer      DEFAULT NULL,
    description varchar(500) DEFAULT NULL,
    langzh      varchar(500) DEFAULT NULL,
    langen      varchar(500) DEFAULT NULL,
    instid      varchar(45)  DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_organizations;
CREATE TABLE brainid_organizations
(
    id           varchar(45)  NOT NULL,
    orgcode      varchar(45)   DEFAULT NULL,
    orgname      varchar(200) NOT NULL,
    fullname     varchar(100)  DEFAULT NULL,
    type         varchar(45)   DEFAULT NULL,
    level        integer       DEFAULT NULL,
    parentid     varchar(45)   DEFAULT NULL,
    parentcode   varchar(45)   DEFAULT NULL,
    parentname   varchar(45)   DEFAULT NULL,
    codepath     varchar(500)  DEFAULT NULL,
    namepath     varchar(400)  DEFAULT NULL,
    description  varchar(200)  DEFAULT NULL,
    status       smallint      DEFAULT NULL,
    createdby    varchar(45)   DEFAULT NULL,
    createddate  timestamp     DEFAULT CURRENT_TIMESTAMP,
    modifiedby   varchar(45)   DEFAULT NULL,
    modifieddate timestamp     DEFAULT NULL,
    address      varchar(200)  DEFAULT NULL,
    postalcode   varchar(45)   DEFAULT NULL,
    phone        varchar(200)  DEFAULT NULL,
    fax          varchar(200)  DEFAULT NULL,
    sortindex    integer       DEFAULT '0',
    division     varchar(45)   DEFAULT NULL,
    country      varchar(45)   DEFAULT NULL,
    region       varchar(45)   DEFAULT NULL,
    locality     varchar(45)   DEFAULT NULL,
    street       varchar(45)   DEFAULT NULL,
    haschild     varchar(45)   DEFAULT NULL,
    contact      varchar(45)   DEFAULT NULL,
    email        varchar(45)   DEFAULT NULL,
    ldapdn       varchar(1000) DEFAULT NULL,
    instid       varchar(45)  NOT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_organizations_cast;
CREATE TABLE brainid_organizations_cast
(
    id           varchar(45)  NOT NULL,
    code         varchar(45)  DEFAULT NULL,
    name         varchar(200) NOT NULL,
    fullname     varchar(100) DEFAULT NULL,
    parentid     varchar(45)  DEFAULT NULL,
    parentname   varchar(45)  DEFAULT NULL,
    codepath     varchar(500) DEFAULT NULL,
    namepath     varchar(400) DEFAULT NULL,
    sortindex    integer      DEFAULT NULL,
    status       smallint     DEFAULT NULL,
    provider     varchar(45)  DEFAULT NULL,
    orgid        varchar(45)  DEFAULT NULL,
    orgparentid  varchar(45)  DEFAULT NULL,
    instid       varchar(45)  NOT NULL,
    createdby    varchar(45)  DEFAULT NULL,
    createddate  timestamp    DEFAULT CURRENT_TIMESTAMP,
    modifiedby   varchar(45)  DEFAULT NULL,
    modifieddate timestamp    DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_passkey_challenges;
CREATE TABLE brainid_passkey_challenges
(
    id             varchar(40) NOT NULL,
    user_id        varchar(40) DEFAULT NULL,
    challenge      text        NOT NULL,
    challenge_type varchar(20) NOT NULL,
    created_date   timestamp   NOT NULL,
    expires_date   timestamp   NOT NULL,
    status         integer     DEFAULT '0',
    inst_id        varchar(40) DEFAULT '1',
    PRIMARY KEY (id)
);

CREATE INDEX idx_brainid_passkey_challenges_user_id ON brainid_passkey_challenges (user_id);

CREATE INDEX idx_brainid_passkey_challenges_challenge_type ON brainid_passkey_challenges (challenge_type);

CREATE INDEX idx_brainid_passkey_challenges_expires_date ON brainid_passkey_challenges (expires_date);

CREATE INDEX idx_brainid_passkey_challenges_inst_id ON brainid_passkey_challenges (inst_id);

CREATE INDEX idx_brainid_passkey_challenges_status ON brainid_passkey_challenges (status);

CREATE INDEX idx_brainid_passkey_challenges_expires_date_status ON brainid_passkey_challenges (expires_date, status);

CREATE INDEX idx_brainid_passkey_challenges_user_id_challenge_type ON brainid_passkey_challenges (user_id, challenge_type);

DROP TABLE IF EXISTS brainid_permission;
CREATE TABLE brainid_permission
(
    id          varchar(50) NOT NULL,
    appid       varchar(50) DEFAULT NULL,
    groupid     varchar(50) DEFAULT NULL,
    resourceid  varchar(50) DEFAULT NULL,
    createdby   varchar(45) DEFAULT NULL,
    createddate timestamp   DEFAULT CURRENT_TIMESTAMP,
    status      integer     DEFAULT '1',
    instid      varchar(45) DEFAULT NULL
);

DROP TABLE IF EXISTS brainid_permission_role;
CREATE TABLE brainid_permission_role
(
    id          varchar(50) NOT NULL,
    appid       varchar(50) DEFAULT NULL,
    roleid      varchar(50) DEFAULT NULL,
    resourceid  varchar(50) DEFAULT NULL,
    createdby   varchar(45) DEFAULT NULL,
    createddate timestamp   DEFAULT CURRENT_TIMESTAMP,
    status      integer     DEFAULT '1',
    instid      varchar(45) DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_register;
CREATE TABLE brainid_register
(
    id           varchar(50) NOT NULL,
    displayname  varchar(200) DEFAULT NULL,
    workemail    varchar(100) DEFAULT NULL,
    workphone    varchar(50)  DEFAULT NULL,
    employees    integer      DEFAULT NULL,
    instname     varchar(200) DEFAULT NULL,
    status       integer      DEFAULT NULL,
    createdby    varchar(50)  DEFAULT NULL,
    createddate  timestamp    DEFAULT CURRENT_TIMESTAMP,
    modifiedby   varchar(50)  DEFAULT NULL,
    modifieddate timestamp    DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_remember_me;
CREATE TABLE brainid_remember_me
(
    id             varchar(45) NOT NULL,
    userid         varchar(45) DEFAULT NULL,
    username       varchar(45) DEFAULT NULL,
    lastlogintime  varchar(45) DEFAULT NULL,
    expirationtime varchar(45) DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_resources;
CREATE TABLE brainid_resources
(
    id             varchar(50) NOT NULL,
    resourcename   varchar(200) DEFAULT NULL,
    resourcetype   varchar(50)  DEFAULT NULL,
    resourceurl    varchar(500) DEFAULT NULL,
    permission     varchar(500) DEFAULT NULL,
    status         varchar(45)  DEFAULT NULL,
    description    varchar(500) DEFAULT NULL,
    createdby      varchar(45)  DEFAULT NULL,
    createddate    timestamp    DEFAULT CURRENT_TIMESTAMP,
    modifiedby     varchar(45)  DEFAULT NULL,
    modifieddate   timestamp    DEFAULT NULL,
    parentid       varchar(50)  DEFAULT NULL,
    parentname     varchar(200) DEFAULT NULL,
    appid          varchar(50)  DEFAULT NULL,
    resourceaction varchar(200) DEFAULT NULL,
    resourceicon   varchar(100) DEFAULT NULL,
    resourcestyle  varchar(500) DEFAULT NULL,
    sortindex      integer      DEFAULT NULL,
    instid         varchar(45) NOT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_role_member;
CREATE TABLE brainid_role_member
(
    id          varchar(100) NOT NULL DEFAULT '',
    roleid      varchar(100) NOT NULL,
    memberid    varchar(100) NOT NULL,
    type        varchar(45)  NOT NULL,
    createddate timestamp             DEFAULT CURRENT_TIMESTAMP,
    instid      varchar(45)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_role_member_roleid_memberid_type UNIQUE (roleid, memberid, type)
);

DROP TABLE IF EXISTS brainid_roles;
CREATE TABLE brainid_roles
(
    id           varchar(45) NOT NULL,
    rolecode     varchar(45)  DEFAULT NULL,
    rolename     varchar(100) DEFAULT NULL,
    category     varchar(20)  DEFAULT NULL,
    filters      text,
    orgidslist   text,
    resumetime   varchar(45)  DEFAULT NULL,
    suspendtime  varchar(45)  DEFAULT NULL,
    status       smallint     DEFAULT NULL,
    isdefault    smallint     DEFAULT NULL,
    createdby    varchar(45)  DEFAULT NULL,
    createddate  timestamp    DEFAULT CURRENT_TIMESTAMP,
    modifiedby   varchar(45)  DEFAULT NULL,
    modifieddate timestamp    DEFAULT NULL,
    description  varchar(500) DEFAULT NULL,
    instid       varchar(45) NOT NULL,
    appid        varchar(45)  DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_socials_associate;
CREATE TABLE brainid_socials_associate
(
    id             varchar(45)  NOT NULL,
    userid         varchar(45)  NOT NULL,
    username       varchar(45)  NOT NULL,
    provider       varchar(45)  NOT NULL,
    socialuserinfo text,
    socialuserid   varchar(100) NOT NULL,
    exattribute    text,
    accesstoken    text,
    createddate    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updateddate    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    transmission   varchar(45)           DEFAULT 'automatic',
    instid         varchar(45)  NOT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_socials_provider;
CREATE TABLE brainid_socials_provider
(
    id           varchar(45) NOT NULL,
    provider     varchar(45)  DEFAULT NULL,
    providername varchar(45)  DEFAULT NULL,
    icon         varchar(45)  DEFAULT NULL,
    clientid     varchar(100) DEFAULT NULL,
    clientsecret varchar(500) DEFAULT NULL,
    agentid      varchar(45)  DEFAULT NULL,
    display      varchar(45)  DEFAULT 'false',
    sortindex    integer      DEFAULT '1',
    scancode     varchar(45)  DEFAULT 'none',
    status       integer      DEFAULT '1',
    createdby    varchar(45)  DEFAULT NULL,
    createddate  timestamp    DEFAULT CURRENT_TIMESTAMP,
    modifiedby   varchar(45)  DEFAULT NULL,
    modifieddate timestamp    DEFAULT NULL,
    instid       varchar(45) NOT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_synchro_association;
CREATE TABLE brainid_synchro_association
(
    id              bigint NOT NULL GENERATED BY DEFAULT AS IDENTITY,
    syncid          bigint NOT NULL DEFAULT '0',
    name            varchar(64)     DEFAULT '',
    objecttype      varchar(10)     DEFAULT '',
    targetfield     varchar(64)     DEFAULT '',
    targetfieldname varchar(64)     DEFAULT '',
    sourcefield     varchar(64)     DEFAULT '',
    sourcefieldname varchar(64)     DEFAULT '',
    description     varchar(200)    DEFAULT '',
    createuser      bigint          DEFAULT '0',
    createtime      timestamp       DEFAULT NULL,
    updateuser      bigint          DEFAULT '0',
    updatetime      timestamp       DEFAULT NULL,
    instid          varchar(45)     DEFAULT '1',
    PRIMARY KEY (id)
);

CREATE INDEX idx_brainid_synchro_association_syncid ON brainid_synchro_association (syncid);

DROP TABLE IF EXISTS brainid_synchro_related;
CREATE TABLE brainid_synchro_related
(
    id                varchar(45) NOT NULL,
    objectid          varchar(45)   DEFAULT NULL,
    objectname        varchar(200)  DEFAULT NULL,
    objectdisplayname varchar(200)  DEFAULT NULL,
    objecttype        varchar(45)   DEFAULT NULL,
    syncid            varchar(100)  DEFAULT NULL,
    syncname          varchar(200)  DEFAULT NULL,
    originid          varchar(1000) DEFAULT NULL,
    originid2         varchar(200)  DEFAULT NULL,
    originid3         varchar(200)  DEFAULT NULL,
    instid            varchar(45)   DEFAULT NULL,
    synctime          timestamp     DEFAULT CURRENT_TIMESTAMP,
    originname        varchar(500)  DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_synchronizers;
CREATE TABLE brainid_synchronizers
(
    id                 varchar(50) NOT NULL,
    name               varchar(200)  DEFAULT NULL,
    service            varchar(45)   DEFAULT NULL,
    sourcetype         varchar(45)   DEFAULT NULL,
    scheduler          varchar(45)   DEFAULT NULL,
    providerurl        varchar(400)  DEFAULT NULL,
    driverclass        varchar(400)  DEFAULT NULL,
    principal          varchar(200)  DEFAULT NULL,
    credentials        varchar(500)  DEFAULT NULL,
    resumetime         varchar(45)   DEFAULT NULL,
    suspendtime        varchar(45)   DEFAULT NULL,
    userbasedn         varchar(200)  DEFAULT NULL,
    userfilters        varchar(4000) DEFAULT NULL,
    orgbasedn          varchar(200)  DEFAULT NULL,
    orgfilters         varchar(4000) DEFAULT NULL,
    msaddomain         varchar(45)   DEFAULT NULL,
    sslswitch          varchar(45)   DEFAULT NULL,
    truststore         varchar(45)   DEFAULT NULL,
    truststorepassword varchar(45)   DEFAULT NULL,
    syncstarttime      integer       DEFAULT '0',
    status             varchar(45)   DEFAULT NULL,
    createdby          varchar(45)   DEFAULT NULL,
    createddate        timestamp     DEFAULT CURRENT_TIMESTAMP,
    modifiedby         varchar(45)   DEFAULT NULL,
    modifieddate       timestamp     DEFAULT NULL,
    description        varchar(45)   DEFAULT NULL,
    instid             varchar(45) NOT NULL,
    appid              varchar(45)   DEFAULT NULL,
    appname            varchar(45)   DEFAULT NULL,
    PRIMARY KEY (id)
);

DROP TABLE IF EXISTS brainid_user_passkeys;
CREATE TABLE brainid_user_passkeys
(
    id              varchar(40)  NOT NULL,
    user_id         varchar(40)  NOT NULL,
    credential_id   varchar(500) NOT NULL,
    public_key      text         NOT NULL,
    display_name    varchar(100) DEFAULT NULL,
    device_type     varchar(50)  DEFAULT 'unknown',
    signature_count bigint       DEFAULT '0',
    created_date    timestamp    NOT NULL,
    last_used_date  timestamp    DEFAULT NULL,
    aaguid          varchar(100) DEFAULT NULL,
    inst_id         varchar(40)  DEFAULT '1',
    status          integer      DEFAULT '1',
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_user_passkeys_credential_id UNIQUE (credential_id)
);

CREATE INDEX idx_brainid_user_passkeys_user_id ON brainid_user_passkeys (user_id);

CREATE INDEX idx_brainid_user_passkeys_inst_id ON brainid_user_passkeys (inst_id);

CREATE INDEX idx_brainid_user_passkeys_created_date ON brainid_user_passkeys (created_date);

CREATE INDEX idx_brainid_user_passkeys_user_id_status ON brainid_user_passkeys (user_id, status);

DROP TABLE IF EXISTS brainid_userinfo;
CREATE TABLE brainid_userinfo
(
    id                   varchar(45)  NOT NULL,
    username             varchar(100) NOT NULL,
    password             varchar(500) NOT NULL,
    decipherable         varchar(500) NOT NULL,
    authntype            smallint      DEFAULT '1',
    mobile               varchar(45)   DEFAULT NULL,
    mobileverified       varchar(45)   DEFAULT NULL,
    email                varchar(45)   DEFAULT NULL,
    emailverified        smallint      DEFAULT NULL,
    displayname          varchar(45)   DEFAULT NULL,
    nickname             varchar(45)   DEFAULT NULL,
    picture              bytea,
    timezone             varchar(45)   DEFAULT 'Asia/Shanghai',
    locale               varchar(45)   DEFAULT 'zh_CN',
    preferredlanguage    varchar(45)   DEFAULT 'zh_CN',
    passwordquestion     varchar(45)   DEFAULT NULL,
    passwordanswer       varchar(45)   DEFAULT NULL,
    apploginauthntype    smallint      DEFAULT '0',
    apploginpassword     varchar(45)   DEFAULT NULL,
    protectedapps        varchar(450)  DEFAULT NULL,
    theme                varchar(45)   DEFAULT 'default',
    gridlist             smallint      DEFAULT '0',
    logincount           integer       DEFAULT '0',
    online               smallint      DEFAULT '0',
    status               smallint      DEFAULT '1',
    islocked             smallint      DEFAULT '1',
    unlocktime           timestamp     DEFAULT '2020-01-01 01:01:01',
    lastloginip          varchar(300)  DEFAULT NULL,
    lastlogintime        timestamp     DEFAULT '2020-01-01 01:01:01',
    lastlogofftime       timestamp     DEFAULT '2020-01-01 01:01:01',
    badpasswordtime      timestamp     DEFAULT '2020-01-01 01:01:01',
    badpasswordcount     smallint      DEFAULT NULL,
    passwordlastsettime  timestamp     DEFAULT '2020-01-01 01:01:01',
    passwordsettype      smallint      DEFAULT '0',
    sharedsecret         varchar(500)  DEFAULT NULL,
    sharedcounter        varchar(45)   DEFAULT '0',
    usertype             varchar(45)   DEFAULT 'Customer',
    userstate            varchar(45)   DEFAULT 'RESIDENT',
    employeenumber       varchar(45)   DEFAULT NULL,
    windowsaccount       varchar(45)   DEFAULT NULL,
    division             varchar(45)   DEFAULT NULL,
    costcenter           varchar(45)   DEFAULT NULL,
    organization         varchar(45)   DEFAULT NULL,
    departmentid         varchar(45)   DEFAULT NULL,
    department           varchar(45)   DEFAULT NULL,
    jobtitle             varchar(45)   DEFAULT NULL,
    joblevel             varchar(45)   DEFAULT NULL,
    managerid            varchar(45)   DEFAULT NULL,
    manager              varchar(45)   DEFAULT NULL,
    assistantid          varchar(45)   DEFAULT NULL,
    assistant            varchar(45)   DEFAULT NULL,
    entrydate            varchar(45)   DEFAULT NULL,
    startworkdate        varchar(45)   DEFAULT NULL,
    quitdate             varchar(45)   DEFAULT NULL,
    sortindex            smallint      DEFAULT '1',
    workemail            varchar(45)   DEFAULT NULL,
    workphonenumber      varchar(45)   DEFAULT NULL,
    workcountry          varchar(45)   DEFAULT 'CHN',
    workregion           varchar(45)   DEFAULT NULL,
    worklocality         varchar(45)   DEFAULT NULL,
    workstreetaddress    varchar(45)   DEFAULT NULL,
    workaddressformatted varchar(45)   DEFAULT NULL,
    workpostalcode       varchar(45)   DEFAULT NULL,
    workfax              varchar(45)   DEFAULT NULL,
    workofficename       varchar(500)  DEFAULT NULL,
    givenname            varchar(45)   DEFAULT NULL,
    middlename           varchar(45)   DEFAULT NULL,
    familyname           varchar(45)   DEFAULT NULL,
    honorificprefix      varchar(45)   DEFAULT NULL,
    honorificsuffix      varchar(45)   DEFAULT NULL,
    formattedname        varchar(400)  DEFAULT NULL,
    idtype               smallint      DEFAULT '0',
    idcardno             varchar(45)   DEFAULT NULL,
    education            varchar(200)  DEFAULT NULL,
    graduatefrom         varchar(500)  DEFAULT NULL,
    graduatedate         varchar(45)   DEFAULT NULL,
    married              smallint      DEFAULT '0',
    birthdate            varchar(45)   DEFAULT NULL,
    namezhspell          varchar(100)  DEFAULT NULL,
    namezhshortspell     varchar(45)   DEFAULT NULL,
    gender               smallint      DEFAULT NULL,
    website              varchar(50)   DEFAULT NULL,
    weixinfollow         smallint      DEFAULT NULL,
    defineim             varchar(45)   DEFAULT NULL,
    homeemail            varchar(45)   DEFAULT NULL,
    homephonenumber      varchar(45)   DEFAULT NULL,
    homecountry          varchar(45)   DEFAULT 'CHN',
    homeregion           varchar(45)   DEFAULT NULL,
    homelocality         varchar(45)   DEFAULT NULL,
    homestreetaddress    varchar(45)   DEFAULT NULL,
    homeaddressformatted varchar(45)   DEFAULT NULL,
    homepostalcode       varchar(45)   DEFAULT NULL,
    homefax              varchar(45)   DEFAULT NULL,
    extraattribute       varchar(4000) DEFAULT NULL,
    createdby            varchar(45)   DEFAULT NULL,
    createddate          timestamp     DEFAULT CURRENT_TIMESTAMP,
    modifiedby           varchar(45)   DEFAULT NULL,
    modifieddate         timestamp     DEFAULT NULL,
    description          varchar(400)  DEFAULT NULL,
    ldapdn               varchar(1000) DEFAULT NULL,
    instid               varchar(45)  NOT NULL,
    regionhistory        text,
    passwordhistory      text,
    PRIMARY KEY (id),
    CONSTRAINT uk_brainid_userinfo_username UNIQUE (username)
);

CREATE INDEX idx_brainid_userinfo_employeenumber ON brainid_userinfo (employeenumber);
UPDATE brainid_socials_provider
SET provider = 'brainid'
WHERE lower(provider) = ('max' || 'key');

UPDATE brainid_socials_associate
SET provider = 'brainid'
WHERE lower(provider) = ('max' || 'key');
ALTER TABLE IF EXISTS brainid_apps_extendapi_details
    RENAME TO brainid_apps_extended_api_details;

UPDATE brainid_apps
SET protocol = 'Extended_API'
WHERE protocol = 'Extend_API';

UPDATE brainid_apps
SET adapter = CASE adapter
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiAuthorizeEndpoint'
        THEN 'cn.tolim.brainid.communal.protocol.extend.endpoint.ExtendedApiAuthorizeEndpoint'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiMetadata'
        THEN 'cn.tolim.brainid.communal.protocol.extend.endpoint.ExtendedApiMetadataEndpoint'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiCndnsApiMailAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.CndnsApiMailAdapter'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiNeteaseQiyeMailAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.NeteaseQiyeMailAdapter'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiQQExmailAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.QQExmailAdapter'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiTimestampSignAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.TimestampSignAdapter'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiZentaoAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.ZentaoAdapter'
    ELSE adapter
END
WHERE adapter IN (
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiAuthorizeEndpoint',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiMetadata',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiCndnsApiMailAdapter',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiNeteaseQiyeMailAdapter',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiQQExmailAdapter',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiTimestampSignAdapter',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiZentaoAdapter'
);

UPDATE brainid_apps_adapters
SET adapter = CASE adapter
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiAuthorizeEndpoint'
        THEN 'cn.tolim.brainid.communal.protocol.extend.endpoint.ExtendedApiAuthorizeEndpoint'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiMetadata'
        THEN 'cn.tolim.brainid.communal.protocol.extend.endpoint.ExtendedApiMetadataEndpoint'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiCndnsApiMailAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.CndnsApiMailAdapter'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiNeteaseQiyeMailAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.NeteaseQiyeMailAdapter'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiQQExmailAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.QQExmailAdapter'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiTimestampSignAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.TimestampSignAdapter'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiZentaoAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.ZentaoAdapter'
    ELSE adapter
END
WHERE adapter IN (
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiAuthorizeEndpoint',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiMetadata',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiCndnsApiMailAdapter',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiNeteaseQiyeMailAdapter',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiQQExmailAdapter',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiTimestampSignAdapter',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiZentaoAdapter'
);
DELETE FROM brainid_groups duplicate_row
USING brainid_groups retained_row
WHERE duplicate_row.id = retained_row.id
  AND duplicate_row.ctid > retained_row.ctid;

ALTER TABLE brainid_groups
    ADD CONSTRAINT pk_brainid_groups PRIMARY KEY (id);

WITH ranked_permissions AS (
    SELECT ctid,
           row_number() OVER (
               PARTITION BY instid, appid, groupid, resourceid
               ORDER BY createddate NULLS LAST, id, ctid
           ) AS duplicate_number
    FROM brainid_permission
    WHERE status = 1
)
UPDATE brainid_permission permission_row
SET status = 9
FROM ranked_permissions
WHERE permission_row.ctid = ranked_permissions.ctid
  AND ranked_permissions.duplicate_number > 1;

CREATE UNIQUE INDEX IF NOT EXISTS uk_brainid_permission_active_subject
    ON brainid_permission (instid, appid, groupid, resourceid)
    WHERE status = 1;
ALTER TABLE brainid_userinfo
    ALTER COLUMN decipherable DROP NOT NULL;
CREATE INDEX IF NOT EXISTS idx_brainid_permission_role_instid_appid_roleid
    ON brainid_permission_role (instid, appid, roleid, status);

CREATE INDEX IF NOT EXISTS idx_brainid_role_member_instid_memberid
    ON brainid_role_member (instid, memberid, type);

CREATE INDEX IF NOT EXISTS idx_brainid_group_member_instid_memberid
    ON brainid_group_member (instid, memberid);

CREATE INDEX IF NOT EXISTS idx_brainid_resources_instid_appid_status
    ON brainid_resources (instid, appid, status);

UPDATE brainid_resources
SET permission = left(
        'legacy:' || regexp_replace(lower(id), '[^a-z0-9_.:-]', '-', 'g'),
        200)
WHERE permission IS NULL OR btrim(permission) = '';

WITH ranked_resources AS (
    SELECT ctid,
           row_number() OVER (
               PARTITION BY instid, appid, permission
               ORDER BY createddate NULLS LAST, id, ctid
           ) AS duplicate_number
    FROM brainid_resources
    WHERE status = '1'
)
UPDATE brainid_resources resource_row
SET status = '9'
FROM ranked_resources
WHERE resource_row.ctid = ranked_resources.ctid
  AND ranked_resources.duplicate_number > 1;

ALTER TABLE brainid_resources
    ALTER COLUMN permission SET NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_resources_instid_appid_permission
    ON brainid_resources (instid, appid, permission)
    WHERE status = '1';
ALTER TABLE brainid_file_upload ADD COLUMN IF NOT EXISTS instid VARCHAR(64);

CREATE INDEX IF NOT EXISTS idx_brainid_file_upload_instid
    ON brainid_file_upload (instid);
