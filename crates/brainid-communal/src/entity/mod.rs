pub mod account;
pub mod admin;
pub mod app;
pub mod authn;
pub(crate) mod big_integer;
pub mod custom_field;
pub(crate) mod duration;
pub mod identitysource;
pub mod message;
pub mod password_policy;
pub mod setting;

#[cfg(test)]
mod tests {
    use std::fmt::Debug;

    use serde::Serialize;
    use serde::de::DeserializeOwned;

    use super::*;

    fn assert_default_json_round_trip<T>()
    where
        T: Default + PartialEq + Debug + Serialize + DeserializeOwned,
    {
        let value = T::default();
        let json = serde_json::to_string(&value).expect("default value serializes");
        let decoded: T = serde_json::from_str(&json).expect("default value deserializes");
        assert_eq!(decoded, value);
    }

    #[test]
    fn every_entity_po_dto_and_config_struct_compiles_and_round_trips() {
        assert_default_json_round_trip::<account::OrganizationEntity>();
        assert_default_json_round_trip::<account::OrganizationMemberEntity>();
        assert_default_json_round_trip::<account::ThirdPartyUserEntity>();
        assert_default_json_round_trip::<account::UserDetailEntity>();
        assert_default_json_round_trip::<account::UserEntity>();
        assert_default_json_round_trip::<account::UserGroupEntity>();
        assert_default_json_round_trip::<account::UserGroupMemberEntity>();
        assert_default_json_round_trip::<account::PositionEntity>();
        assert_default_json_round_trip::<account::PositionMemberEntity>();
        assert_default_json_round_trip::<account::UserHistoryPasswordEntity>();
        assert_default_json_round_trip::<account::UserIdpBindEntity>();
        assert_default_json_round_trip::<account::row::OrganizationMemberRow>();
        assert_default_json_round_trip::<account::row::OrganizationRow>();
        assert_default_json_round_trip::<account::row::UserIdpBindRow>();
        assert_default_json_round_trip::<account::row::UserRow>();
        assert_default_json_round_trip::<account::query::UserGroupMemberListQuery>();
        assert_default_json_round_trip::<account::query::UserListNotInGroupQuery>();
        assert_default_json_round_trip::<account::query::UserListQuery>();

        assert_default_json_round_trip::<app::AppAccessPolicyEntity>();
        assert_default_json_round_trip::<app::AppAccountEntity>();
        assert_default_json_round_trip::<app::AppCasConfigEntity>();
        assert_default_json_round_trip::<app::AppCertEntity>();
        assert_default_json_round_trip::<app::AppEntity>();
        assert_default_json_round_trip::<app::AppFormConfigEntity>();
        assert_default_json_round_trip::<app::OtherField>();
        assert_default_json_round_trip::<app::AppGroupAssociationEntity>();
        assert_default_json_round_trip::<app::AppGroupEntity>();
        assert_default_json_round_trip::<app::AppJwtConfigEntity>();
        assert_default_json_round_trip::<app::AppOidcConfigEntity>();
        assert_default_json_round_trip::<app::AppSamlConfigEntity>();
        assert_default_json_round_trip::<app::row::AppAccessPolicyRow>();
        assert_default_json_round_trip::<app::row::AppAccountRow>();
        assert_default_json_round_trip::<app::row::AppCasConfigRow>();
        assert_default_json_round_trip::<app::row::AppFormConfigRow>();
        assert_default_json_round_trip::<app::row::AppGroupRow>();
        assert_default_json_round_trip::<app::row::AppJwtConfigRow>();
        assert_default_json_round_trip::<app::row::AppOidcConfigRow>();
        assert_default_json_round_trip::<app::row::AppRow>();
        assert_default_json_round_trip::<app::row::AppSamlConfigRow>();
        assert_default_json_round_trip::<app::query::AppAccessPolicyQueryParam>();
        assert_default_json_round_trip::<app::query::AppAccountQueryParam>();
        assert_default_json_round_trip::<app::query::AppGroupAssociationListQueryParam>();
        assert_default_json_round_trip::<app::query::AppGroupQueryParam>();
        assert_default_json_round_trip::<app::query::GetAppListQueryParam>();

        assert_default_json_round_trip::<authn::AuthenticationPolicyEntity>();
        assert_default_json_round_trip::<authn::AuthenticationPolicyRegionEntity>();
        assert_default_json_round_trip::<authn::AuthenticationPolicySubjectEntity>();
        assert_default_json_round_trip::<authn::IdentityProviderEntity>();
        assert_default_json_round_trip::<authn::UserMfaCredentialEntity>();
        assert_default_json_round_trip::<custom_field::CustomFieldEntity>();

        assert_default_json_round_trip::<identitysource::IdentitySourceEntity>();
        assert_default_json_round_trip::<identitysource::IdentitySourceEventRecordEntity>();
        assert_default_json_round_trip::<identitysource::IdentitySourceSyncHistoryEntity>();
        assert_default_json_round_trip::<identitysource::IdentitySourceSyncRecordEntity>();
        assert_default_json_round_trip::<identitysource::config::JobConfig>();
        assert_default_json_round_trip::<identitysource::config::StrategyConfig>();
        assert_default_json_round_trip::<identitysource::config::Organization>();
        assert_default_json_round_trip::<identitysource::config::User>();

        assert_default_json_round_trip::<message::MailSendRecordEntity>();
        assert_default_json_round_trip::<message::SmsSendRecordEntity>();

        assert_default_json_round_trip::<setting::MailTemplateEntity>();
        assert_default_json_round_trip::<setting::SettingEntity>();
        assert_default_json_round_trip::<setting::config::SmsConfig>();
        assert_default_json_round_trip::<setting::config::TemplateConfig>();
        assert_default_json_round_trip::<crate::message::sms::SmsProviderConfig>();
    }

    #[test]
    fn missing_optional_fields_deserialize_to_defaults() {
        let user: account::UserEntity = serde_json::from_str("{}").expect("empty user parses");
        assert_eq!(user, account::UserEntity::default());
        let app: app::AppEntity = serde_json::from_str("{}").expect("empty app parses");
        assert_eq!(app, app::AppEntity::default());
        let po: app::row::AppOidcConfigRow =
            serde_json::from_str("{}").expect("empty oidc po parses");
        assert_eq!(po, app::row::AppOidcConfigRow::default());
        let job: identitysource::config::JobConfig =
            serde_json::from_str("{}").expect("empty job config parses");
        assert_eq!(job, identitysource::config::JobConfig::default());
    }
}
