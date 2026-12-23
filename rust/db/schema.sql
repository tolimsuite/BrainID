--
-- PostgreSQL database dump
--


-- Dumped from database version 17.12
-- Dumped by pg_dump version 17.12

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- Name: citext; Type: EXTENSION; Schema: -; Owner: -
--

CREATE EXTENSION IF NOT EXISTS citext WITH SCHEMA public;


--
-- Name: EXTENSION citext; Type: COMMENT; Schema: -; Owner: -
--

COMMENT ON EXTENSION citext IS 'data type for case-insensitive character strings';


SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: brainid_app; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_app (
    id_ character varying(64) NOT NULL,
    name_ public.citext,
    code_ public.citext NOT NULL,
    client_id public.citext NOT NULL,
    client_secret character varying(100) NOT NULL,
    protocol_ character varying(300),
    type_ character varying(45),
    template_ character varying(45),
    icon_ character varying(300),
    init_login_type character varying(50),
    init_login_url character varying(500),
    authorization_type character varying(20),
    is_configured boolean DEFAULT false,
    is_enabled boolean NOT NULL,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false,
    open_api_scopes text,
    open_api_organization_ids text
);


--
-- Name: brainid_app_access_policy; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_app_access_policy (
    id_ character varying(64) NOT NULL,
    app_id character varying(64),
    subject_id character varying(64) NOT NULL,
    subject_type character varying(20) NOT NULL,
    is_enabled boolean DEFAULT true NOT NULL,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_app_account; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_app_account (
    id_ character varying(64) NOT NULL,
    app_id character varying(64),
    user_id character varying(64),
    account_ public.citext,
    password_ character varying(200),
    default_ boolean,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_app_cas_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_app_cas_config (
    id_ character varying(64) NOT NULL,
    app_id character varying(64) NOT NULL,
    service_urls json,
    ticket_time_to_live bigint,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false,
    pgt_time_to_live bigint
);


--
-- Name: brainid_app_cert; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_app_cert (
    id_ character varying(64) NOT NULL,
    app_id character varying(64),
    serial_ character varying(128),
    subject_ character varying(512),
    issuer_ character varying(512),
    begin_date timestamp without time zone,
    end_date timestamp without time zone,
    validity_ integer,
    sign_algo character varying(32),
    key_long integer,
    private_key text,
    public_key text,
    cert_ text,
    using_type character varying(64),
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_app_form_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_app_form_config (
    id_ character varying(64) NOT NULL,
    app_id character varying(64) NOT NULL,
    login_url character varying(500),
    username_field character varying(200),
    password_field character varying(500),
    password_encrypt_type character varying(20),
    password_encrypt_key character varying(500),
    username_encrypt_type character varying(20),
    username_encrypt_key character varying(500),
    submit_type character varying(20),
    other_field json,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_app_group; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_app_group (
    id_ character varying(64) NOT NULL,
    name_ public.citext NOT NULL,
    code_ public.citext NOT NULL,
    type_ character varying(20) NOT NULL,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    is_deleted boolean DEFAULT false,
    remark_ text
);


--
-- Name: brainid_app_group_association; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_app_group_association (
    id_ character varying(64) NOT NULL,
    group_id character varying(64) NOT NULL,
    app_id character varying(64) NOT NULL,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_app_jwt_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_app_jwt_config (
    id_ character varying(64) NOT NULL,
    app_id character varying(64) NOT NULL,
    redirect_url character varying(500),
    target_link_url character varying(200),
    binding_type character varying(20),
    id_token_subject_type character varying(20),
    id_token_time_to_live bigint,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false,
    post_logout_redirect_uri character varying(500)
);


--
-- Name: brainid_app_oidc_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_app_oidc_config (
    id_ character varying(64) NOT NULL,
    app_id character varying(64) NOT NULL,
    client_auth_methods json,
    auth_grant_types json,
    response_types json,
    redirect_uris text,
    post_logout_redirect_uris text,
    grant_scopes json,
    require_auth_consent boolean,
    require_proof_key boolean,
    token_endpoint_auth_signing_algorithm character varying(100),
    refresh_token_time_to_live bigint,
    authorization_code_time_to_live bigint,
    device_code_time_to_live bigint,
    access_token_time_to_live bigint,
    id_token_time_to_live bigint,
    id_token_signature_algorithm character varying(100),
    access_token_format character varying(100),
    reuse_refresh_token boolean,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_app_saml_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_app_saml_config (
    id_ character varying(64) NOT NULL,
    app_id character varying(64) NOT NULL,
    sp_entity_id character varying(500),
    acs_url character varying(1000),
    name_id_format character varying(50),
    name_id_value_type character varying(32),
    assertion_time_to_live bigint,
    sign_assertion boolean,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false,
    slo_url character varying(1000),
    sp_signing_certificate text,
    require_signed_requests boolean DEFAULT false NOT NULL,
    encrypt_assertion boolean DEFAULT false NOT NULL,
    sp_encryption_certificate text
);


--
-- Name: brainid_audit; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_audit (
    id_ character varying(64) NOT NULL,
    request_id character varying(100),
    session_id character varying(100),
    event_type character varying(100),
    event_param text,
    event_content text,
    event_result text,
    event_time timestamp without time zone,
    event_status character varying(10),
    actor_id character varying(100),
    actor_type character varying(10),
    actor_auth_type character varying(20),
    target_ json,
    user_agent json,
    geo_location json,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_authentication_policies; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_authentication_policies (
    id_ character varying(64) NOT NULL,
    name_ character varying(128) NOT NULL,
    priority_ integer DEFAULT 100 NOT NULL,
    effect_ character varying(16) NOT NULL,
    user_scope character varying(16) NOT NULL,
    time_scope character varying(16) NOT NULL,
    start_time timestamp with time zone,
    end_time timestamp with time zone,
    region_scope character varying(16) NOT NULL,
    require_mfa boolean DEFAULT false NOT NULL,
    is_enabled boolean DEFAULT true NOT NULL,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_authentication_policy_regions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_authentication_policy_regions (
    id_ character varying(64) NOT NULL,
    policy_id character varying(64) NOT NULL,
    region_code character varying(16) NOT NULL,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_authentication_policy_subjects; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_authentication_policy_subjects (
    id_ character varying(64) NOT NULL,
    policy_id character varying(64) NOT NULL,
    subject_type character varying(20) NOT NULL,
    subject_id character varying(64) NOT NULL,
    excluded boolean DEFAULT false NOT NULL,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_identity_provider; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_identity_provider (
    id_ character varying(64) NOT NULL,
    name_ character varying(50) NOT NULL,
    code_ public.citext NOT NULL,
    type_ character varying(50) NOT NULL,
    config_ json NOT NULL,
    category_ character varying(10) NOT NULL,
    is_enabled boolean DEFAULT false NOT NULL,
    is_displayed boolean DEFAULT false NOT NULL,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_identity_source; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_identity_source (
    id_ character varying(64) NOT NULL,
    name_ character varying(50) NOT NULL,
    code_ public.citext NOT NULL,
    provider_ character varying(50) NOT NULL,
    basic_config json,
    strategy_config json,
    job_config json,
    is_enabled boolean,
    is_configured boolean DEFAULT false,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_identity_source_event_record; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_identity_source_event_record (
    id_ character varying(64) NOT NULL,
    identity_source_id character varying(64) NOT NULL,
    action_type character varying(50) NOT NULL,
    object_id character varying(200) NOT NULL,
    object_name character varying(200) NOT NULL,
    object_type character varying(200) NOT NULL,
    event_time timestamp without time zone NOT NULL,
    status_ character varying(20) NOT NULL,
    desc_ text,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_identity_source_sync_history; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_identity_source_sync_history (
    id_ character varying(64) NOT NULL,
    batch_ character varying(64) NOT NULL,
    identity_source_id character varying(64) NOT NULL,
    created_count bigint,
    updated_count bigint,
    deleted_count bigint,
    skipped_count bigint,
    start_time timestamp without time zone NOT NULL,
    end_time timestamp without time zone,
    object_type character varying(64) NOT NULL,
    trigger_type character varying(64) NOT NULL,
    status_ character varying(20) NOT NULL,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_identity_source_sync_record; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_identity_source_sync_record (
    id_ character varying(64) NOT NULL,
    sync_history_id character varying(64) NOT NULL,
    action_type character varying(50) NOT NULL,
    object_id character varying(200) NOT NULL,
    object_name character varying(200) NOT NULL,
    object_type character varying(200) NOT NULL,
    status_ character varying(10) NOT NULL,
    desc_ text,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_mail_send_record; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_mail_send_record (
    id_ character varying(64) NOT NULL,
    subject_ text,
    sender_ character varying(100),
    receiver_ character varying(100),
    content_ text,
    type_ character varying(50),
    provider_ character varying(50),
    is_success boolean,
    send_time timestamp without time zone,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_mail_template; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_mail_template (
    id_ character varying(64) NOT NULL,
    type_ character varying(50) NOT NULL,
    sender_ character varying(200),
    subject_ text NOT NULL,
    content_ text NOT NULL,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_organization; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_organization (
    id_ character varying(64) NOT NULL,
    name_ public.citext NOT NULL,
    code_ public.citext NOT NULL,
    type_ character varying(64) NOT NULL,
    parent_id character varying(64),
    path_ text NOT NULL,
    display_path text NOT NULL,
    external_id character varying(128),
    data_origin character varying(64) NOT NULL,
    identity_source_id character varying(64),
    is_leaf boolean,
    is_enabled boolean NOT NULL,
    order_ bigint DEFAULT 9999,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_organization_member; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_organization_member (
    id_ character varying(64) NOT NULL,
    org_id character varying(100) NOT NULL,
    user_id character varying(64) NOT NULL,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_setting; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_setting (
    id_ character varying(64) NOT NULL,
    name_ public.citext NOT NULL,
    value_ text,
    desc_ character varying(100),
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_sms_send_record; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_sms_send_record (
    id_ character varying(64) NOT NULL,
    phone_ character varying(50),
    content_ text,
    type_ character varying(50),
    category_ character varying(50),
    provider_ character varying(50),
    is_success boolean,
    result_ text,
    send_time timestamp without time zone,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_third_party_user; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_third_party_user (
    id_ character varying(64) NOT NULL,
    union_id character varying(50),
    open_id character varying(50),
    idp_id character varying(64),
    idp_type character varying(50),
    email_ character varying(50),
    state_code character varying(20),
    mobile_ character varying(50),
    nick_name character varying(50),
    avatar_url character varying(255),
    addition_info text,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_user; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_user (
    id_ character varying(64) NOT NULL,
    username_ public.citext NOT NULL,
    password_ character varying(300) NOT NULL,
    email_ public.citext,
    phone_ character varying(50),
    phone_area_code character varying(50),
    full_name public.citext,
    nick_name character varying(50),
    avatar_ character varying(255),
    data_origin character varying(255) NOT NULL,
    identity_source_id character varying(64),
    email_verified boolean,
    phone_verified boolean,
    external_id character varying(100),
    expire_date date,
    lock_expired_time timestamp without time zone,
    need_change_password boolean,
    status_ character varying(20),
    auth_total bigint DEFAULT 0,
    last_auth_ip character varying(50),
    last_auth_time timestamp without time zone,
    expand_ text,
    last_update_password_time timestamp without time zone,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false,
    user_type character varying(32) DEFAULT 'user'::character varying NOT NULL
);


--
-- Name: brainid_user_detail; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_user_detail (
    id_ character varying(64) NOT NULL,
    user_id character varying(64) NOT NULL,
    id_type character varying(10),
    id_card public.citext,
    website_ character varying(100),
    address_ character varying(200),
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_user_group; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_user_group (
    id_ character varying(64) NOT NULL,
    name_ public.citext NOT NULL,
    code_ public.citext NOT NULL,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_user_group_member; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_user_group_member (
    id_ character varying(64) NOT NULL,
    group_id character varying(64) NOT NULL,
    user_id character varying(64) NOT NULL,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_user_history_password; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_user_history_password (
    id_ character varying(64) NOT NULL,
    user_id character varying(64),
    password_ character varying(300),
    change_time timestamp without time zone,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_user_idp_bind; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_user_idp_bind (
    id_ character varying(64) NOT NULL,
    user_id character varying(64),
    third_party_user_id character varying(64),
    bind_time timestamp without time zone DEFAULT now(),
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_user_mfa_credentials; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.brainid_user_mfa_credentials (
    id_ character varying(64) NOT NULL,
    user_id character varying(64) NOT NULL,
    method character varying(20) NOT NULL,
    secret_ text,
    last_used_step bigint,
    is_enabled boolean DEFAULT true NOT NULL,
    create_by character varying(64) NOT NULL,
    create_time timestamp without time zone DEFAULT now() NOT NULL,
    update_by character varying(64) NOT NULL,
    update_time timestamp without time zone DEFAULT now() NOT NULL,
    remark_ text,
    is_deleted boolean DEFAULT false
);


--
-- Name: brainid_app_access_policy brainid_app_access_policy_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_app_access_policy
    ADD CONSTRAINT brainid_app_access_policy_pkey PRIMARY KEY (id_);


--
-- Name: brainid_app_account brainid_app_account_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_app_account
    ADD CONSTRAINT brainid_app_account_pkey PRIMARY KEY (id_);


--
-- Name: brainid_app_cas_config brainid_app_cas_config_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_app_cas_config
    ADD CONSTRAINT brainid_app_cas_config_pkey PRIMARY KEY (id_);


--
-- Name: brainid_app_cert brainid_app_cert_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_app_cert
    ADD CONSTRAINT brainid_app_cert_pkey PRIMARY KEY (id_);


--
-- Name: brainid_app_form_config brainid_app_form_config_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_app_form_config
    ADD CONSTRAINT brainid_app_form_config_pkey PRIMARY KEY (id_);


--
-- Name: brainid_app_group_association brainid_app_group_association_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_app_group_association
    ADD CONSTRAINT brainid_app_group_association_pkey PRIMARY KEY (id_);


--
-- Name: brainid_app_group brainid_app_group_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_app_group
    ADD CONSTRAINT brainid_app_group_pkey PRIMARY KEY (id_);


--
-- Name: brainid_app_jwt_config brainid_app_jwt_config_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_app_jwt_config
    ADD CONSTRAINT brainid_app_jwt_config_pkey PRIMARY KEY (id_);


--
-- Name: brainid_app_oidc_config brainid_app_oidc_config_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_app_oidc_config
    ADD CONSTRAINT brainid_app_oidc_config_pkey PRIMARY KEY (id_);


--
-- Name: brainid_app brainid_app_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_app
    ADD CONSTRAINT brainid_app_pkey PRIMARY KEY (id_);


--
-- Name: brainid_app_saml_config brainid_app_saml_config_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_app_saml_config
    ADD CONSTRAINT brainid_app_saml_config_pkey PRIMARY KEY (id_);


--
-- Name: brainid_audit brainid_audit_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_audit
    ADD CONSTRAINT brainid_audit_pkey PRIMARY KEY (id_);


--
-- Name: brainid_authentication_policies brainid_authentication_policies_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_authentication_policies
    ADD CONSTRAINT brainid_authentication_policies_pkey PRIMARY KEY (id_);


--
-- Name: brainid_authentication_policy_regions brainid_authentication_policy_regions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_authentication_policy_regions
    ADD CONSTRAINT brainid_authentication_policy_regions_pkey PRIMARY KEY (id_);


--
-- Name: brainid_authentication_policy_subjects brainid_authentication_policy_subjects_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_authentication_policy_subjects
    ADD CONSTRAINT brainid_authentication_policy_subjects_pkey PRIMARY KEY (id_);


--
-- Name: brainid_identity_provider brainid_identity_provider_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_identity_provider
    ADD CONSTRAINT brainid_identity_provider_pkey PRIMARY KEY (id_);


--
-- Name: brainid_identity_source_event_record brainid_identity_source_event_record_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_identity_source_event_record
    ADD CONSTRAINT brainid_identity_source_event_record_pkey PRIMARY KEY (id_);


--
-- Name: brainid_identity_source brainid_identity_source_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_identity_source
    ADD CONSTRAINT brainid_identity_source_pkey PRIMARY KEY (id_);


--
-- Name: brainid_identity_source_sync_history brainid_identity_source_sync_history_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_identity_source_sync_history
    ADD CONSTRAINT brainid_identity_source_sync_history_pkey PRIMARY KEY (id_);


--
-- Name: brainid_identity_source_sync_record brainid_identity_source_sync_record_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_identity_source_sync_record
    ADD CONSTRAINT brainid_identity_source_sync_record_pkey PRIMARY KEY (id_);


--
-- Name: brainid_mail_send_record brainid_mail_send_record_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_mail_send_record
    ADD CONSTRAINT brainid_mail_send_record_pkey PRIMARY KEY (id_);


--
-- Name: brainid_mail_template brainid_mail_template_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_mail_template
    ADD CONSTRAINT brainid_mail_template_pkey PRIMARY KEY (id_);


--
-- Name: brainid_organization_member brainid_organization_member_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_organization_member
    ADD CONSTRAINT brainid_organization_member_pkey PRIMARY KEY (id_);


--
-- Name: brainid_organization brainid_organization_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_organization
    ADD CONSTRAINT brainid_organization_pkey PRIMARY KEY (id_);


--
-- Name: brainid_setting brainid_setting_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_setting
    ADD CONSTRAINT brainid_setting_pkey PRIMARY KEY (id_);


--
-- Name: brainid_sms_send_record brainid_sms_send_record_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_sms_send_record
    ADD CONSTRAINT brainid_sms_send_record_pkey PRIMARY KEY (id_);


--
-- Name: brainid_third_party_user brainid_third_party_user_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_third_party_user
    ADD CONSTRAINT brainid_third_party_user_pkey PRIMARY KEY (id_);


--
-- Name: brainid_user_detail brainid_user_detail_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_user_detail
    ADD CONSTRAINT brainid_user_detail_pkey PRIMARY KEY (id_);


--
-- Name: brainid_user_group_member brainid_user_group_member_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_user_group_member
    ADD CONSTRAINT brainid_user_group_member_pkey PRIMARY KEY (id_);


--
-- Name: brainid_user_group brainid_user_group_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_user_group
    ADD CONSTRAINT brainid_user_group_pkey PRIMARY KEY (id_);


--
-- Name: brainid_user_history_password brainid_user_history_password_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_user_history_password
    ADD CONSTRAINT brainid_user_history_password_pkey PRIMARY KEY (id_);


--
-- Name: brainid_user_idp_bind brainid_user_idp_bind_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_user_idp_bind
    ADD CONSTRAINT brainid_user_idp_bind_pkey PRIMARY KEY (id_);


--
-- Name: brainid_user_mfa_credentials brainid_user_mfa_credentials_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_user_mfa_credentials
    ADD CONSTRAINT brainid_user_mfa_credentials_pkey PRIMARY KEY (id_);


--
-- Name: brainid_user brainid_user_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_user
    ADD CONSTRAINT brainid_user_pkey PRIMARY KEY (id_);


--
-- Name: brainid_user_mfa_credentials uq_user_mfa_credentials_user_method; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_user_mfa_credentials
    ADD CONSTRAINT uq_user_mfa_credentials_user_method UNIQUE (user_id, method);


--
-- Name: idx_authentication_policies_enabled_priority; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_authentication_policies_enabled_priority ON public.brainid_authentication_policies USING btree (is_enabled, priority_, create_time);


--
-- Name: idx_authentication_policy_regions_code; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_authentication_policy_regions_code ON public.brainid_authentication_policy_regions USING btree (region_code);


--
-- Name: idx_authentication_policy_regions_policy; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_authentication_policy_regions_policy ON public.brainid_authentication_policy_regions USING btree (policy_id);


--
-- Name: idx_authentication_policy_subjects_policy; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_authentication_policy_subjects_policy ON public.brainid_authentication_policy_subjects USING btree (policy_id);


--
-- Name: idx_authentication_policy_subjects_subject; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_authentication_policy_subjects_subject ON public.brainid_authentication_policy_subjects USING btree (subject_type, subject_id);


--
-- Name: idx_user_mfa_credentials_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_mfa_credentials_user ON public.brainid_user_mfa_credentials USING btree (user_id);


--
-- Name: uk_app_access_policy; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_app_access_policy ON public.brainid_app_access_policy USING btree (app_id, subject_id, is_deleted);


--
-- Name: uk_app_account; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_app_account ON public.brainid_app_account USING btree (app_id, user_id, account_, is_deleted);


--
-- Name: uk_app_account_default; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_app_account_default ON public.brainid_app_account USING btree (app_id, user_id, default_, is_deleted);


--
-- Name: uk_app_client_id; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_app_client_id ON public.brainid_app USING btree (client_id, is_deleted);


--
-- Name: uk_app_code; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_app_code ON public.brainid_app USING btree (code_, is_deleted);


--
-- Name: uk_app_group_association; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_app_group_association ON public.brainid_app_group_association USING btree (group_id, app_id, is_deleted);


--
-- Name: uk_cas_appid; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_cas_appid ON public.brainid_app_cas_config USING btree (app_id, is_deleted);


--
-- Name: uk_form_appid; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_form_appid ON public.brainid_app_form_config USING btree (app_id, is_deleted);


--
-- Name: uk_identity_provider_code; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_identity_provider_code ON public.brainid_identity_provider USING btree (code_, is_deleted);


--
-- Name: uk_identity_source_code; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_identity_source_code ON public.brainid_identity_source USING btree (code_, is_deleted);


--
-- Name: uk_jwt_appid; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_jwt_appid ON public.brainid_app_jwt_config USING btree (app_id, is_deleted);


--
-- Name: uk_mail_template_type; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_mail_template_type ON public.brainid_mail_template USING btree (type_, is_deleted);


--
-- Name: uk_oidc_appid; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_oidc_appid ON public.brainid_app_oidc_config USING btree (app_id, is_deleted);


--
-- Name: uk_organization_code; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_organization_code ON public.brainid_organization USING btree (code_, is_deleted);


--
-- Name: uk_organization_member; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_organization_member ON public.brainid_organization_member USING btree (org_id, user_id, is_deleted);


--
-- Name: uk_saml_appid; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_saml_appid ON public.brainid_app_saml_config USING btree (app_id, is_deleted);


--
-- Name: uk_setting_name; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_setting_name ON public.brainid_setting USING btree (name_, is_deleted);


--
-- Name: uk_user_detail_id_card; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_user_detail_id_card ON public.brainid_user_detail USING btree (id_card, is_deleted);


--
-- Name: uk_user_detail_user; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_user_detail_user ON public.brainid_user_detail USING btree (user_id, is_deleted);


--
-- Name: uk_user_email; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_user_email ON public.brainid_user USING btree (email_, is_deleted);


--
-- Name: uk_user_group_code; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_user_group_code ON public.brainid_user_group USING btree (code_, is_deleted);


--
-- Name: uk_user_group_member; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_user_group_member ON public.brainid_user_group_member USING btree (group_id, user_id, is_deleted);


--
-- Name: uk_user_group_name; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_user_group_name ON public.brainid_user_group USING btree (name_, is_deleted);


--
-- Name: uk_user_idp_bind; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_user_idp_bind ON public.brainid_user_idp_bind USING btree (user_id, third_party_user_id, is_deleted);


--
-- Name: uk_user_phone; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_user_phone ON public.brainid_user USING btree (phone_, phone_area_code, is_deleted);


--
-- Name: uk_user_username; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_user_username ON public.brainid_user USING btree (username_, is_deleted);


--
-- Name: brainid_authentication_policy_regions fk_authentication_policy_regions_policy; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_authentication_policy_regions
    ADD CONSTRAINT fk_authentication_policy_regions_policy FOREIGN KEY (policy_id) REFERENCES public.brainid_authentication_policies(id_) ON DELETE CASCADE;


--
-- Name: brainid_authentication_policy_subjects fk_authentication_policy_subjects_policy; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_authentication_policy_subjects
    ADD CONSTRAINT fk_authentication_policy_subjects_policy FOREIGN KEY (policy_id) REFERENCES public.brainid_authentication_policies(id_) ON DELETE CASCADE;


--
-- Name: brainid_user_mfa_credentials fk_user_mfa_credentials_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.brainid_user_mfa_credentials
    ADD CONSTRAINT fk_user_mfa_credentials_user FOREIGN KEY (user_id) REFERENCES public.brainid_user(id_) ON DELETE CASCADE;


--
-- PostgreSQL database dump complete
--


