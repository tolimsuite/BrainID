use std::sync::Arc;

use async_trait::async_trait;
use brainid_communal::enums::app::{AppAccessRequestStatus, AuthorizationType};
use brainid_support::exception::BrainIdException;
use brainid_support::i18n::Messages;
use brainid_support::repository::page::{Page, PageModel};

use crate::error::ApiError;

use super::model::{
    AccessRequestOwnership, AppAccessRequestCreateParam, AppAccessRequestResult,
    NewAppAccessRequest, RequestableApp,
};

pub fn access_request_error(key: &str) -> BrainIdException {
    let status = match key {
        "error.uc.app_access_request.app_not_found" | "error.uc.app_access_request.not_found" => {
            404
        }
        "error.uc.app_access_request.cancel_forbidden" => 403,
        "error.uc.app_access_request.already_authorized"
        | "error.uc.app_access_request.pending_exists"
        | "error.uc.app_access_request.not_pending" => 409,
        "error.uc.app_access_request.not_approval" => 400,
        _ => 500,
    };
    BrainIdException::detailed("app_access_request_error", Messages::get0(key), status)
}

pub fn parse_status_filter(raw: Option<&str>) -> Result<Option<AppAccessRequestStatus>, ApiError> {
    let Some(value) = raw.map(str::trim).filter(|value| !value.is_empty()) else {
        return Ok(None);
    };
    AppAccessRequestStatus::from_code(&value.to_ascii_uppercase())
        .map(Some)
        .ok_or_else(|| ApiError::bad_request(Messages::get0("error.communal.enum.type_not_found")))
}

#[async_trait]
pub trait AppAccessRequestStore: Send + Sync {
    async fn find_requestable_app(&self, app_id: &str) -> Result<Option<RequestableApp>, ApiError>;
    async fn user_has_access(
        &self,
        user_id: &str,
        app_id: &str,
        subject_ids: &[String],
    ) -> Result<bool, ApiError>;
    async fn has_pending_request(&self, app_id: &str, user_id: &str) -> Result<bool, ApiError>;
    async fn insert_request(
        &self,
        request: NewAppAccessRequest,
    ) -> Result<AppAccessRequestResult, ApiError>;
    async fn find_request_ownership(
        &self,
        id: &str,
    ) -> Result<Option<AccessRequestOwnership>, ApiError>;
    async fn cancel_request(&self, id: &str, actor: &str) -> Result<(), ApiError>;
    async fn list_my_requests(
        &self,
        user_id: &str,
        status: Option<AppAccessRequestStatus>,
        page: &PageModel,
    ) -> Result<Page<AppAccessRequestResult>, ApiError>;
}

pub struct AppAccessRequestService {
    store: Arc<dyn AppAccessRequestStore>,
}

impl AppAccessRequestService {
    pub fn new(store: Arc<dyn AppAccessRequestStore>) -> Self {
        Self { store }
    }

    pub async fn create_request(
        &self,
        user_id: &str,
        actor: &str,
        subject_ids: &[String],
        param: &AppAccessRequestCreateParam,
    ) -> Result<AppAccessRequestResult, ApiError> {
        param.validate()?;
        let app_id = param.normalized_app_id();
        let Some(app) = self.store.find_requestable_app(app_id).await? else {
            return Err(access_request_error("error.uc.app_access_request.app_not_found").into());
        };
        if app.authorization_type != Some(AuthorizationType::Approval) {
            return Err(access_request_error("error.uc.app_access_request.not_approval").into());
        }
        if self
            .store
            .user_has_access(user_id, app_id, subject_ids)
            .await?
        {
            return Err(
                access_request_error("error.uc.app_access_request.already_authorized").into(),
            );
        }
        if self.store.has_pending_request(app_id, user_id).await? {
            return Err(access_request_error("error.uc.app_access_request.pending_exists").into());
        }
        let request = NewAppAccessRequest {
            id: uuid::Uuid::new_v4().to_string(),
            app_id: app_id.to_string(),
            user_id: user_id.to_string(),
            status: AppAccessRequestStatus::Pending,
            reason: param.normalized_reason(),
            create_by: actor.to_string(),
            update_by: actor.to_string(),
        };
        self.store.insert_request(request).await
    }

    pub async fn cancel_request(
        &self,
        user_id: &str,
        actor: &str,
        id: &str,
    ) -> Result<bool, ApiError> {
        let Some(ownership) = self.store.find_request_ownership(id).await? else {
            return Err(access_request_error("error.uc.app_access_request.not_found").into());
        };
        if ownership.user_id.as_deref() != Some(user_id) {
            return Err(
                access_request_error("error.uc.app_access_request.cancel_forbidden").into(),
            );
        }
        if ownership.status != Some(AppAccessRequestStatus::Pending) {
            return Err(access_request_error("error.uc.app_access_request.not_pending").into());
        }
        self.store.cancel_request(id, actor).await?;
        Ok(true)
    }

    pub async fn list_my_requests(
        &self,
        user_id: &str,
        status: Option<AppAccessRequestStatus>,
        page: &PageModel,
    ) -> Result<Page<AppAccessRequestResult>, ApiError> {
        self.store.list_my_requests(user_id, status, page).await
    }
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use super::*;
    use crate::app_access_request::model::AppAccessRequestResult;

    struct FakeStore {
        app: Mutex<Option<RequestableApp>>,
        has_access: bool,
        pending: bool,
        inserted: Mutex<Vec<NewAppAccessRequest>>,
        ownership: Mutex<Option<AccessRequestOwnership>>,
        cancelled: Mutex<Vec<(String, String)>>,
        requests: Mutex<Vec<AppAccessRequestResult>>,
    }

    impl Default for FakeStore {
        fn default() -> Self {
            Self {
                app: Mutex::new(Some(RequestableApp {
                    authorization_type: Some(AuthorizationType::Approval),
                })),
                has_access: false,
                pending: false,
                inserted: Mutex::new(Vec::new()),
                ownership: Mutex::new(None),
                cancelled: Mutex::new(Vec::new()),
                requests: Mutex::new(Vec::new()),
            }
        }
    }

    #[async_trait]
    impl AppAccessRequestStore for FakeStore {
        async fn find_requestable_app(
            &self,
            _app_id: &str,
        ) -> Result<Option<RequestableApp>, ApiError> {
            Ok(self.app.lock().unwrap().clone())
        }

        async fn user_has_access(
            &self,
            _user_id: &str,
            _app_id: &str,
            _subject_ids: &[String],
        ) -> Result<bool, ApiError> {
            Ok(self.has_access)
        }

        async fn has_pending_request(
            &self,
            _app_id: &str,
            _user_id: &str,
        ) -> Result<bool, ApiError> {
            Ok(self.pending)
        }

        async fn insert_request(
            &self,
            request: NewAppAccessRequest,
        ) -> Result<AppAccessRequestResult, ApiError> {
            let result = AppAccessRequestResult {
                id: Some(request.id.clone()),
                app_id: Some(request.app_id.clone()),
                user_id: Some(request.user_id.clone()),
                reason: request.reason.clone(),
                status: Some(request.status),
                create_time: Some(
                    chrono::NaiveDate::from_ymd_opt(2026, 12, 30)
                        .unwrap()
                        .and_hms_opt(10, 0, 0)
                        .unwrap(),
                ),
                ..AppAccessRequestResult::default()
            };
            self.inserted.lock().unwrap().push(request);
            Ok(result)
        }

        async fn find_request_ownership(
            &self,
            _id: &str,
        ) -> Result<Option<AccessRequestOwnership>, ApiError> {
            Ok(self.ownership.lock().unwrap().clone())
        }

        async fn cancel_request(&self, id: &str, actor: &str) -> Result<(), ApiError> {
            self.cancelled
                .lock()
                .unwrap()
                .push((id.to_string(), actor.to_string()));
            Ok(())
        }

        async fn list_my_requests(
            &self,
            _user_id: &str,
            status: Option<AppAccessRequestStatus>,
            page: &PageModel,
        ) -> Result<Page<AppAccessRequestResult>, ApiError> {
            let requests: Vec<_> = self
                .requests
                .lock()
                .unwrap()
                .iter()
                .filter(|request| status.is_none_or(|value| request.status == Some(value)))
                .cloned()
                .collect();
            Ok(Page::new(
                requests,
                brainid_support::repository::page::Pagination::new(0, 0, page.current),
            ))
        }
    }

    fn param(app_id: &str, reason: Option<&str>) -> AppAccessRequestCreateParam {
        AppAccessRequestCreateParam {
            app_id: Some(app_id.to_string()),
            reason: reason.map(str::to_string),
        }
    }

    fn error_description(error: ApiError) -> String {
        match error {
            ApiError::BrainId(exception) => exception.description().to_string(),
            other => panic!("unexpected error: {other:?}"),
        }
    }

    #[tokio::test]
    async fn create_inserts_pending_request_with_actor_username() {
        let store = Arc::new(FakeStore::default());
        let service = AppAccessRequestService::new(store.clone());
        let result = service
            .create_request(
                "user-1",
                "alice",
                &["user-1".to_string()],
                &param(" app-1 ", Some("  need access  ")),
            )
            .await
            .unwrap();
        assert_eq!(result.id.as_deref().map(str::len), Some(36));
        assert_eq!(result.status, Some(AppAccessRequestStatus::Pending));
        assert_eq!(result.reason.as_deref(), Some("need access"));
        let inserted = store.inserted.lock().unwrap();
        assert_eq!(inserted[0].app_id, "app-1");
        assert_eq!(inserted[0].create_by, "alice");
        assert_eq!(inserted[0].update_by, "alice");
        assert_eq!(inserted[0].status, AppAccessRequestStatus::Pending);
    }

    #[tokio::test]
    async fn create_rejects_missing_app_and_non_approval_apps() {
        let store = Arc::new(FakeStore {
            app: Mutex::new(None),
            ..FakeStore::default()
        });
        let service = AppAccessRequestService::new(store);
        let error = service
            .create_request("user-1", "alice", &[], &param("missing", None))
            .await
            .unwrap_err();
        assert_eq!(
            error_description(error),
            Messages::get0("error.uc.app_access_request.app_not_found")
        );

        let store = Arc::new(FakeStore {
            app: Mutex::new(Some(RequestableApp {
                authorization_type: Some(AuthorizationType::Authorization),
            })),
            ..FakeStore::default()
        });
        let service = AppAccessRequestService::new(store);
        let error = service
            .create_request("user-1", "alice", &[], &param("manual", None))
            .await
            .unwrap_err();
        assert_eq!(
            error_description(error),
            Messages::get0("error.uc.app_access_request.not_approval")
        );
    }

    #[tokio::test]
    async fn create_rejects_already_authorized_and_pending_requests() {
        let store = Arc::new(FakeStore {
            has_access: true,
            ..FakeStore::default()
        });
        let service = AppAccessRequestService::new(store);
        let error = service
            .create_request("user-1", "alice", &[], &param("app-1", None))
            .await
            .unwrap_err();
        assert_eq!(
            error_description(error),
            Messages::get0("error.uc.app_access_request.already_authorized")
        );

        let store = Arc::new(FakeStore {
            pending: true,
            ..FakeStore::default()
        });
        let service = AppAccessRequestService::new(store);
        let error = service
            .create_request("user-1", "alice", &[], &param("app-1", None))
            .await
            .unwrap_err();
        assert_eq!(
            error_description(error),
            Messages::get0("error.uc.app_access_request.pending_exists")
        );
    }

    #[tokio::test]
    async fn cancel_checks_ownership_and_pending_status() {
        let service = AppAccessRequestService::new(Arc::new(FakeStore::default()));
        let error = service
            .cancel_request("user-1", "alice", "missing")
            .await
            .unwrap_err();
        assert_eq!(
            error_description(error),
            Messages::get0("error.uc.app_access_request.not_found")
        );

        let store = Arc::new(FakeStore {
            ownership: Mutex::new(Some(AccessRequestOwnership {
                user_id: Some("user-2".to_string()),
                status: Some(AppAccessRequestStatus::Pending),
            })),
            ..FakeStore::default()
        });
        let error = AppAccessRequestService::new(store)
            .cancel_request("user-1", "alice", "req-1")
            .await
            .unwrap_err();
        assert_eq!(
            error_description(error),
            Messages::get0("error.uc.app_access_request.cancel_forbidden")
        );

        let store = Arc::new(FakeStore {
            ownership: Mutex::new(Some(AccessRequestOwnership {
                user_id: Some("user-1".to_string()),
                status: Some(AppAccessRequestStatus::Approved),
            })),
            ..FakeStore::default()
        });
        let error = AppAccessRequestService::new(store)
            .cancel_request("user-1", "alice", "req-1")
            .await
            .unwrap_err();
        assert_eq!(
            error_description(error),
            Messages::get0("error.uc.app_access_request.not_pending")
        );

        let store = Arc::new(FakeStore {
            ownership: Mutex::new(Some(AccessRequestOwnership {
                user_id: Some("user-1".to_string()),
                status: Some(AppAccessRequestStatus::Pending),
            })),
            ..FakeStore::default()
        });
        assert!(
            AppAccessRequestService::new(store.clone())
                .cancel_request("user-1", "alice", "req-1")
                .await
                .unwrap()
        );
        assert_eq!(
            store.cancelled.lock().unwrap().as_slice(),
            &[("req-1".to_string(), "alice".to_string())]
        );
    }

    #[test]
    fn parses_status_filter_case_insensitively_and_rejects_unknown_values() {
        assert_eq!(
            parse_status_filter(Some("pending")).unwrap(),
            Some(AppAccessRequestStatus::Pending)
        );
        assert_eq!(parse_status_filter(Some("  ")).unwrap(), None);
        assert!(parse_status_filter(Some("bogus")).is_err());
    }
}
