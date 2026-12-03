UPDATE brainid_socials_provider
SET provider = 'brainid'
WHERE lower(provider) = ('max' || 'key');

UPDATE brainid_socials_associate
SET provider = 'brainid'
WHERE lower(provider) = ('max' || 'key');
