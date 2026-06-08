INSERT INTO users (id, nickname, status, member_level, updated_at, deleted_at)
VALUES
  ('44f4b389-e379-3292-a0f4-4d091f4b94a7'::uuid, '本地默认测试用户', 'active'::user_status, 'free', now(), NULL),
  ('62b1ba2c-add3-31fc-b73e-bc8c31f13dc7'::uuid, '本地跨用户测试用户', 'active'::user_status, 'free', now(), NULL)
ON CONFLICT (id) DO UPDATE SET
  nickname = EXCLUDED.nickname,
  status = EXCLUDED.status,
  member_level = EXCLUDED.member_level,
  updated_at = now(),
  deleted_at = NULL;
