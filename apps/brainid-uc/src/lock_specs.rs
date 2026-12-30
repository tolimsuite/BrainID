use brainid_core::lock::{HttpLockSpec, LockArg};

pub static LOCK_SPECS: &[HttpLockSpec] = &[
    HttpLockSpec {
        http_method: "POST",
        path: "/apis/brainid.tolim.cn/v1/app/account/create",
        declaring_type: "brainid_uc::handlers::app_account",
        method: "createAppAccount",
        namespaces: None,
        lease_seconds: 1800,
        throw_exception: true,
        args: &[LockArg::Body],
    },
    HttpLockSpec {
        http_method: "PUT",
        path: "/apis/brainid.tolim.cn/v1/app/account/activate_default/{id}",
        declaring_type: "brainid_uc::handlers::app_account",
        method: "updateAppAccountSetDefault",
        namespaces: None,
        lease_seconds: 1800,
        throw_exception: true,
        args: &[LockArg::Path("id")],
    },
    HttpLockSpec {
        http_method: "PUT",
        path: "/apis/brainid.tolim.cn/v1/app/account/deactivate_default/{id}",
        declaring_type: "brainid_uc::handlers::app_account",
        method: "updateAppAccountUnsetDefault",
        namespaces: None,
        lease_seconds: 1800,
        throw_exception: true,
        args: &[LockArg::Path("id")],
    },
    HttpLockSpec {
        http_method: "DELETE",
        path: "/apis/brainid.tolim.cn/v1/app/account/delete/{id}",
        declaring_type: "brainid_uc::handlers::app_account",
        method: "deleteAppAccount",
        namespaces: None,
        lease_seconds: 1800,
        throw_exception: true,
        args: &[LockArg::Path("id")],
    },
    HttpLockSpec {
        http_method: "POST",
        path: "/apis/brainid.tolim.cn/v1/app/access_request/create",
        declaring_type: "brainid_uc::handlers::app_access_request",
        method: "createAppAccessRequest",
        namespaces: None,
        lease_seconds: 1800,
        throw_exception: true,
        args: &[LockArg::Body],
    },
    HttpLockSpec {
        http_method: "DELETE",
        path: "/apis/brainid.tolim.cn/v1/app/access_request/cancel/{id}",
        declaring_type: "brainid_uc::handlers::app_access_request",
        method: "cancelAppAccessRequest",
        namespaces: None,
        lease_seconds: 1800,
        throw_exception: true,
        args: &[LockArg::Path("id")],
    },
];

#[cfg(test)]
mod tests {
    use brainid_core::lock::{LockArg, find_lock_spec};

    use super::*;

    #[test]
    fn access_request_routes_have_lock_specs() {
        let create = find_lock_spec(
            LOCK_SPECS,
            "POST",
            "/apis/brainid.tolim.cn/v1/app/access_request/create",
        )
        .expect("create access request lock spec");
        assert_eq!(create.args, &[LockArg::Body][..]);
        let cancel = find_lock_spec(
            LOCK_SPECS,
            "DELETE",
            "/apis/brainid.tolim.cn/v1/app/access_request/cancel/{id}",
        )
        .expect("cancel access request lock spec");
        assert_eq!(cancel.args, &[LockArg::Path("id")][..]);
    }
}
