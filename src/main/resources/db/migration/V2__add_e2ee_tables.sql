-- ========================================
-- E2EE (End-to-End Encryption) Tables
-- Signal Protocol Implementation
-- ========================================

-- Identity Keys Table (Long-term identity keys)
CREATE TABLE IF NOT EXISTS user_identity_keys (
    id BIGINT PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    user_id BIGINT NOT NULL UNIQUE,
    public_key TEXT NOT NULL,
    private_key TEXT NOT NULL,
    registration_id INTEGER NOT NULL,
    create_date_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_date_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    is_deleted BOOLEAN DEFAULT FALSE,
    
    CONSTRAINT fk_identity_key_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- Index for faster lookup
CREATE INDEX IF NOT EXISTS idx_identity_key_user ON user_identity_keys(user_id);

-- PreKeys Table (One-time prekeys)
CREATE TABLE IF NOT EXISTS pre_keys (
    id BIGINT PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    user_id BIGINT NOT NULL,
    pre_key_id INTEGER NOT NULL,
    public_key TEXT NOT NULL,
    is_used BOOLEAN DEFAULT FALSE,
    create_date_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_date_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    is_deleted BOOLEAN DEFAULT FALSE,
    
    CONSTRAINT fk_prekey_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_prekey_user_prekeyid UNIQUE (user_id, pre_key_id)
);

-- Index for faster lookup
CREATE INDEX IF NOT EXISTS idx_prekey_user ON pre_keys(user_id);
CREATE INDEX IF NOT EXISTS idx_prekey_unused ON pre_keys(user_id, is_used) WHERE is_used = FALSE;

-- SignedPreKeys Table (Signed prekeys for authentication)
CREATE TABLE IF NOT EXISTS signed_pre_keys (
    id BIGINT PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    user_id BIGINT NOT NULL,
    signed_pre_key_id INTEGER NOT NULL,
    public_key TEXT NOT NULL,
    signature TEXT NOT NULL,
    is_used BOOLEAN DEFAULT FALSE,
    create_date_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_date_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    is_deleted BOOLEAN DEFAULT FALSE,
    
    CONSTRAINT fk_signed_prekey_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_signed_prekey_user_prekeyid UNIQUE (user_id, signed_pre_key_id)
);

-- Index for faster lookup
CREATE INDEX IF NOT EXISTS idx_signed_prekey_user ON signed_pre_keys(user_id);

-- E2EE Sessions Table (Session state for each chat pair)
CREATE TABLE IF NOT EXISTS e2ee_sessions (
    id BIGINT PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    user_id BIGINT NOT NULL,
    recipient_id BIGINT NOT NULL,
    session_data TEXT NOT NULL,
    current_pre_key_id INTEGER NOT NULL,
    current_signed_pre_key_id INTEGER NOT NULL,
    create_date_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_date_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    is_deleted BOOLEAN DEFAULT FALSE,
    
    CONSTRAINT fk_session_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_session_recipient FOREIGN KEY (recipient_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_session_user_recipient UNIQUE (user_id, recipient_id)
);

-- Index for faster lookup
CREATE INDEX IF NOT EXISTS idx_session_user ON e2ee_sessions(user_id);
CREATE INDEX IF NOT EXISTS idx_session_recipient ON e2ee_sessions(recipient_id);

-- Add E2EE columns to messages table (if not exists)
ALTER TABLE messages ADD COLUMN IF NOT EXISTS encrypted_content TEXT;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS pre_key_id INTEGER;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS session_version INTEGER;

-- Comments for documentation
COMMENT ON TABLE pre_keys IS 'Stores one-time prekeys for Signal Protocol E2EE';
COMMENT ON TABLE signed_pre_keys IS 'Stores signed prekeys for Signal Protocol E2EE';
COMMENT ON TABLE e2ee_sessions IS 'Stores session state for E2EE message encryption/decryption';
COMMENT ON COLUMN messages.encrypted_content IS 'Encrypted message content using Signal Protocol';
COMMENT ON COLUMN messages.pre_key_id IS 'PreKey ID used for encryption';
COMMENT ON COLUMN messages.session_version IS 'Session version for Double Ratchet';
