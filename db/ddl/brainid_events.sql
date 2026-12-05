CREATE TABLE IF NOT EXISTS brainid_event
(
    id           varchar(45) NOT NULL,
    seq          bigserial   NOT NULL,
    instid       varchar(45) NOT NULL,
    orgid        varchar(45) DEFAULT NULL,
    actorid      varchar(45) DEFAULT NULL,
    actorname    varchar(128) DEFAULT NULL,
    eventtype    varchar(64) NOT NULL,
    aggregate    varchar(64) NOT NULL,
    aggregateid  varchar(64) NOT NULL,
    payload      text,
    previoushash varchar(64) DEFAULT NULL,
    hash         varchar(64) NOT NULL,
    occurreddate timestamp   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_event_instid_occurreddate
    ON brainid_event (instid, occurreddate);

CREATE INDEX IF NOT EXISTS idx_brainid_event_instid_aggregate_aggregateid
    ON brainid_event (instid, aggregate, aggregateid);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_event_seq
    ON brainid_event (seq);

CREATE UNIQUE INDEX IF NOT EXISTS idx_brainid_event_instid_previoushash
    ON brainid_event (instid, previoushash);

CREATE TABLE IF NOT EXISTS brainid_webhook_subscription
(
    id          varchar(45)   NOT NULL,
    instid      varchar(45)   NOT NULL,
    name        varchar(128)  NOT NULL,
    url         varchar(1024) NOT NULL,
    secret      varchar(255)  NOT NULL,
    eventtypes  varchar(1024) NOT NULL,
    status      smallint      NOT NULL DEFAULT 1,
    createdby   varchar(64)   DEFAULT NULL,
    createddate timestamp     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_webhook_subscription_instid_status
    ON brainid_webhook_subscription (instid, status);

CREATE TABLE IF NOT EXISTS brainid_webhook_delivery
(
    id             varchar(45) NOT NULL,
    instid         varchar(45) NOT NULL,
    subscriptionid varchar(45) NOT NULL,
    eventid        varchar(45) NOT NULL,
    status         varchar(16) NOT NULL,
    attempts       integer     DEFAULT 0,
    lasterror      varchar(1000) DEFAULT NULL,
    nextattempt    timestamp   DEFAULT NULL,
    createddate    timestamp   DEFAULT CURRENT_TIMESTAMP,
    delivereddate  timestamp   DEFAULT NULL,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_brainid_webhook_delivery_status_nextattempt
    ON brainid_webhook_delivery (status, nextattempt);

CREATE INDEX IF NOT EXISTS idx_brainid_webhook_delivery_subscriptionid
    ON brainid_webhook_delivery (subscriptionid);

CREATE INDEX IF NOT EXISTS idx_brainid_webhook_delivery_eventid
    ON brainid_webhook_delivery (eventid);