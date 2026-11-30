--
-- PostgreSQL database dump
--

\restrict ebHlJchd0otkiwowYEUHtLUqaNem79ppahPY41B9Eyeg0c2f9a3jHqgvyoWAMf5

-- Dumped from database version 13.22 (Debian 13.22-1.pgdg13+1)
-- Dumped by pg_dump version 18.6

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

SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: app_permissions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.app_permissions (
    id uuid NOT NULL,
    code character varying(80) NOT NULL,
    name character varying(120) NOT NULL,
    supports_assigned boolean DEFAULT false NOT NULL,
    CONSTRAINT ck_permission_code CHECK (((code)::text ~ '^[a-z]+:[a-z]+$'::text))
);


--
-- Name: app_role_permissions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.app_role_permissions (
    role_id uuid NOT NULL,
    permission_id uuid NOT NULL,
    data_scope character varying(16) NOT NULL,
    CONSTRAINT ck_role_permission_scope CHECK (((data_scope)::text = ANY ((ARRAY['ALL'::character varying, 'ASSIGNED'::character varying])::text[])))
);


--
-- Name: app_roles; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.app_roles (
    id uuid NOT NULL,
    code character varying(40) NOT NULL,
    name character varying(80) NOT NULL,
    enabled boolean DEFAULT true NOT NULL,
    built_in boolean DEFAULT false NOT NULL,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT ck_admin_role CHECK ((((code)::text <> 'ADMIN'::text) OR (enabled AND built_in))),
    CONSTRAINT ck_role_code CHECK (((code)::text ~ '^[A-Z][A-Z0-9_]*$'::text)),
    CONSTRAINT ck_role_name CHECK ((length(btrim((name)::text)) > 0))
);


--
-- Name: app_user_roles; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.app_user_roles (
    user_id uuid NOT NULL,
    role_id uuid NOT NULL
);


--
-- Name: app_users; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.app_users (
    id uuid NOT NULL,
    username character varying(80) NOT NULL,
    display_name character varying(80) NOT NULL,
    password_hash character varying(255) NOT NULL,
    enabled boolean DEFAULT true NOT NULL,
    must_change_password boolean DEFAULT true NOT NULL,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT ck_user_display_name CHECK ((length(btrim((display_name)::text)) > 0)),
    CONSTRAINT ck_user_password_hash CHECK ((length((password_hash)::text) > 0)),
    CONSTRAINT ck_user_username CHECK ((((username)::text = lower(btrim((username)::text))) AND (length((username)::text) > 0)))
);


--
-- Name: audit_events; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.audit_events (
    id uuid NOT NULL,
    actor_user_id uuid,
    actor_name character varying(80),
    action character varying(80) NOT NULL,
    target_type character varying(40) NOT NULL,
    target_id character varying(120),
    outcome character varying(16) NOT NULL,
    request_id character varying(100),
    summary text,
    occurred_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT ck_audit_outcome CHECK (((outcome)::text = ANY ((ARRAY['SUCCESS'::character varying, 'FAILURE'::character varying])::text[])))
);


--
-- Name: auth_login_attempts; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.auth_login_attempts (
    id uuid NOT NULL,
    username_hash character varying(64) NOT NULL,
    source_hash character varying(64) NOT NULL,
    attempted_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    successful boolean NOT NULL,
    CONSTRAINT ck_login_source_hash CHECK (((source_hash)::text ~ '^[0-9a-f]{64}$'::text)),
    CONSTRAINT ck_login_username_hash CHECK (((username_hash)::text ~ '^[0-9a-f]{64}$'::text))
);


--
-- Name: auth_refresh_tokens; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.auth_refresh_tokens (
    id uuid NOT NULL,
    session_id uuid NOT NULL,
    token_hash character varying(64) NOT NULL,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    consumed_at timestamp with time zone,
    revoked_at timestamp with time zone,
    parent_token_id uuid,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT ck_refresh_consumed CHECK (((consumed_at IS NULL) OR (consumed_at >= created_at))),
    CONSTRAINT ck_refresh_expiry CHECK ((expires_at > created_at)),
    CONSTRAINT ck_refresh_hash CHECK (((token_hash)::text ~ '^[0-9a-f]{64}$'::text)),
    CONSTRAINT ck_refresh_parent CHECK (((parent_token_id IS NULL) OR (parent_token_id <> id))),
    CONSTRAINT ck_refresh_revoked CHECK (((revoked_at IS NULL) OR (revoked_at >= created_at)))
);


--
-- Name: auth_sessions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.auth_sessions (
    id uuid NOT NULL,
    user_id uuid NOT NULL,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    revoked_at timestamp with time zone,
    revocation_reason character varying(80),
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT ck_session_expiry CHECK ((expires_at > created_at)),
    CONSTRAINT ck_session_revocation CHECK ((((revoked_at IS NULL) AND (revocation_reason IS NULL)) OR ((revoked_at IS NOT NULL) AND (revoked_at >= created_at) AND (revocation_reason IS NOT NULL))))
);


--
-- Data for Name: app_permissions; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.app_permissions (id, code, name, supports_assigned) FROM stdin;
31000000-0000-0000-0000-000000000001	dashboard:read	运营总览	t
31000000-0000-0000-0000-000000000002	order:read	查看工单	t
31000000-0000-0000-0000-000000000003	order:create	创建工单	f
31000000-0000-0000-0000-000000000004	order:assign	分派工单	t
31000000-0000-0000-0000-000000000005	order:receive	确认收货	t
31000000-0000-0000-0000-000000000006	order:diagnose	检测工单	t
31000000-0000-0000-0000-000000000007	order:quote	提交报价	t
31000000-0000-0000-0000-000000000008	order:approve	跳过报价或确认	t
31000000-0000-0000-0000-000000000009	order:confirm	客户确认	t
31000000-0000-0000-0000-000000000010	order:repair	维修工单	t
31000000-0000-0000-0000-000000000011	order:test	测试工单	t
31000000-0000-0000-0000-000000000012	order:ship	发货关闭	t
31000000-0000-0000-0000-000000000013	order:cancel	取消工单	t
31000000-0000-0000-0000-000000000014	user:manage	管理用户	f
31000000-0000-0000-0000-000000000015	role:manage	管理角色与授权	f
31000000-0000-0000-0000-000000000016	audit:read	查看安全审计	f
31000000-0000-0000-0000-000000000017	order:rework	创建返修单	t
31000000-0000-0000-0000-000000000018	order:procure	采购处理	t
31000000-0000-0000-0000-000000000019	order:parts	备件到货确认	t
31000000-0000-0000-0000-000000000020	order:outsource	外修跟踪	t
31000000-0000-0000-0000-000000000021	order:clean	清洁确认	t
31000000-0000-0000-0000-000000000022	order:return	退回客户	t
31000000-0000-0000-0000-000000000023	order:claim	领取未分配任务	t
31000000-0000-0000-0000-000000000024	storage:manage	管理文件存储迁移	f
31000000-0000-0000-0000-000000000025	catalog:manage	管理基础资料	f
31000000-0000-0000-0000-000000000026	inventory:manage	管理内部库存	f
31000000-0000-0000-0000-000000000027	assistant:use	使用知识助手	f
31000000-0000-0000-0000-000000000028	knowledge:read	读取知识库资料	f
31000000-0000-0000-0000-000000000030	order:delete	删除工单	f
\.


--
-- Data for Name: app_role_permissions; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.app_role_permissions (role_id, permission_id, data_scope) FROM stdin;
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000001	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000001	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000002	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000002	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000003	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000003	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000004	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000004	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000005	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000005	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000006	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000006	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000007	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000007	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000008	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000008	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000009	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000009	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000010	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000010	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000011	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000011	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000012	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000012	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000013	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000013	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000014	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000015	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000016	ALL
30000000-0000-0000-0000-000000000004	31000000-0000-0000-0000-000000000006	ASSIGNED
30000000-0000-0000-0000-000000000004	31000000-0000-0000-0000-000000000002	ALL
30000000-0000-0000-0000-000000000004	31000000-0000-0000-0000-000000000010	ASSIGNED
30000000-0000-0000-0000-000000000004	31000000-0000-0000-0000-000000000011	ASSIGNED
30000000-0000-0000-0000-000000000004	31000000-0000-0000-0000-000000000005	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000017	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000017	ALL
30000000-0000-0000-0000-000000000004	31000000-0000-0000-0000-000000000017	ASSIGNED
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000018	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000018	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000019	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000019	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000020	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000020	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000021	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000021	ALL
30000000-0000-0000-0000-000000000004	31000000-0000-0000-0000-000000000021	ASSIGNED
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000022	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000022	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000023	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000023	ALL
30000000-0000-0000-0000-000000000004	31000000-0000-0000-0000-000000000023	ASSIGNED
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000024	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000025	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000026	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000025	ALL
30000000-0000-0000-0000-000000000002	31000000-0000-0000-0000-000000000026	ALL
30000000-0000-0000-0000-000000000003	31000000-0000-0000-0000-000000000009	ALL
30000000-0000-0000-0000-000000000003	31000000-0000-0000-0000-000000000003	ALL
30000000-0000-0000-0000-000000000003	31000000-0000-0000-0000-000000000020	ALL
30000000-0000-0000-0000-000000000003	31000000-0000-0000-0000-000000000018	ALL
30000000-0000-0000-0000-000000000003	31000000-0000-0000-0000-000000000007	ALL
30000000-0000-0000-0000-000000000003	31000000-0000-0000-0000-000000000002	ALL
30000000-0000-0000-0000-000000000003	31000000-0000-0000-0000-000000000005	ALL
30000000-0000-0000-0000-000000000003	31000000-0000-0000-0000-000000000022	ALL
30000000-0000-0000-0000-000000000003	31000000-0000-0000-0000-000000000012	ALL
30000000-0000-0000-0000-000000000003	31000000-0000-0000-0000-000000000004	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000027	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000028	ALL
30000000-0000-0000-0000-000000000003	31000000-0000-0000-0000-000000000019	ALL
30000000-0000-0000-0000-000000000001	31000000-0000-0000-0000-000000000030	ALL
\.


--
-- Data for Name: app_roles; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.app_roles (id, code, name, enabled, built_in, created_at, updated_at, version) FROM stdin;
30000000-0000-0000-0000-000000000001	ADMIN	系统管理员	t	t	2026-09-15 05:05:55.703071+00	2026-09-15 05:05:55.703071+00	0
30000000-0000-0000-0000-000000000002	MANAGER	业务主管	t	t	2026-09-15 05:05:55.703071+00	2026-09-15 05:05:55.703071+00	0
30000000-0000-0000-0000-000000000004	TECHNICIAN	维修工程师	t	t	2026-09-15 05:05:55.703071+00	2026-09-15 10:07:54.03894+00	1
30000000-0000-0000-0000-000000000003	COMMERCIAL	业务员工	t	t	2026-09-15 05:05:55.703071+00	2026-09-16 06:17:02.837398+00	2
30000000-0000-0000-0000-000000000005	VISITOR	访客	t	t	2026-09-18 05:33:04.274292+00	2026-09-18 05:33:04.274292+00	0
\.



--
-- Data for Name: app_users; Type: TABLE DATA; Schema: public; Owner: -
--

-- Local demo accounts. All three use the example password DemoRbac!2026.
INSERT INTO public.app_users (id, username, display_name, password_hash, must_change_password)
VALUES
    (gen_random_uuid(), 'demo_admin', 'Demo Administrator', '$2a$12$xeib5zCfdtJGoKnjiBcd4OVUA2Y8TxiiALm.8Z22D8TmFQ74VpgNi', false),
    (gen_random_uuid(), 'demo_technician', 'Demo Technician', '$2a$12$.QZ7bHZq4TKTzULZWZfsD.EGsfw6sqUpILJeq9NS4I0tFn05YMr3W', false),
    (gen_random_uuid(), 'demo_visitor', 'Demo Visitor', '$2a$12$ByxWpRRJ9caQsckY7ND18.WbmvhleFp0mNSLqZSuzCXIu7VlX12.u', false);

-- Assign the demo roles after creating the accounts.
INSERT INTO public.app_user_roles (user_id, role_id)
SELECT u.id, r.id
FROM (VALUES
    ('demo_admin', 'ADMIN'),
    ('demo_technician', 'TECHNICIAN'),
    ('demo_visitor', 'VISITOR')
) AS demo(username, role_code)
JOIN public.app_users u ON u.username = demo.username
JOIN public.app_roles r ON r.code = demo.role_code;


--
-- Data for Name: audit_events; Type: TABLE DATA; Schema: public; Owner: -
--

-- Audit history starts empty.


--
-- Data for Name: auth_login_attempts; Type: TABLE DATA; Schema: public; Owner: -
--

-- Login history starts empty.


--
-- Data for Name: auth_refresh_tokens; Type: TABLE DATA; Schema: public; Owner: -
--

-- Refresh token history starts empty.


--
-- Data for Name: auth_sessions; Type: TABLE DATA; Schema: public; Owner: -
--

-- Session history starts empty.


--
-- Name: app_permissions app_permissions_code_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.app_permissions
    ADD CONSTRAINT app_permissions_code_key UNIQUE (code);


--
-- Name: app_permissions app_permissions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.app_permissions
    ADD CONSTRAINT app_permissions_pkey PRIMARY KEY (id);


--
-- Name: app_role_permissions app_role_permissions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.app_role_permissions
    ADD CONSTRAINT app_role_permissions_pkey PRIMARY KEY (role_id, permission_id);


--
-- Name: app_roles app_roles_code_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.app_roles
    ADD CONSTRAINT app_roles_code_key UNIQUE (code);


--
-- Name: app_roles app_roles_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.app_roles
    ADD CONSTRAINT app_roles_pkey PRIMARY KEY (id);


--
-- Name: app_user_roles app_user_roles_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.app_user_roles
    ADD CONSTRAINT app_user_roles_pkey PRIMARY KEY (user_id, role_id);


--
-- Name: app_users app_users_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.app_users
    ADD CONSTRAINT app_users_pkey PRIMARY KEY (id);


--
-- Name: app_users app_users_username_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.app_users
    ADD CONSTRAINT app_users_username_key UNIQUE (username);


--
-- Name: audit_events audit_events_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.audit_events
    ADD CONSTRAINT audit_events_pkey PRIMARY KEY (id);


--
-- Name: auth_login_attempts auth_login_attempts_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_login_attempts
    ADD CONSTRAINT auth_login_attempts_pkey PRIMARY KEY (id);


--
-- Name: auth_refresh_tokens auth_refresh_tokens_parent_token_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_refresh_tokens
    ADD CONSTRAINT auth_refresh_tokens_parent_token_id_key UNIQUE (parent_token_id);


--
-- Name: auth_refresh_tokens auth_refresh_tokens_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_refresh_tokens
    ADD CONSTRAINT auth_refresh_tokens_pkey PRIMARY KEY (id);


--
-- Name: auth_refresh_tokens auth_refresh_tokens_token_hash_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_refresh_tokens
    ADD CONSTRAINT auth_refresh_tokens_token_hash_key UNIQUE (token_hash);


--
-- Name: auth_sessions auth_sessions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_sessions
    ADD CONSTRAINT auth_sessions_pkey PRIMARY KEY (id);


--
-- Name: auth_refresh_tokens uq_refresh_id_session; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_refresh_tokens
    ADD CONSTRAINT uq_refresh_id_session UNIQUE (id, session_id);


--
-- Name: idx_audit_actor_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_audit_actor_time ON public.audit_events USING btree (actor_user_id, occurred_at DESC);


--
-- Name: idx_audit_request; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_audit_request ON public.audit_events USING btree (request_id);


--
-- Name: idx_audit_target; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_audit_target ON public.audit_events USING btree (target_type, target_id, occurred_at DESC);


--
-- Name: idx_audit_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_audit_time ON public.audit_events USING btree (occurred_at DESC, id);


--
-- Name: idx_login_attempt_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_login_attempt_time ON public.auth_login_attempts USING btree (attempted_at);


--
-- Name: idx_login_source_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_login_source_time ON public.auth_login_attempts USING btree (source_hash, attempted_at DESC);


--
-- Name: idx_login_username_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_login_username_time ON public.auth_login_attempts USING btree (username_hash, attempted_at DESC);


--
-- Name: idx_refresh_expiry; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_refresh_expiry ON public.auth_refresh_tokens USING btree (expires_at);


--
-- Name: idx_refresh_session; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_refresh_session ON public.auth_refresh_tokens USING btree (session_id);


--
-- Name: idx_role_permissions_permission; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_role_permissions_permission ON public.app_role_permissions USING btree (permission_id);


--
-- Name: idx_sessions_expiry; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_sessions_expiry ON public.auth_sessions USING btree (expires_at);


--
-- Name: idx_sessions_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_sessions_user ON public.auth_sessions USING btree (user_id, revoked_at, expires_at);


--
-- Name: idx_user_roles_role; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_roles_role ON public.app_user_roles USING btree (role_id, user_id);


--
-- Name: app_role_permissions app_role_permissions_permission_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.app_role_permissions
    ADD CONSTRAINT app_role_permissions_permission_id_fkey FOREIGN KEY (permission_id) REFERENCES public.app_permissions(id) ON DELETE RESTRICT;


--
-- Name: app_role_permissions app_role_permissions_role_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.app_role_permissions
    ADD CONSTRAINT app_role_permissions_role_id_fkey FOREIGN KEY (role_id) REFERENCES public.app_roles(id) ON DELETE RESTRICT;


--
-- Name: app_user_roles app_user_roles_role_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.app_user_roles
    ADD CONSTRAINT app_user_roles_role_id_fkey FOREIGN KEY (role_id) REFERENCES public.app_roles(id) ON DELETE RESTRICT;


--
-- Name: app_user_roles app_user_roles_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.app_user_roles
    ADD CONSTRAINT app_user_roles_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.app_users(id) ON DELETE RESTRICT;


--
-- Name: audit_events audit_events_actor_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.audit_events
    ADD CONSTRAINT audit_events_actor_user_id_fkey FOREIGN KEY (actor_user_id) REFERENCES public.app_users(id) ON DELETE RESTRICT;


--
-- Name: auth_refresh_tokens auth_refresh_tokens_session_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_refresh_tokens
    ADD CONSTRAINT auth_refresh_tokens_session_id_fkey FOREIGN KEY (session_id) REFERENCES public.auth_sessions(id) ON DELETE RESTRICT;


--
-- Name: auth_sessions auth_sessions_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_sessions
    ADD CONSTRAINT auth_sessions_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.app_users(id) ON DELETE RESTRICT;


--
-- Name: auth_refresh_tokens fk_refresh_parent_session; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.auth_refresh_tokens
    ADD CONSTRAINT fk_refresh_parent_session FOREIGN KEY (parent_token_id, session_id) REFERENCES public.auth_refresh_tokens(id, session_id) ON DELETE RESTRICT;


--
-- PostgreSQL database dump complete
--

\unrestrict ebHlJchd0otkiwowYEUHtLUqaNem79ppahPY41B9Eyeg0c2f9a3jHqgvyoWAMf5

