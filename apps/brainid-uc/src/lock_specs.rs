//! Controller-level `@Lock` metadata ported from the legacy endpoint annotations (method,
//! path, declaring class and argument order drive the Redis lock key suffix).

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
];
