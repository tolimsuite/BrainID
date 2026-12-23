use async_trait::async_trait;
use brainid_communal::entity::app::row::{
    AppCasConfigRow, AppFormConfigRow, AppJwtConfigRow, AppOidcConfigRow, AppSamlConfigRow,
};
use brainid_communal::entity::app::{
    AppAccountEntity, AppCasConfigEntity, AppCertEntity, AppEntity, AppFormConfigEntity,
    AppGroupAssociationEntity, AppJwtConfigEntity, AppOidcConfigEntity, AppSamlConfigEntity,
};
use brainid_communal::enums::app::AppCertUsingType;
use brainid_support::exception::BrainIdException;

#[async_trait]
pub trait AppRepository: Send + Sync {
    async fn save(&self, entity: AppEntity) -> Result<AppEntity, BrainIdException>;
    async fn find_by_id(&self, app_id: &str) -> Result<Option<AppEntity>, BrainIdException>;
    async fn find_by_code(&self, app_code: &str) -> Result<Option<AppEntity>, BrainIdException>;
    async fn delete_by_id(&self, app_id: &str) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait AppAccountRepository: Send + Sync {
    async fn find_by_app_id_and_user_id_and_defaulted_is_true(
        &self,
        app_id: &str,
        user_id: &str,
    ) -> Result<Option<AppAccountEntity>, BrainIdException>;
    async fn delete_all_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait AppGroupAssociationRepository: Send + Sync {
    async fn save_all(
        &self,
        entities: Vec<AppGroupAssociationEntity>,
    ) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait AppAccessPolicyRepository: Send + Sync {
    async fn delete_all_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait AppCertRepository: Send + Sync {
    async fn save(&self, entity: AppCertEntity) -> Result<(), BrainIdException>;
    async fn find_by_app_id_and_using_type(
        &self,
        app_id: &str,
        using_type: AppCertUsingType,
    ) -> Result<Option<AppCertEntity>, BrainIdException>;
    async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait AppCasConfigRepository: Send + Sync {
    async fn find_by_app_code(
        &self,
        app_code: &str,
    ) -> Result<Option<AppCasConfigRow>, BrainIdException>;
    async fn find_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppCasConfigEntity>, BrainIdException>;
    async fn get_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppCasConfigRow>, BrainIdException>;
    async fn save(&self, entity: AppCasConfigEntity) -> Result<(), BrainIdException>;
    async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait AppFormConfigRepository: Send + Sync {
    async fn find_by_app_code(
        &self,
        app_code: &str,
    ) -> Result<Option<AppFormConfigRow>, BrainIdException>;
    async fn find_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppFormConfigEntity>, BrainIdException>;
    async fn get_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppFormConfigRow>, BrainIdException>;
    async fn save(&self, entity: AppFormConfigEntity) -> Result<(), BrainIdException>;
    async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait AppJwtConfigRepository: Send + Sync {
    async fn find_by_app_code(
        &self,
        app_code: &str,
    ) -> Result<Option<AppJwtConfigRow>, BrainIdException>;
    async fn find_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppJwtConfigEntity>, BrainIdException>;
    async fn get_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppJwtConfigRow>, BrainIdException>;
    async fn save(&self, entity: AppJwtConfigEntity) -> Result<(), BrainIdException>;
    async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait AppOidcConfigRepository: Send + Sync {
    async fn find_by_app_code(
        &self,
        app_code: &str,
    ) -> Result<Option<AppOidcConfigRow>, BrainIdException>;
    async fn find_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppOidcConfigEntity>, BrainIdException>;
    async fn get_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppOidcConfigRow>, BrainIdException>;
    async fn save(&self, entity: AppOidcConfigEntity) -> Result<(), BrainIdException>;
    async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException>;
}

#[async_trait]
pub trait AppSamlConfigRepository: Send + Sync {
    async fn find_by_app_code(
        &self,
        app_code: &str,
    ) -> Result<Option<AppSamlConfigRow>, BrainIdException>;
    async fn find_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppSamlConfigEntity>, BrainIdException>;
    async fn get_by_app_id(
        &self,
        app_id: &str,
    ) -> Result<Option<AppSamlConfigRow>, BrainIdException>;
    async fn save(&self, entity: AppSamlConfigEntity) -> Result<(), BrainIdException>;
    async fn delete_by_app_id(&self, app_id: &str) -> Result<(), BrainIdException>;
}
