#![allow(clippy::print_stdout, clippy::print_stderr)]

use bd_token_core::BdTokenResult;
use bd_token_macro::*;

#[bd_check_login]
async fn user_info() -> BdTokenResult<String> {
    Ok("User info - requires login".to_string())
}

#[bd_check_permission("user:read")]
async fn get_user(id: u64) -> BdTokenResult<String> {
    Ok(format!("Get user {} - requires user:read permission", id))
}

#[bd_check_permission("user:write")]
async fn update_user(id: u64, name: String) -> BdTokenResult<String> {
    Ok(format!(
        "Update user {} to {} - requires user:write permission",
        id, name
    ))
}

#[bd_check_permission("user:delete")]
async fn delete_user(id: u64) -> BdTokenResult<String> {
    Ok(format!(
        "Delete user {} - requires user:delete permission",
        id
    ))
}

#[bd_check_role("admin")]
async fn admin_panel() -> BdTokenResult<String> {
    Ok("Admin panel - requires admin role".to_string())
}

#[bd_check_role("moderator")]
async fn moderate_content(content_id: u64) -> BdTokenResult<String> {
    Ok(format!(
        "Moderate content {} - requires moderator role",
        content_id
    ))
}

#[bd_check_permissions_and("user:read", "user:write")]
async fn manage_user() -> BdTokenResult<String> {
    Ok("Manage user - requires both user:read AND user:write permissions".to_string())
}

#[bd_check_permissions_or("admin:all", "super:all")]
async fn super_admin_action() -> BdTokenResult<String> {
    Ok("Super admin action - requires admin:all OR super:all permission".to_string())
}

#[bd_check_roles_and("admin", "super")]
async fn super_admin_panel() -> BdTokenResult<String> {
    Ok("Super admin panel - requires both admin AND super roles".to_string())
}

#[bd_check_roles_or("admin", "moderator")]
async fn moderate_or_admin() -> BdTokenResult<String> {
    Ok("Moderate or admin - requires admin OR moderator role".to_string())
}

#[bd_check_safe]
async fn transfer_money() -> BdTokenResult<String> {
    Ok("Transfer - requires secondary auth".to_string())
}

#[bd_check_safe("pay")]
async fn pay_order() -> BdTokenResult<String> {
    Ok("Pay - requires pay secondary auth".to_string())
}

#[bd_check_disable]
async fn active_account_action() -> BdTokenResult<String> {
    Ok("Active account only".to_string())
}

#[bd_check_disable("login", level = 1)]
async fn not_banned_login() -> BdTokenResult<String> {
    Ok("Not banned for login service".to_string())
}

#[bd_check_or(permission = "user:read", role = "admin")]
async fn read_or_admin() -> BdTokenResult<String> {
    Ok("Read or admin role".to_string())
}

#[bd_ignore]
async fn public_api() -> String {
    "Public API - no authentication required".to_string()
}

#[bd_ignore]
async fn health_check() -> String {
    "OK - health check doesn't need auth".to_string()
}

#[bd_ignore]
struct PublicController;

impl PublicController {
    async fn home() -> String {
        "Home page - public access".to_string()
    }

    #[allow(dead_code)]
    async fn about() -> String {
        "About page - public access".to_string()
    }
}

struct ApiController;

#[bd_ignore]
impl ApiController {
    async fn version() -> String {
        "v1.0.0 - version API is public".to_string()
    }

    #[allow(dead_code)]
    async fn status() -> String {
        "running - status API is public".to_string()
    }
}

struct UserController;

impl UserController {
    #[bd_ignore]
    async fn register(username: String) -> String {
        format!("Register user: {} - public", username)
    }

    #[bd_check_login]
    async fn profile() -> BdTokenResult<String> {
        Ok("User profile - requires login".to_string())
    }

    #[bd_check_permission("user:update_profile")]
    async fn update_profile(data: String) -> BdTokenResult<String> {
        Ok(format!("Update profile: {} - requires permission", data))
    }

    #[bd_check_role("admin")]
    async fn list_all_users() -> BdTokenResult<String> {
        Ok("List all users - requires admin role".to_string())
    }
}

#[tokio::main]
async fn main() {
    println!("=== bd-token-macro 示例 ===\n");

    println!("1. 公开API（#[bd_ignore]，无 HTTP 层）:");
    println!("   {}", public_api().await);
    println!("   {}", health_check().await);

    println!("\n2. 控制器示例:");
    println!("   {}", PublicController::home().await);
    println!("   {}", ApiController::version().await);
    println!("   {}", UserController::register("Bob".to_string()).await);

    println!("\n3. 需要登录的接口（未设置上下文，预期返回 Err）:");
    println!("   user_info: {:?}", user_info().await);
    println!("   get_user: {:?}", get_user(123).await);
    println!("   admin_panel: {:?}", admin_panel().await);

    println!("\n注意：带认证宏的函数需要配合中间件使用，单独调用会因为缺少上下文而返回错误。");
}
