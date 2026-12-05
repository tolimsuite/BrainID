ALTER TABLE brainid_actions ADD COLUMN IF NOT EXISTS endpoint varchar(1024);
ALTER TABLE brainid_actions ADD COLUMN IF NOT EXISTS secret varchar(255);