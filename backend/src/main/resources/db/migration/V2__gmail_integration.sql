ALTER TABLE users
    MODIFY COLUMN password VARCHAR(255) NULL,
    ADD COLUMN auth_provider VARCHAR(20) NOT NULL DEFAULT 'LOCAL';

CREATE TABLE google_accounts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    google_sub VARCHAR(128) NOT NULL,
    google_email VARCHAR(190) NOT NULL,
    encrypted_refresh_token TEXT,
    encrypted_access_token TEXT,
    token_expires_at TIMESTAMP NULL,
    scopes VARCHAR(1000) NOT NULL,
    connected_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_google_accounts_user UNIQUE (user_id),
    CONSTRAINT uk_google_accounts_sub UNIQUE (google_sub),
    CONSTRAINT fk_google_accounts_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE gmail_sync_states (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    history_id VARCHAR(64),
    watch_expiration TIMESTAMP NULL,
    last_synced_at TIMESTAMP NULL,
    sync_status VARCHAR(20) NOT NULL DEFAULT 'IDLE',
    last_error VARCHAR(500),
    next_page_token VARCHAR(255),
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_gmail_sync_user UNIQUE (user_id),
    CONSTRAINT fk_gmail_sync_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE oauth_states (
    state VARCHAR(128) NOT NULL,
    user_id BIGINT NULL,
    mode VARCHAR(20) NOT NULL,
    code_verifier VARCHAR(128) NOT NULL,
    requested_scopes VARCHAR(1000) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    PRIMARY KEY (state),
    INDEX idx_oauth_states_expires (expires_at),
    CONSTRAINT fk_oauth_states_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE oauth_exchange_codes (
    code VARCHAR(128) NOT NULL,
    user_id BIGINT NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    PRIMARY KEY (code),
    INDEX idx_oauth_exchange_expires (expires_at),
    CONSTRAINT fk_oauth_exchange_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

ALTER TABLE emails
    ADD COLUMN gmail_message_id VARCHAR(128) NULL,
    ADD COLUMN gmail_thread_id VARCHAR(128) NULL,
    ADD COLUMN body_html MEDIUMTEXT NULL,
    ADD COLUMN snippet VARCHAR(500) NULL,
    ADD COLUMN labels VARCHAR(500) NULL,
    ADD COLUMN is_archived BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN has_attachments BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN ai_classified_at TIMESTAMP NULL,
    ADD CONSTRAINT uk_emails_user_gmail_msg UNIQUE (user_id, gmail_message_id),
    ADD INDEX idx_emails_user_archived (user_id, is_archived, received_at);

CREATE TABLE email_attachments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    email_id BIGINT NOT NULL,
    gmail_attachment_id VARCHAR(255) NOT NULL,
    filename VARCHAR(255) NOT NULL,
    mime_type VARCHAR(190) NOT NULL,
    size_bytes BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    INDEX idx_email_attachments_email (email_id),
    CONSTRAINT fk_email_attachments_email FOREIGN KEY (email_id) REFERENCES emails(id) ON DELETE CASCADE
);
