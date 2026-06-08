# 随忆 APP 第一阶段数据库 DDL

## 1. 文档目的

本文档用于指导随忆 APP 第一阶段 PostgreSQL 数据库初始化迁移。第一阶段主数据库采用 PostgreSQL，不启用 PostGIS；位置数据使用普通经纬度字段保存，后续如进入旅行地图、轨迹聚合和附近地点分析，再单独评估 PostGIS 迁移。

## 2. DDL 设计原则

| 原则 | 设计 |
|---|---|
| 主键 | 第一阶段使用 PostgreSQL `uuid`，默认通过 `gen_random_uuid()` 生成，便于避免自增 ID 暴露和公开分享枚举风险。 |
| 时间字段 | 统一使用 `timestamptz`；业务创建时间使用 `created_at`，更新时间使用 `updated_at`，软删除使用 `deleted_at`。 |
| 软删除 | 用户内容型表保留 `deleted_at`；查询默认排除已删除数据。 |
| 枚举 | 使用 PostgreSQL enum 管理核心状态，降低非法状态写入风险。 |
| JSON | AI 输入快照、时间线、审计元数据、系统配置使用 `jsonb`。 |
| 外键 | 核心归属关系使用外键；用户删除采用业务注销流程处理，不依赖级联删除直接抹数据。 |
| 对象存储 | 数据库保存 `bucket`、`object_key` 和元数据，不保存长期外链 URL。 |
| 索引 | 首页、记录列表、回忆列表、任务状态、分享 token 哈希、后台查询使用组合索引和部分索引。 |
| 审计 | 后台敏感查看、配置变更、分享下架、账号注销写入 `audit_logs`。 |

## 3. PostgreSQL DDL

```sql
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
```

## 4. 字段说明

| 表名 | 关键字段说明 |
|---|---|
| `users` | 用户主表。`phone_country_code` 和 `phone` 用于手机号登录，`status` 控制正常、禁用、注销中、已注销，`avatar_file_id` 指向头像文件。 |
| `oauth_accounts` | 第三方登录绑定表。`provider` 区分微信和 QQ，`open_id`、`union_id` 保存第三方身份，`status` 标记绑定状态。 |
| `privacy_consents` | 隐私政策、用户协议、个人信息清单和 SDK 清单同意记录。可先按设备哈希留痕，登录后绑定用户。 |
| `files` | 对象存储文件元数据。只保存 `bucket`、`object_key`、大小、MIME、缩略图关系和状态，不保存长期 URL。 |
| `locations` | 用户确认上传的地点或照片地点。第一阶段使用 `latitude`、`longitude` 普通经纬度，不做空间索引。 |
| `records` | 用户生活碎片记录。支持文字、语音、照片、位置和混合记录，删除后不能进入新生成任务。 |
| `record_files` | 记录与文件关联表。用于一条记录绑定多张照片、原始音频或缩略图。 |
| `generation_tasks` | AI 生成任务。保存时间范围、风格、输入快照、输入素材 ID、状态、重试次数、额度扣减和 Worker 锁信息。 |
| `memories` | AI 生成的回忆内容。保存标题、摘要、正文、时间线、地点摘要、风格、可见性和封面。 |
| `memory_files` | 回忆与文件关联表。`visibility` 决定素材是否能出现在公开分享页。 |
| `public_shares` | 公开分享表。接口接收高熵 `share_token`，数据库仅保存 `share_token_hash`，状态控制分享关闭、过期、下架和回忆删除后的失效。 |
| `share_reports` | 分享投诉表。访问者提交投诉后进入后台处理。 |
| `user_quotas` | 用户生成额度表。第一阶段用于免费次数限制和会员字段预留。 |
| `audit_logs` | 审计日志。记录登录、删除、注销、后台查看、配置变更、分享下架等敏感操作。 |
| `account_deletion_requests` | 账号注销请求表。用于跟踪注销申请、处理中、完成、取消和失败状态。 |
| `system_configs` | 系统配置表。用于免费次数、照片数量、时间范围、AI 开关、登录方式开关等后台可配置项。 |
| `memory_style_configs` | 回忆风格配置表。第一阶段内置简洁干练、文艺小清新、动漫、治愈四种风格。 |

## 5. 初始化配置数据建议

```sql
INSERT INTO memory_style_configs (style, display_name, description, sort_order, config_json)
VALUES
  ('concise', '简洁干练', '白底、深灰文本、青绿色强调，适合日常摘要。', 10, '{"tone":"short_objective"}'::jsonb),
  ('fresh', '文艺小清新', '暖白、浅绿、淡粉，适合旅行、咖啡店、周末打卡。', 20, '{"tone":"light_literary"}'::jsonb),
  ('anime', '动漫', '蓝、粉、黄局部强调，适合朋友聚会和展会游乐场。', 30, '{"tone":"playful_scene"}'::jsonb),
  ('healing', '治愈', '奶白、鼠尾草绿、暖黄，适合独处、家庭、散步。', 40, '{"tone":"gentle_emotional"}'::jsonb);

INSERT INTO system_configs (config_key, config_group, value_type, config_value, description)
VALUES
  ('generation.free_monthly_limit', 'quota', 'number', '5'::jsonb, '免费用户每月图文回忆生成次数'),
  ('generation.max_photo_count', 'generation', 'number', '30'::jsonb, '单次生成最多可使用照片数量'),
  ('generation.max_date_range_days', 'generation', 'number', '31'::jsonb, '单次生成最大时间范围天数'),
  ('generation.max_retry_count', 'generation', 'number', '3'::jsonb, '生成任务最大自动重试次数'),
  ('generation.task_timeout_seconds', 'generation', 'number', '120'::jsonb, '普通图文生成任务超时时间'),
  ('generation.ai_enabled', 'generation', 'boolean', 'true'::jsonb, 'AI 生成总开关'),
  ('auth.enabled_login_providers', 'auth', 'json', '["sms","wechat","qq"]'::jsonb, '客户端展示的登录方式'),
  ('share.default_expires_days', 'share', 'number', '0'::jsonb, '公开分享默认有效期，0 表示不自动过期'),
  ('compliance.current_policy_versions', 'compliance', 'json', '{"privacyPolicy":"1.0.0","userAgreement":"1.0.0","sdkList":"1.0.0","personalInfoList":"1.0.0"}'::jsonb, '当前提审使用的合规文本版本');
```

## 6. 迁移和回滚建议

- 建议使用 Flyway 或 Liquibase 管理迁移，初始化脚本命名为 `V1__initial_schema.sql`。
- 当前已新增 `V2__record_owner_constraints.sql`，用于补齐 `records`、`files`、`locations` 与 `record_files` 的组合归属约束；本机只完成静态检查，仍需 PostgreSQL/Flyway 实库执行验证。
- enum 新增值应使用独立迁移脚本，例如 `V2__add_generation_status.sql`，避免直接改历史迁移。
- 表结构回滚以新增迁移修正为主；生产环境避免直接删除字段或 enum 值。
- 大表新增索引使用 PostgreSQL `CREATE INDEX CONCURRENTLY`，对应迁移脚本不要放在事务中执行。
- 软删除字段、状态字段和索引字段修改前，先评估 API 查询和 Worker 状态机影响。
- 账号注销、对象存储清理、CDN 刷新属于业务流程，不能仅依赖数据库迁移完成。

## 7. 性能与安全注意事项

- 首页时间线查询使用 `idx_records_user_timeline`，按 `occurred_at` 和 `id` 做游标分页。
- `record_files` 写入必须同时满足应用层事务校验和 V2 组合外键约束，确保 `record_id`、`file_id`、`location_id` 与 `user_id` 归属一致。
- 回忆列表查询使用 `idx_memories_user_created`，避免深分页。
- Worker 拉任务使用 `idx_generation_tasks_status_created` 和 `idx_generation_tasks_processing_heartbeat`。
- 公开分享页接收高熵 `share_token`，服务端计算哈希后按 `share_token_hash` 查询，不能使用连续 ID。
- 分享页只能读取 `memory_files.visibility = 'public'` 的素材。
- 对象存储桶保持私有，接口返回短期签名 URL，不把长期 URL 写入数据库。
- `audit_logs` 不允许普通管理员删除或修改；生产环境可以按合规要求归档到日志服务。
- 普通业务日志和审计元数据不得保存明文 token、原始语音文本、精确经纬度、对象存储私密 key。
- 后台查询用户、任务、分享投诉时必须限制时间范围和页大小。
