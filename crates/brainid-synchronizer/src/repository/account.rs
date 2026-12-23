use async_trait::async_trait;
use brainid_communal::entity::account::{OrganizationEntity, OrganizationMemberEntity, UserEntity};
use brainid_communal::enums::app::AppPolicySubjectType;
use brainid_support::exception::BrainIdException;

#[async_trait]
pub trait UserRepository: Send + Sync {
    async fn find_all_by_identity_source_id(
        &self,
        identity_source_id: &str,
    ) -> Result<Vec<UserEntity>, BrainIdException>;

    async fn find_all_by_org_id_not_exist_and_identity_source_id(
        &self,
        identity_source_id: &str,
    ) -> Result<Vec<UserEntity>, BrainIdException>;

    async fn find_by_identity_source_id_and_external_id(
        &self,
        identity_source_id: &str,
        external_id: &str,
    ) -> Result<Option<UserEntity>, BrainIdException>;

    async fn find_by_identity_source_id_and_external_id_in(
        &self,
        identity_source_id: &str,
        external_ids: &[String],
    ) -> Result<Vec<UserEntity>, BrainIdException>;

    async fn find_all_by_username_in(
        &self,
        usernames: &[String],
    ) -> Result<Vec<UserEntity>, BrainIdException>;

    async fn find_all_by_email_in(
        &self,
        emails: &[String],
    ) -> Result<Vec<UserEntity>, BrainIdException>;

    async fn find_all_by_phone_in(
        &self,
        phones: &[String],
    ) -> Result<Vec<UserEntity>, BrainIdException>;

    async fn batch_save(&self, users: Vec<UserEntity>) -> Result<(), BrainIdException>;

    async fn batch_update(&self, users: Vec<UserEntity>) -> Result<(), BrainIdException>;

    async fn delete_all_by_id(&self, ids: Vec<String>) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait UserDetailRepository: Send + Sync {
    async fn delete_all_by_user_id_in(&self, user_ids: Vec<String>)
    -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait OrganizationRepository: Send + Sync {
    async fn find_by_id(&self, id: &str) -> Result<Option<OrganizationEntity>, BrainIdException>;

    async fn find_by_identity_source_id(
        &self,
        identity_source_id: &str,
    ) -> Result<Vec<OrganizationEntity>, BrainIdException>;

    async fn find_by_identity_source_id_and_external_id(
        &self,
        identity_source_id: &str,
        external_id: &str,
    ) -> Result<Option<OrganizationEntity>, BrainIdException>;

    async fn find_by_identity_source_id_and_external_id_in(
        &self,
        identity_source_id: &str,
        external_ids: &[String],
    ) -> Result<Vec<OrganizationEntity>, BrainIdException>;

    async fn find_by_identity_source_id_and_id_in(
        &self,
        identity_source_id: &str,
        ids: &[String],
    ) -> Result<Vec<OrganizationEntity>, BrainIdException>;

    async fn find_by_parent_id(
        &self,
        parent_id: &str,
    ) -> Result<Vec<OrganizationEntity>, BrainIdException>;

    async fn save(
        &self,
        entity: OrganizationEntity,
    ) -> Result<OrganizationEntity, BrainIdException>;

    async fn batch_save(&self, entities: Vec<OrganizationEntity>) -> Result<(), BrainIdException>;

    async fn batch_update(&self, entities: Vec<OrganizationEntity>)
    -> Result<(), BrainIdException>;

    async fn delete_all_by_id(&self, ids: Vec<String>) -> Result<(), BrainIdException>;

    async fn update_is_leaf(&self, id: &str, leaf: bool) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait OrganizationMemberRepository: Send + Sync {
    async fn find_all_by_user_id(
        &self,
        user_id: &str,
    ) -> Result<Vec<OrganizationMemberEntity>, BrainIdException>;

    async fn batch_save(
        &self,
        entities: Vec<OrganizationMemberEntity>,
    ) -> Result<(), BrainIdException>;

    async fn delete_all_by_user_id_in(&self, user_ids: Vec<String>)
    -> Result<(), BrainIdException>;

    async fn delete_all_by_org_id_in(&self, org_ids: Vec<String>) -> Result<(), BrainIdException>;

    async fn delete_by_org_id_and_user_id(
        &self,
        org_id: &str,
        user_id: &str,
    ) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait UserGroupMemberRepository: Send + Sync {
    async fn delete_all_by_user_id_in(&self, user_ids: Vec<String>)
    -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait AppAccessPolicyRepository: Send + Sync {
    async fn delete_all_by_subject_id_in_and_subject_type(
        &self,
        subject_ids: Vec<String>,
        subject_type: AppPolicySubjectType,
    ) -> Result<(), BrainIdException>;
}
