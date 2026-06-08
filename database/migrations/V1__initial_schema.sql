CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TYPE user_status AS ENUM ('active', 'disabled', 'deleting', 'deleted');
CREATE TYPE oauth_provider AS ENUM ('wechat', 'qq');
CREATE TYPE oauth_status AS ENUM ('bound', 'unbound');
CREATE TYPE record_type AS ENUM ('text', 'audio', 'photo', 'location', 'mixed');
CREATE TYPE record_status AS ENUM ('draft', 'active', 'deleted');
CREATE TYPE file_type AS ENUM ('image', 'audio', 'thumbnail', 'share_image');
CREATE TYPE storage_status AS ENUM ('uploading', 'available', 'deleted', 'archived');
CREATE TYPE record_file_role AS ENUM ('original', 'thumbnail', 'selected_for_generation');
CREATE TYPE location_source AS ENUM ('manual', 'photo_exif', 'app_confirmed');
CREATE TYPE generation_task_type AS ENUM ('memory_text_image');
CREATE TYPE generation_task_status AS ENUM ('pending', 'queued', 'processing', 'retrying', 'succeeded', 'failed', 'cancelled', 'timeout');
CREATE TYPE memory_style AS ENUM ('concise', 'fresh', 'anime', 'healing');
CREATE TYPE memory_status AS ENUM ('draft', 'saved', 'deleted');
CREATE TYPE memory_visibility AS ENUM ('private', 'public');
CREATE TYPE public_share_status AS ENUM ('active', 'disabled_by_user', 'disabled_by_admin', 'expired', 'memory_deleted');
CREATE TYPE share_report_status AS ENUM ('pending', 'processing', 'resolved', 'rejected');
CREATE TYPE membership_status AS ENUM ('none', 'trial', 'active', 'expired', 'cancelled');
CREATE TYPE deletion_request_status AS ENUM ('requested', 'processing', 'completed', 'cancelled', 'failed');
CREATE TYPE actor_type AS ENUM ('user', 'admin', 'system');
CREATE TYPE system_config_value_type AS ENUM ('string', 'number', 'boolean', 'json');

CREATE TABLE users (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  phone_country_code varchar(8),
  phone varchar(32),
  nickname varchar(64),
  avatar_file_id uuid,
  status user_status NOT NULL DEFAULT 'active',
  member_level varchar(32) NOT NULL DEFAULT 'free',
  registered_at timestamptz NOT NULL DEFAULT now(),
  last_login_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  deleted_at timestamptz,
  CONSTRAINT chk_users_phone_pair CHECK (
    (phone_country_code IS NULL AND phone IS NULL)
    OR (phone_country_code IS NOT NULL AND phone IS NOT NULL)
  )
);

CREATE UNIQUE INDEX ux_users_phone_active
  ON users (phone_country_code, phone)
  WHERE deleted_at IS NULL AND phone IS NOT NULL;

CREATE INDEX idx_users_status_created_at ON users (status, created_at DESC);
CREATE INDEX idx_users_last_login_at ON users (last_login_at DESC);

CREATE TABLE oauth_accounts (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES users(id),
  provider oauth_provider NOT NULL,
  open_id varchar(128) NOT NULL,
  union_id varchar(128),
  status oauth_status NOT NULL DEFAULT 'bound',
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  unbound_at timestamptz
);

CREATE UNIQUE INDEX ux_oauth_provider_open_id ON oauth_accounts (provider, open_id);
CREATE UNIQUE INDEX ux_oauth_provider_union_id
  ON oauth_accounts (provider, union_id)
  WHERE union_id IS NOT NULL;
CREATE INDEX idx_oauth_accounts_user_id ON oauth_accounts (user_id);

CREATE TABLE privacy_consents (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid REFERENCES users(id),
  device_id_hash char(64),
  privacy_policy_version varchar(32) NOT NULL,
  user_agreement_version varchar(32) NOT NULL,
  personal_info_list_version varchar(32) NOT NULL,
  sdk_list_version varchar(32) NOT NULL,
  source varchar(64) NOT NULL DEFAULT 'app',
  ip_address inet,
  user_agent text,
  consented_at timestamptz NOT NULL DEFAULT now(),
  created_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT chk_privacy_consents_actor CHECK (
    user_id IS NOT NULL OR device_id_hash IS NOT NULL
  ),
  CONSTRAINT chk_privacy_consents_device_hash CHECK (
    device_id_hash IS NULL OR device_id_hash ~ '^[0-9a-f]{64}$'
  ),
  CONSTRAINT chk_privacy_consents_versions CHECK (
    privacy_policy_version <> ''
    AND user_agreement_version <> ''
    AND personal_info_list_version <> ''
    AND sdk_list_version <> ''
  )
);

CREATE INDEX idx_privacy_consents_user_time
  ON privacy_consents (user_id, consented_at DESC)
  WHERE user_id IS NOT NULL;
CREATE INDEX idx_privacy_consents_device_time
  ON privacy_consents (device_id_hash, consented_at DESC)
  WHERE device_id_hash IS NOT NULL;

CREATE TABLE files (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES users(id),
  bucket varchar(128) NOT NULL,
  object_key varchar(512) NOT NULL,
  file_type file_type NOT NULL,
  mime_type varchar(128) NOT NULL,
  size_bytes bigint NOT NULL CHECK (size_bytes >= 0),
  width integer CHECK (width IS NULL OR width > 0),
  height integer CHECK (height IS NULL OR height > 0),
  duration_ms integer CHECK (duration_ms IS NULL OR duration_ms >= 0),
  taken_at timestamptz,
  thumbnail_file_id uuid,
  storage_status storage_status NOT NULL DEFAULT 'uploading',
  checksum varchar(128),
  metadata jsonb NOT NULL DEFAULT '{}'::jsonb,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  deleted_at timestamptz,
  CONSTRAINT fk_files_thumbnail FOREIGN KEY (thumbnail_file_id) REFERENCES files(id)
);

CREATE UNIQUE INDEX ux_files_bucket_object_key ON files (bucket, object_key);
CREATE INDEX idx_files_user_type_created
  ON files (user_id, file_type, created_at DESC)
  WHERE deleted_at IS NULL;
CREATE INDEX idx_files_user_taken_at
  ON files (user_id, taken_at DESC)
  WHERE deleted_at IS NULL;
CREATE INDEX idx_files_storage_status ON files (storage_status, created_at);

ALTER TABLE users
  ADD CONSTRAINT fk_users_avatar_file
  FOREIGN KEY (avatar_file_id) REFERENCES files(id);

CREATE INDEX idx_users_avatar_file_id
  ON users (avatar_file_id)
  WHERE avatar_file_id IS NOT NULL;
CREATE INDEX idx_files_thumbnail_file_id
  ON files (thumbnail_file_id)
  WHERE thumbnail_file_id IS NOT NULL;

CREATE TABLE locations (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES users(id),
  name varchar(128),
  latitude numeric(9,6),
  longitude numeric(9,6),
  address varchar(512),
  place_type varchar(64),
  source location_source NOT NULL,
  started_at timestamptz,
  ended_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  deleted_at timestamptz,
  CONSTRAINT chk_locations_latitude CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
  CONSTRAINT chk_locations_longitude CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180),
  CONSTRAINT chk_locations_time_range CHECK (ended_at IS NULL OR started_at IS NULL OR ended_at >= started_at)
);

CREATE INDEX idx_locations_user_time
  ON locations (user_id, started_at DESC)
  WHERE deleted_at IS NULL;
CREATE INDEX idx_locations_user_place_type
  ON locations (user_id, place_type, started_at DESC);

CREATE TABLE records (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES users(id),
  type record_type NOT NULL,
  text_content text,
  audio_file_id uuid REFERENCES files(id),
  transcript text,
  location_id uuid REFERENCES locations(id),
  occurred_at timestamptz NOT NULL,
  source varchar(64) NOT NULL DEFAULT 'app',
  status record_status NOT NULL DEFAULT 'active',
  metadata jsonb NOT NULL DEFAULT '{}'::jsonb,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  deleted_at timestamptz
);

CREATE INDEX idx_records_user_timeline
  ON records (user_id, occurred_at DESC, id DESC)
  WHERE deleted_at IS NULL;
CREATE INDEX idx_records_user_type_time
  ON records (user_id, type, occurred_at DESC, id DESC)
  WHERE deleted_at IS NULL;
CREATE INDEX idx_records_audio_file_id ON records (audio_file_id);
CREATE INDEX idx_records_location_id ON records (location_id);

CREATE TABLE record_files (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  record_id uuid NOT NULL REFERENCES records(id),
  file_id uuid NOT NULL REFERENCES files(id),
  user_id uuid NOT NULL REFERENCES users(id),
  role record_file_role NOT NULL DEFAULT 'original',
  sort_order integer NOT NULL DEFAULT 0,
  created_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT ux_record_files_record_file_role UNIQUE (record_id, file_id, role)
);

CREATE INDEX idx_record_files_record_id ON record_files (record_id, sort_order);
CREATE INDEX idx_record_files_file_id ON record_files (file_id);
CREATE INDEX idx_record_files_user_id ON record_files (user_id);

CREATE TABLE generation_tasks (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES users(id),
  task_type generation_task_type NOT NULL DEFAULT 'memory_text_image',
  style memory_style NOT NULL,
  status generation_task_status NOT NULL DEFAULT 'pending',
  start_date date NOT NULL,
  end_date date NOT NULL,
  input_snapshot jsonb NOT NULL DEFAULT '{}'::jsonb,
  input_record_ids uuid[] NOT NULL DEFAULT ARRAY[]::uuid[],
  input_file_ids uuid[] NOT NULL DEFAULT ARRAY[]::uuid[],
  input_location_ids uuid[] NOT NULL DEFAULT ARRAY[]::uuid[],
  result_memory_id uuid,
  error_code varchar(128),
  error_message varchar(1024),
  retry_count integer NOT NULL DEFAULT 0 CHECK (retry_count >= 0),
  quota_charged boolean NOT NULL DEFAULT false,
  idempotency_key varchar(128),
  worker_id varchar(128),
  lock_version integer NOT NULL DEFAULT 0,
  progress integer NOT NULL DEFAULT 0 CHECK (progress BETWEEN 0 AND 100),
  queued_at timestamptz,
  started_at timestamptz,
  last_heartbeat_at timestamptz,
  finished_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT chk_generation_tasks_date_range CHECK (end_date >= start_date)
);

CREATE UNIQUE INDEX ux_generation_tasks_user_idempotency
  ON generation_tasks (user_id, idempotency_key)
  WHERE idempotency_key IS NOT NULL;
CREATE INDEX idx_generation_tasks_user_created ON generation_tasks (user_id, created_at DESC, id DESC);
CREATE INDEX idx_generation_tasks_status_created ON generation_tasks (status, created_at);
CREATE INDEX idx_generation_tasks_user_status ON generation_tasks (user_id, status, created_at DESC);
CREATE INDEX idx_generation_tasks_processing_heartbeat
  ON generation_tasks (status, last_heartbeat_at)
  WHERE status IN ('queued', 'processing', 'retrying');

CREATE TABLE memories (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES users(id),
  generation_task_id uuid REFERENCES generation_tasks(id),
  title varchar(128) NOT NULL,
  summary text,
  content text NOT NULL,
  timeline_json jsonb NOT NULL DEFAULT '[]'::jsonb,
  location_summary text,
  style memory_style NOT NULL,
  start_date date NOT NULL,
  end_date date NOT NULL,
  visibility memory_visibility NOT NULL DEFAULT 'private',
  status memory_status NOT NULL DEFAULT 'draft',
  cover_file_id uuid REFERENCES files(id),
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  deleted_at timestamptz,
  CONSTRAINT chk_memories_date_range CHECK (end_date >= start_date)
);

CREATE UNIQUE INDEX ux_memories_generation_task_id
  ON memories (generation_task_id)
  WHERE generation_task_id IS NOT NULL;
CREATE INDEX idx_memories_user_created
  ON memories (user_id, created_at DESC, id DESC)
  WHERE deleted_at IS NULL;
CREATE INDEX idx_memories_user_range ON memories (user_id, start_date DESC, end_date DESC);
CREATE INDEX idx_memories_public
  ON memories (visibility, updated_at DESC)
  WHERE deleted_at IS NULL;

ALTER TABLE generation_tasks
  ADD CONSTRAINT fk_generation_tasks_result_memory
  FOREIGN KEY (result_memory_id) REFERENCES memories(id);

CREATE INDEX idx_generation_tasks_result_memory_id
  ON generation_tasks (result_memory_id)
  WHERE result_memory_id IS NOT NULL;
CREATE INDEX idx_memories_cover_file_id
  ON memories (cover_file_id)
  WHERE cover_file_id IS NOT NULL;

CREATE TABLE memory_files (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  memory_id uuid NOT NULL REFERENCES memories(id),
  file_id uuid NOT NULL REFERENCES files(id),
  user_id uuid NOT NULL REFERENCES users(id),
  visibility memory_visibility NOT NULL DEFAULT 'private',
  sort_order integer NOT NULL DEFAULT 0,
  created_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT ux_memory_files_memory_file UNIQUE (memory_id, file_id)
);

CREATE INDEX idx_memory_files_memory_id ON memory_files (memory_id, sort_order);
CREATE INDEX idx_memory_files_public ON memory_files (memory_id, visibility, sort_order);
CREATE INDEX idx_memory_files_file_id ON memory_files (file_id);
CREATE INDEX idx_memory_files_user_id ON memory_files (user_id);

CREATE TABLE public_shares (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  memory_id uuid NOT NULL REFERENCES memories(id),
  user_id uuid NOT NULL REFERENCES users(id),
  share_token_hash bytea NOT NULL,
  status public_share_status NOT NULL DEFAULT 'active',
  title varchar(128) NOT NULL,
  description varchar(512),
  cover_file_id uuid REFERENCES files(id),
  view_count bigint NOT NULL DEFAULT 0 CHECK (view_count >= 0),
  expires_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  disabled_at timestamptz,
  CONSTRAINT chk_public_shares_token_hash CHECK (octet_length(share_token_hash) = 32)
);

CREATE UNIQUE INDEX ux_public_shares_token_hash ON public_shares (share_token_hash);
CREATE UNIQUE INDEX ux_public_shares_memory_active
  ON public_shares (memory_id)
  WHERE status = 'active';
CREATE INDEX idx_public_shares_memory_id ON public_shares (memory_id);
CREATE INDEX idx_public_shares_user_created ON public_shares (user_id, created_at DESC);
CREATE INDEX idx_public_shares_cover_file_id
  ON public_shares (cover_file_id)
  WHERE cover_file_id IS NOT NULL;
CREATE INDEX idx_public_shares_status_created ON public_shares (status, created_at DESC);

CREATE TABLE share_reports (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  public_share_id uuid NOT NULL REFERENCES public_shares(id),
  reason varchar(64) NOT NULL,
  description text,
  contact varchar(128),
  status share_report_status NOT NULL DEFAULT 'pending',
  handled_by uuid,
  handled_at timestamptz,
  handle_note text,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_share_reports_status_created ON share_reports (status, created_at);
CREATE INDEX idx_share_reports_public_share_id ON share_reports (public_share_id);

CREATE TABLE user_quotas (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES users(id),
  period varchar(16) NOT NULL DEFAULT 'monthly',
  free_generation_limit integer NOT NULL DEFAULT 5 CHECK (free_generation_limit >= 0),
  used_generation_count integer NOT NULL DEFAULT 0 CHECK (used_generation_count >= 0),
  bonus_generation_count integer NOT NULL DEFAULT 0 CHECK (bonus_generation_count >= 0),
  membership_plan varchar(64),
  membership_status membership_status NOT NULL DEFAULT 'none',
  period_start date NOT NULL,
  period_end date NOT NULL,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT ux_user_quotas_user_period UNIQUE (user_id, period_start, period_end),
  CONSTRAINT chk_user_quotas_period CHECK (period_end >= period_start)
);

CREATE INDEX idx_user_quotas_user_period ON user_quotas (user_id, period_start DESC);

CREATE TABLE audit_logs (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  actor_type actor_type NOT NULL,
  actor_id uuid,
  action varchar(128) NOT NULL,
  target_type varchar(128),
  target_id uuid,
  ip_address inet,
  user_agent text,
  metadata jsonb NOT NULL DEFAULT '{}'::jsonb,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_logs_actor ON audit_logs (actor_type, actor_id, created_at DESC);
CREATE INDEX idx_audit_logs_target ON audit_logs (target_type, target_id, created_at DESC);
CREATE INDEX idx_audit_logs_action_created ON audit_logs (action, created_at DESC);

CREATE TABLE account_deletion_requests (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES users(id),
  status deletion_request_status NOT NULL DEFAULT 'requested',
  reason varchar(512),
  requested_at timestamptz NOT NULL DEFAULT now(),
  scheduled_delete_at timestamptz NOT NULL,
  completed_at timestamptz,
  cancelled_at timestamptz,
  operator_id uuid,
  metadata jsonb NOT NULL DEFAULT '{}'::jsonb,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX ux_account_deletion_user_active
  ON account_deletion_requests (user_id)
  WHERE status IN ('requested', 'processing');
CREATE INDEX idx_account_deletion_user ON account_deletion_requests (user_id, requested_at DESC);
CREATE INDEX idx_account_deletion_status_schedule ON account_deletion_requests (status, scheduled_delete_at);

CREATE TABLE system_configs (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  config_key varchar(128) NOT NULL,
  config_group varchar(64) NOT NULL,
  value_type system_config_value_type NOT NULL,
  config_value jsonb NOT NULL,
  description varchar(512),
  enabled boolean NOT NULL DEFAULT true,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT ux_system_configs_key UNIQUE (config_key)
);

CREATE INDEX idx_system_configs_group ON system_configs (config_group, enabled);

CREATE TABLE memory_style_configs (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  style memory_style NOT NULL UNIQUE,
  display_name varchar(64) NOT NULL,
  description varchar(512),
  enabled boolean NOT NULL DEFAULT true,
  sort_order integer NOT NULL DEFAULT 0,
  config_json jsonb NOT NULL DEFAULT '{}'::jsonb,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_memory_style_configs_enabled ON memory_style_configs (enabled, sort_order);

