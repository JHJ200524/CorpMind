CREATE OR REPLACE FUNCTION app_current_domain_id()
RETURNS BIGINT
LANGUAGE SQL
STABLE
AS $$
    SELECT NULLIF(current_setting('app.domain_id', true), '')::BIGINT
$$;

CREATE TABLE tenants (
    id BIGSERIAL PRIMARY KEY,
    tenant_code VARCHAR(64) NOT NULL UNIQUE,
    tenant_name VARCHAR(128) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    settings_json JSONB NOT NULL DEFAULT '{}'::JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    username VARCHAR(64) NOT NULL,
    display_name VARCHAR(128) NOT NULL,
    email VARCHAR(128),
    password_hash VARCHAR(255),
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    profile_json JSONB NOT NULL DEFAULT '{}'::JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_users_domain_username UNIQUE (domain_id, username)
);

CREATE TABLE roles (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    role_code VARCHAR(64) NOT NULL,
    role_name VARCHAR(128) NOT NULL,
    description TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_roles_domain_code UNIQUE (domain_id, role_code)
);

CREATE TABLE permissions (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    permission_code VARCHAR(128) NOT NULL,
    permission_name VARCHAR(128) NOT NULL,
    description TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_permissions_domain_code UNIQUE (domain_id, permission_code)
);

CREATE TABLE user_roles (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    user_id BIGINT NOT NULL REFERENCES users (id),
    role_id BIGINT NOT NULL REFERENCES roles (id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_user_roles UNIQUE (domain_id, user_id, role_id)
);

CREATE TABLE role_permissions (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    role_id BIGINT NOT NULL REFERENCES roles (id),
    permission_id BIGINT NOT NULL REFERENCES permissions (id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_role_permissions UNIQUE (domain_id, role_id, permission_id)
);

CREATE TABLE knowledge_bases (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    code VARCHAR(64) NOT NULL,
    name VARCHAR(128) NOT NULL,
    description TEXT,
    visibility VARCHAR(32) NOT NULL DEFAULT 'PRIVATE',
    chunk_strategy VARCHAR(32) NOT NULL,
    chunk_size INTEGER NOT NULL DEFAULT 512,
    chunk_overlap INTEGER NOT NULL DEFAULT 64,
    chunk_config JSONB NOT NULL DEFAULT '{}'::JSONB,
    embedding_model VARCHAR(128),
    retrieval_config JSONB NOT NULL DEFAULT '{}'::JSONB,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_knowledge_bases_domain_code UNIQUE (domain_id, code)
);

CREATE TABLE documents_meta (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    kb_id BIGINT NOT NULL REFERENCES knowledge_bases (id),
    source_name VARCHAR(255) NOT NULL,
    object_key VARCHAR(512) NOT NULL,
    file_type VARCHAR(32) NOT NULL,
    file_size BIGINT,
    parse_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    index_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    preview_summary TEXT,
    preview_meta JSONB NOT NULL DEFAULT '{}'::JSONB,
    metadata_json JSONB NOT NULL DEFAULT '{}'::JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_documents_meta_kb_source_name ON documents_meta (kb_id, source_name);
CREATE INDEX idx_documents_meta_domain_status_created_at ON documents_meta (domain_id, status, created_at DESC);
CREATE INDEX idx_documents_meta_domain_index_status_created_at ON documents_meta (domain_id, index_status, created_at DESC);

CREATE TABLE sessions (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    user_id BIGINT NOT NULL REFERENCES users (id),
    kb_id BIGINT NOT NULL REFERENCES knowledge_bases (id),
    title VARCHAR(255),
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    context_window INTEGER NOT NULL DEFAULT 12,
    last_turn_no INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_sessions_domain_user_kb_updated_at ON sessions (domain_id, user_id, kb_id, updated_at DESC);

CREATE TABLE conversations (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    session_id BIGINT NOT NULL REFERENCES sessions (id),
    turn_no INTEGER NOT NULL,
    user_question TEXT NOT NULL,
    assistant_answer TEXT,
    references_json JSONB NOT NULL DEFAULT '[]'::JSONB,
    trace_id VARCHAR(128),
    token_usage_json JSONB NOT NULL DEFAULT '{}'::JSONB,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_conversations_domain_session_turn UNIQUE (domain_id, session_id, turn_no)
);

CREATE INDEX idx_conversations_session_created_at ON conversations (session_id, created_at DESC);
CREATE INDEX idx_conversations_domain_session_status_created_at ON conversations (domain_id, session_id, status, created_at DESC);

CREATE TABLE audit_logs (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    user_id BIGINT REFERENCES users (id),
    action VARCHAR(64) NOT NULL,
    resource_type VARCHAR(64) NOT NULL,
    resource_id VARCHAR(128),
    result VARCHAR(32) NOT NULL DEFAULT 'SUCCESS',
    detail_json JSONB NOT NULL DEFAULT '{}'::JSONB,
    trace_id VARCHAR(128),
    ip_address VARCHAR(128),
    user_agent VARCHAR(512),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_domain_created_at ON audit_logs (domain_id, created_at DESC);
CREATE INDEX idx_audit_logs_domain_action_created_at ON audit_logs (domain_id, action, created_at DESC);

CREATE TABLE feedback (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    turn_id BIGINT NOT NULL REFERENCES conversations (id),
    user_id BIGINT NOT NULL REFERENCES users (id),
    rating SMALLINT NOT NULL,
    correction_suggestion TEXT,
    extra_json JSONB NOT NULL DEFAULT '{}'::JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_feedback_domain_turn_user UNIQUE (domain_id, turn_id, user_id),
    CONSTRAINT ck_feedback_rating CHECK (rating IN (-1, 0, 1))
);

CREATE TABLE t_outbox_event (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    topic VARCHAR(128) NOT NULL,
    event_type VARCHAR(128) NOT NULL,
    aggregate_type VARCHAR(128),
    aggregate_id VARCHAR(128),
    payload_json JSONB NOT NULL DEFAULT '{}'::JSONB,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    retry_count INTEGER NOT NULL DEFAULT 0,
    next_retry_at TIMESTAMPTZ,
    trace_id VARCHAR(128),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_outbox_domain_status_created_at ON t_outbox_event (domain_id, status, created_at DESC);

CREATE TABLE ingestion_tasks (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    kb_id BIGINT NOT NULL REFERENCES knowledge_bases (id),
    document_id BIGINT REFERENCES documents_meta (id),
    source_name VARCHAR(255) NOT NULL,
    object_key VARCHAR(512) NOT NULL,
    document_type VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    progress INTEGER NOT NULL DEFAULT 0,
    error_message TEXT,
    payload JSONB NOT NULL DEFAULT '{}'::JSONB,
    started_at TIMESTAMPTZ,
    finished_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_ingestion_tasks_kb_status_created_at ON ingestion_tasks (kb_id, status, created_at DESC);

CREATE TABLE eval_results (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    batch_no VARCHAR(64) NOT NULL,
    kb_id BIGINT REFERENCES knowledge_bases (id),
    dataset_scope JSONB NOT NULL DEFAULT '{}'::JSONB,
    faithfulness_score NUMERIC(5, 4),
    relevancy_score NUMERIC(5, 4),
    context_recall_score NUMERIC(5, 4),
    metrics_json JSONB NOT NULL DEFAULT '{}'::JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_eval_results_domain_batch UNIQUE (domain_id, batch_no)
);

CREATE TABLE user_password_credentials (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    user_id BIGINT NOT NULL REFERENCES users (id),
    password_hash VARCHAR(255) NOT NULL,
    password_salt VARCHAR(255),
    password_updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    password_version BIGINT NOT NULL DEFAULT 1,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_user_password_credentials_user UNIQUE (user_id)
);

CREATE INDEX idx_user_password_credentials_domain_status_user
    ON user_password_credentials (domain_id, status, user_id);

CREATE TABLE user_oauth_bindings (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    provider VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL REFERENCES users (id),
    union_id VARCHAR(128),
    open_id VARCHAR(128),
    binding_status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    metadata_json JSONB NOT NULL DEFAULT '{}'::JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uk_user_oauth_bindings_domain_provider_union_id
    ON user_oauth_bindings (domain_id, provider, union_id)
    WHERE union_id IS NOT NULL;

CREATE UNIQUE INDEX uk_user_oauth_bindings_domain_provider_open_id
    ON user_oauth_bindings (domain_id, provider, open_id)
    WHERE open_id IS NOT NULL;

CREATE INDEX idx_user_oauth_bindings_domain_status_user
    ON user_oauth_bindings (domain_id, binding_status, user_id);

CREATE TABLE auth_refresh_token_families (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    family_id VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL REFERENCES users (id),
    client_id VARCHAR(128) NOT NULL,
    device_hash VARCHAR(256) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    revoked_reason VARCHAR(128),
    expires_at TIMESTAMPTZ NOT NULL,
    last_rotated_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_auth_refresh_token_families_family_id UNIQUE (family_id)
);

CREATE INDEX idx_auth_refresh_token_families_domain_user_status
    ON auth_refresh_token_families (domain_id, user_id, status, expires_at DESC);

CREATE TABLE auth_refresh_tokens (
    id BIGSERIAL PRIMARY KEY,
    domain_id BIGINT NOT NULL REFERENCES tenants (id),
    token_id VARCHAR(64) NOT NULL,
    family_id VARCHAR(64) NOT NULL REFERENCES auth_refresh_token_families (family_id),
    user_id BIGINT NOT NULL REFERENCES users (id),
    token_hash VARCHAR(128) NOT NULL,
    parent_token_id VARCHAR(64),
    access_jti VARCHAR(128),
    token_version BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    access_expires_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_auth_refresh_tokens_token_id UNIQUE (token_id),
    CONSTRAINT uk_auth_refresh_tokens_token_hash UNIQUE (token_hash)
);

CREATE INDEX idx_auth_refresh_tokens_domain_family_status
    ON auth_refresh_tokens (domain_id, family_id, status, expires_at DESC);

CREATE INDEX idx_auth_refresh_tokens_domain_user_status
    ON auth_refresh_tokens (domain_id, user_id, status, expires_at DESC);

INSERT INTO tenants (id, tenant_code, tenant_name, status, settings_json)
VALUES (1, 'corp-root', 'CorpMind Root Tenant', 'ACTIVE', '{}'::JSONB)
ON CONFLICT (id) DO NOTHING;

INSERT INTO users (id, domain_id, username, display_name, email, password_hash, status, profile_json)
VALUES (
    1001,
    1,
    'admin',
    'CorpMind Admin',
    'admin@corpmind.local',
    '{bcrypt}$2a$10$7EqJtq98hPqEX7fNZaFWoO.jv8lA4Z4efQjKf6zjQ0lqF4A0f6O5K',
    'ACTIVE',
    '{"deptId":"dept-admin"}'::JSONB
)
ON CONFLICT (id) DO NOTHING;

INSERT INTO roles (id, domain_id, role_code, role_name, description)
VALUES
    (1001, 1, 'SYSTEM_ADMIN', 'System Admin', 'Full control for the tenant'),
    (1002, 1, 'USER', 'User', 'Standard authenticated user')
ON CONFLICT (id) DO NOTHING;

INSERT INTO user_roles (domain_id, user_id, role_id)
VALUES
    (1, 1001, 1001),
    (1, 1001, 1002)
ON CONFLICT DO NOTHING;

INSERT INTO user_password_credentials (
    domain_id,
    user_id,
    password_hash,
    password_salt,
    password_updated_at,
    password_version,
    status
)
VALUES (
    1,
    1001,
    '{bcrypt}$2a$10$7EqJtq98hPqEX7fNZaFWoO.jv8lA4Z4efQjKf6zjQ0lqF4A0f6O5K',
    NULL,
    NOW(),
    1,
    'ACTIVE'
)
ON CONFLICT (user_id) DO NOTHING;

INSERT INTO user_oauth_bindings (
    domain_id,
    provider,
    user_id,
    union_id,
    open_id,
    binding_status,
    metadata_json
)
VALUES (
    1,
    'wechat_open',
    1001,
    'wx-union-admin',
    'wx-open-admin',
    'ACTIVE',
    '{"seed":true}'::JSONB
)
ON CONFLICT DO NOTHING;

SELECT setval(pg_get_serial_sequence('tenants', 'id'), COALESCE((SELECT MAX(id) FROM tenants), 1), true);
SELECT setval(pg_get_serial_sequence('users', 'id'), COALESCE((SELECT MAX(id) FROM users), 1), true);
SELECT setval(pg_get_serial_sequence('roles', 'id'), COALESCE((SELECT MAX(id) FROM roles), 1), true);

ALTER TABLE users ENABLE ROW LEVEL SECURITY;
ALTER TABLE users FORCE ROW LEVEL SECURITY;
CREATE POLICY users_domain_policy ON users
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());

ALTER TABLE roles ENABLE ROW LEVEL SECURITY;
ALTER TABLE roles FORCE ROW LEVEL SECURITY;
CREATE POLICY roles_domain_policy ON roles
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());

ALTER TABLE permissions ENABLE ROW LEVEL SECURITY;
ALTER TABLE permissions FORCE ROW LEVEL SECURITY;
CREATE POLICY permissions_domain_policy ON permissions
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());

ALTER TABLE user_roles ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_roles FORCE ROW LEVEL SECURITY;
CREATE POLICY user_roles_domain_policy ON user_roles
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());

ALTER TABLE role_permissions ENABLE ROW LEVEL SECURITY;
ALTER TABLE role_permissions FORCE ROW LEVEL SECURITY;
CREATE POLICY role_permissions_domain_policy ON role_permissions
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());

ALTER TABLE knowledge_bases ENABLE ROW LEVEL SECURITY;
ALTER TABLE knowledge_bases FORCE ROW LEVEL SECURITY;
CREATE POLICY knowledge_bases_domain_policy ON knowledge_bases
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());

ALTER TABLE documents_meta ENABLE ROW LEVEL SECURITY;
ALTER TABLE documents_meta FORCE ROW LEVEL SECURITY;
CREATE POLICY documents_meta_domain_policy ON documents_meta
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());

ALTER TABLE sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE sessions FORCE ROW LEVEL SECURITY;
CREATE POLICY sessions_domain_policy ON sessions
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());

ALTER TABLE conversations ENABLE ROW LEVEL SECURITY;
ALTER TABLE conversations FORCE ROW LEVEL SECURITY;
CREATE POLICY conversations_domain_policy ON conversations
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());

ALTER TABLE audit_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE audit_logs FORCE ROW LEVEL SECURITY;
CREATE POLICY audit_logs_domain_policy ON audit_logs
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());

ALTER TABLE feedback ENABLE ROW LEVEL SECURITY;
ALTER TABLE feedback FORCE ROW LEVEL SECURITY;
CREATE POLICY feedback_domain_policy ON feedback
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());

ALTER TABLE t_outbox_event ENABLE ROW LEVEL SECURITY;
ALTER TABLE t_outbox_event FORCE ROW LEVEL SECURITY;
CREATE POLICY outbox_domain_policy ON t_outbox_event
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());

ALTER TABLE ingestion_tasks ENABLE ROW LEVEL SECURITY;
ALTER TABLE ingestion_tasks FORCE ROW LEVEL SECURITY;
CREATE POLICY ingestion_tasks_domain_policy ON ingestion_tasks
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());

ALTER TABLE eval_results ENABLE ROW LEVEL SECURITY;
ALTER TABLE eval_results FORCE ROW LEVEL SECURITY;
CREATE POLICY eval_results_domain_policy ON eval_results
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());

ALTER TABLE user_password_credentials ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_password_credentials FORCE ROW LEVEL SECURITY;
CREATE POLICY user_password_credentials_domain_policy ON user_password_credentials
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());

ALTER TABLE user_oauth_bindings ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_oauth_bindings FORCE ROW LEVEL SECURITY;
CREATE POLICY user_oauth_bindings_domain_policy ON user_oauth_bindings
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());

ALTER TABLE auth_refresh_token_families ENABLE ROW LEVEL SECURITY;
ALTER TABLE auth_refresh_token_families FORCE ROW LEVEL SECURITY;
CREATE POLICY auth_refresh_token_families_domain_policy ON auth_refresh_token_families
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());

ALTER TABLE auth_refresh_tokens ENABLE ROW LEVEL SECURITY;
ALTER TABLE auth_refresh_tokens FORCE ROW LEVEL SECURITY;
CREATE POLICY auth_refresh_tokens_domain_policy ON auth_refresh_tokens
    USING (domain_id = app_current_domain_id())
    WITH CHECK (domain_id = app_current_domain_id());
