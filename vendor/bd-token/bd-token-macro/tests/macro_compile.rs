use bd_token_core::BdTokenResult;
use bd_token_macro::*;

#[bd_check_safe]
async fn need_safe_default() -> BdTokenResult<()> {
    Ok(())
}

#[bd_check_safe("pay")]
async fn need_safe_pay() -> BdTokenResult<()> {
    Ok(())
}

#[bd_check_disable]
async fn need_not_disabled() -> BdTokenResult<()> {
    Ok(())
}

#[bd_check_disable("login", level = 1)]
async fn need_not_disabled_level() -> BdTokenResult<()> {
    Ok(())
}

#[bd_check_or(permission = "admin:read", role = "admin")]
async fn need_or_auth() -> BdTokenResult<()> {
    Ok(())
}

#[bd_check_or(login, permission = "user:read")]
async fn need_or_login_or_perm() -> BdTokenResult<()> {
    Ok(())
}
