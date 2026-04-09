ALTER TABLE users ADD COLUMN firebase_uid VARCHAR(128);

CREATE UNIQUE INDEX idx_users_firebase_uid ON users (firebase_uid) WHERE firebase_uid IS NOT NULL;

COMMENT ON COLUMN users.firebase_uid IS 'Firebase Authentication UID - identity provider mapping';
