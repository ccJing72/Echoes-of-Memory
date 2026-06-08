CREATE TABLE idempotency_keys (
  idempotency_scope varchar(256) PRIMARY KEY,
  user_id uuid NOT NULL REFERENCES users(id),
  resource_type varchar(64) NOT NULL,
  resource_id uuid NOT NULL,
  request_hash char(64),
  created_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT chk_idempotency_keys_scope_not_blank CHECK (btrim(idempotency_scope) <> ''),
  CONSTRAINT chk_idempotency_keys_resource_type_not_blank CHECK (btrim(resource_type) <> ''),
  CONSTRAINT chk_idempotency_keys_request_hash CHECK (
    request_hash IS NULL OR request_hash ~ '^[0-9a-f]{64}$'
  )
);

CREATE UNIQUE INDEX ux_idempotency_keys_user_resource
  ON idempotency_keys (user_id, resource_type, resource_id);
CREATE INDEX idx_idempotency_keys_user_created
  ON idempotency_keys (user_id, created_at DESC);
