use axum::http::Method;
use brainid_communal::constant::synchronizer_constants::EVENT_RECEIVE_PATH;
use brainid_core::web::is_api_path;

pub fn ignored(_method: &Method, path: &str) -> bool {
    if !is_api_path(path) {
        return true;
    }
    path.strip_prefix(EVENT_RECEIVE_PATH)
        .and_then(|rest| rest.strip_prefix('/'))
        .is_some_and(|code| !code.is_empty() && !code.contains('/'))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn ignores_identity_source_event_receive_for_one_segment() {
        assert!(ignored(
            &Method::POST,
            "/apis/brainid.tolim.cn/v1/synchronizer/event_receive/feishu-code"
        ));
        assert!(ignored(
            &Method::DELETE,
            "/apis/brainid.tolim.cn/v1/synchronizer/event_receive/feishu-code"
        ));
    }

    #[test]
    fn protects_other_routes_and_event_receive_subpaths() {
        for path in [
            "/apis/brainid.tolim.cn/v1/synchronizer/event_receive",
            "/apis/brainid.tolim.cn/v1/synchronizer/event_receive/",
            "/apis/brainid.tolim.cn/v1/synchronizer/event_receive/a/b",
            "/apis/brainid.tolim.cn/v1/user_group/create",
            "/apis/brainid.tolim.cn/v1/logout",
        ] {
            assert!(!ignored(&Method::POST, path), "{path}");
        }
    }

    #[test]
    fn leaves_non_api_paths_to_other_filter_chains() {
        assert!(ignored(&Method::POST, "/oauth2/authorization/mgt"));
        assert!(ignored(&Method::POST, "/actuator/health"));
    }
}
