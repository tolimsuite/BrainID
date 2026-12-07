ALTER TABLE brainid_synchronizers
    ADD COLUMN IF NOT EXISTS webhooktoken varchar(128) DEFAULT NULL;

CREATE INDEX IF NOT EXISTS idx_brainid_synchronizers_webhooktoken
    ON brainid_synchronizers (webhooktoken);

CREATE OR REPLACE FUNCTION brainid_notify_domain_change()
    RETURNS trigger AS
$function$
DECLARE
    changed_id     varchar(128);
    changed_instid varchar(64);
    message        text;
BEGIN
    IF TG_OP = 'DELETE' THEN
        changed_id := OLD.id;
        changed_instid := OLD.instid;
    ELSE
        changed_id := NEW.id;
        changed_instid := NEW.instid;
    END IF;

    message := json_build_object(
            'table', TG_TABLE_NAME,
            'op', TG_OP,
            'id', changed_id,
            'instid', changed_instid)::text;

    PERFORM pg_notify('brainid_changes', message);

    IF TG_OP = 'DELETE' THEN
        RETURN OLD;
    END IF;
    RETURN NEW;
END;
$function$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_brainid_userinfo_domain_change ON brainid_userinfo;
CREATE TRIGGER trg_brainid_userinfo_domain_change
    AFTER INSERT OR UPDATE OR DELETE
    ON brainid_userinfo
    FOR EACH ROW
EXECUTE FUNCTION brainid_notify_domain_change();

DROP TRIGGER IF EXISTS trg_brainid_organizations_domain_change ON brainid_organizations;
CREATE TRIGGER trg_brainid_organizations_domain_change
    AFTER INSERT OR UPDATE OR DELETE
    ON brainid_organizations
    FOR EACH ROW
EXECUTE FUNCTION brainid_notify_domain_change();

DROP TRIGGER IF EXISTS trg_brainid_groups_domain_change ON brainid_groups;
CREATE TRIGGER trg_brainid_groups_domain_change
    AFTER INSERT OR UPDATE OR DELETE
    ON brainid_groups
    FOR EACH ROW
EXECUTE FUNCTION brainid_notify_domain_change();

DROP TRIGGER IF EXISTS trg_brainid_group_member_domain_change ON brainid_group_member;
CREATE TRIGGER trg_brainid_group_member_domain_change
    AFTER INSERT OR UPDATE OR DELETE
    ON brainid_group_member
    FOR EACH ROW
EXECUTE FUNCTION brainid_notify_domain_change();

DROP TRIGGER IF EXISTS trg_brainid_org_domains_domain_change ON brainid_org_domains;
CREATE TRIGGER trg_brainid_org_domains_domain_change
    AFTER INSERT OR UPDATE OR DELETE
    ON brainid_org_domains
    FOR EACH ROW
EXECUTE FUNCTION brainid_notify_domain_change();

DROP TRIGGER IF EXISTS trg_brainid_policy_domain_change ON brainid_policy;
CREATE TRIGGER trg_brainid_policy_domain_change
    AFTER INSERT OR UPDATE OR DELETE
    ON brainid_policy
    FOR EACH ROW
EXECUTE FUNCTION brainid_notify_domain_change();