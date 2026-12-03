ALTER TABLE IF EXISTS brainid_apps_extendapi_details
    RENAME TO brainid_apps_extended_api_details;

UPDATE brainid_apps
SET protocol = 'Extended_API'
WHERE protocol = 'Extend_API';

UPDATE brainid_apps
SET adapter = CASE adapter
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiAuthorizeEndpoint'
        THEN 'cn.tolim.brainid.communal.protocol.extend.endpoint.ExtendedApiAuthorizeEndpoint'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiMetadata'
        THEN 'cn.tolim.brainid.communal.protocol.extend.endpoint.ExtendedApiMetadataEndpoint'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiCndnsApiMailAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.CndnsApiMailAdapter'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiNeteaseQiyeMailAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.NeteaseQiyeMailAdapter'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiQQExmailAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.QQExmailAdapter'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiTimestampSignAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.TimestampSignAdapter'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiZentaoAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.ZentaoAdapter'
    ELSE adapter
END
WHERE adapter IN (
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiAuthorizeEndpoint',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiMetadata',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiCndnsApiMailAdapter',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiNeteaseQiyeMailAdapter',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiQQExmailAdapter',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiTimestampSignAdapter',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiZentaoAdapter'
);

UPDATE brainid_apps_adapters
SET adapter = CASE adapter
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiAuthorizeEndpoint'
        THEN 'cn.tolim.brainid.communal.protocol.extend.endpoint.ExtendedApiAuthorizeEndpoint'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiMetadata'
        THEN 'cn.tolim.brainid.communal.protocol.extend.endpoint.ExtendedApiMetadataEndpoint'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiCndnsApiMailAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.CndnsApiMailAdapter'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiNeteaseQiyeMailAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.NeteaseQiyeMailAdapter'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiQQExmailAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.QQExmailAdapter'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiTimestampSignAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.TimestampSignAdapter'
    WHEN 'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiZentaoAdapter'
        THEN 'cn.tolim.brainid.communal.protocol.extend.adapter.ZentaoAdapter'
    ELSE adapter
END
WHERE adapter IN (
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiAuthorizeEndpoint',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiMetadata',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiCndnsApiMailAdapter',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiNeteaseQiyeMailAdapter',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiQQExmailAdapter',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiTimestampSignAdapter',
    'cn.tolim.brainid.communal.protocol.extend.exapi.ExtendApiZentaoAdapter'
);
