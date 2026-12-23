INSERT INTO brainid_organization (
    id_, name_, code_, type_, parent_id, path_, display_path, external_id, data_origin,
    is_leaf, is_enabled, order_, create_by, create_time, update_by, update_time, remark_, is_deleted
)
SELECT
    'root', 'BrainID', 'root', 'group', NULL, '/root', '/BrainID', NULL, 'input',
    false, true, 0, 'SYSTEM', now(), 'SYSTEM', now(), 'Root organization', false
WHERE NOT EXISTS (SELECT 1 FROM brainid_organization WHERE id_ = 'root');

INSERT INTO brainid_user (
    id_, username_, password_, email_, phone_, phone_area_code, full_name, nick_name, avatar_,
    data_origin, identity_source_id, email_verified, phone_verified, external_id, expire_date,
    lock_expired_time, need_change_password, status_, auth_total, last_auth_ip, last_auth_time,
    expand_, last_update_password_time, create_by, create_time, update_by, update_time, remark_, is_deleted, user_type
)
SELECT
    'ac130002-a29c-1212-81a2-9c4221750005', 'parsonbyte', :'admin_password_hash', NULL, NULL, NULL, 'Administrator', NULL, NULL,
    'input', NULL, NULL, NULL, NULL, NULL,
    NULL, true, 'enabled', 0, '0:0:0:0:0:0:0:1', timestamp '2026-01-01 00:00:00',
    NULL, NULL, 'SYSTEM', now(), 'SYSTEM', now(), 'This administrator is automatically created during system initialization.', false, 'admin'
WHERE NOT EXISTS (SELECT 1 FROM brainid_user WHERE username_ = 'parsonbyte');

INSERT INTO brainid_organization_member (
    id_, org_id, user_id, create_by, create_time, update_by, update_time, remark_, is_deleted
)
SELECT
    '7f000001-a29d-1e65-81a2-9dff38050000', 'root', 'ac130002-a29c-1212-81a2-9c4221750005',
    'SYSTEM', now(), 'SYSTEM', now(), NULL, false
WHERE EXISTS (SELECT 1 FROM brainid_organization WHERE id_ = 'root')
  AND EXISTS (SELECT 1 FROM brainid_user WHERE id_ = 'ac130002-a29c-1212-81a2-9c4221750005')
  AND NOT EXISTS (
      SELECT 1 FROM brainid_organization_member
      WHERE org_id = 'root' AND user_id = 'ac130002-a29c-1212-81a2-9c4221750005' AND COALESCE(is_deleted, false) = false
  );

INSERT INTO brainid_app_group (id_, name_, code_, type_, create_by, create_time, update_by, update_time, is_deleted, remark_)
SELECT 'ac130002-a29c-1212-81a2-9c4220c10001', 'Development', 'development', 'default', 'SYSTEM', timestamp '2026-01-01 00:00:01', 'SYSTEM', timestamp '2026-01-01 00:00:01', false,
       'This app group is automatically created during system initialization.'
WHERE NOT EXISTS (SELECT 1 FROM brainid_app_group WHERE code_ = 'development' AND COALESCE(is_deleted, false) = false);

INSERT INTO brainid_app_group (id_, name_, code_, type_, create_by, create_time, update_by, update_time, is_deleted, remark_)
SELECT 'ac130002-a29c-1212-81a2-9c4220c70002', 'Operations', 'ops', 'default', 'SYSTEM', timestamp '2026-01-01 00:00:02', 'SYSTEM', timestamp '2026-01-01 00:00:02', false,
       'This app group is automatically created during system initialization.'
WHERE NOT EXISTS (SELECT 1 FROM brainid_app_group WHERE code_ = 'ops' AND COALESCE(is_deleted, false) = false);

INSERT INTO brainid_app_group (id_, name_, code_, type_, create_by, create_time, update_by, update_time, is_deleted, remark_)
SELECT 'ac130002-a29c-1212-81a2-9c4220cb0003', 'Office', 'office', 'default', 'SYSTEM', timestamp '2026-01-01 00:00:03', 'SYSTEM', timestamp '2026-01-01 00:00:03', false,
       'This app group is automatically created during system initialization.'
WHERE NOT EXISTS (SELECT 1 FROM brainid_app_group WHERE code_ = 'office' AND COALESCE(is_deleted, false) = false);

INSERT INTO brainid_setting (
    id_, name_, value_, desc_, create_by, create_time, update_by, update_time, remark_, is_deleted
)
SELECT
    'ac130002-a29c-1212-81a2-9c4220730000', 'security.aes_secret', :'aes_secret',
    'Project aes secret', 'SYSTEM', now(), 'SYSTEM', now(), 'This aes secret is automatically created during system initialization.', false
WHERE NOT EXISTS (SELECT 1 FROM brainid_setting WHERE name_ = 'security.aes_secret' AND COALESCE(is_deleted, false) = false)
  AND :'aes_secret' <> '';

INSERT INTO brainid_setting (
    id_, name_, value_, desc_, create_by, create_time, update_by, update_time, remark_, is_deleted
)
SELECT
    'ac130002-a29c-1212-81a2-9c4220fa0004', 'geoip.config',
    '{"@class":"cn.tolim.brainid.communal.geo.GeoLocationProviderConfig","provider":{"@class":"cn.tolim.brainid.support.geo.GeoLocationProvider","provider":"default","name":"ip2region"},"config":null}',
    'ip2region', 'SYSTEM', now(), 'SYSTEM', now(), 'The system initializes the default configuration.', false
WHERE NOT EXISTS (SELECT 1 FROM brainid_setting WHERE name_ = 'geoip.config' AND COALESCE(is_deleted, false) = false);
