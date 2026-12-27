use proc_macro::TokenStream;

mod macros;
mod utils;

use macros::{
    check_disable::bd_check_disable_impl, check_http_basic::bd_check_http_basic_impl,
    check_login::bd_check_login_impl, check_or::bd_check_or_impl,
    check_permission::bd_check_permission_impl,
    check_permissions_and::bd_check_permissions_and_impl,
    check_permissions_or::bd_check_permissions_or_impl, check_role::bd_check_role_impl,
    check_roles_and::bd_check_roles_and_impl, check_roles_or::bd_check_roles_or_impl,
    check_safe::bd_check_safe_impl, check_same_token::bd_check_same_token_impl,
    check_terminal::bd_check_terminal_impl, ignore::bd_ignore_impl,
};

#[proc_macro_attribute]
pub fn bd_check_login(attr: TokenStream, item: TokenStream) -> TokenStream {
    bd_check_login_impl(attr, item)
}

#[proc_macro_attribute]
pub fn bd_check_permission(attr: TokenStream, item: TokenStream) -> TokenStream {
    bd_check_permission_impl(attr, item)
}

#[proc_macro_attribute]
pub fn bd_check_role(attr: TokenStream, item: TokenStream) -> TokenStream {
    bd_check_role_impl(attr, item)
}

#[proc_macro_attribute]
pub fn bd_check_permissions_and(attr: TokenStream, item: TokenStream) -> TokenStream {
    bd_check_permissions_and_impl(attr, item)
}

#[proc_macro_attribute]
pub fn bd_check_permissions_or(attr: TokenStream, item: TokenStream) -> TokenStream {
    bd_check_permissions_or_impl(attr, item)
}

#[proc_macro_attribute]
pub fn bd_check_roles_and(attr: TokenStream, item: TokenStream) -> TokenStream {
    bd_check_roles_and_impl(attr, item)
}

#[proc_macro_attribute]
pub fn bd_check_roles_or(attr: TokenStream, item: TokenStream) -> TokenStream {
    bd_check_roles_or_impl(attr, item)
}

#[proc_macro_attribute]
pub fn bd_ignore(attr: TokenStream, item: TokenStream) -> TokenStream {
    bd_ignore_impl(attr, item)
}

#[proc_macro_attribute]
pub fn bd_check_safe(attr: TokenStream, item: TokenStream) -> TokenStream {
    bd_check_safe_impl(attr, item)
}

#[proc_macro_attribute]
pub fn bd_check_disable(attr: TokenStream, item: TokenStream) -> TokenStream {
    bd_check_disable_impl(attr, item)
}

#[proc_macro_attribute]
pub fn bd_check_or(attr: TokenStream, item: TokenStream) -> TokenStream {
    bd_check_or_impl(attr, item)
}

#[proc_macro_attribute]
pub fn bd_check_terminal(attr: TokenStream, item: TokenStream) -> TokenStream {
    bd_check_terminal_impl(attr, item)
}

#[proc_macro_attribute]
pub fn bd_check_http_basic(attr: TokenStream, item: TokenStream) -> TokenStream {
    bd_check_http_basic_impl(attr, item)
}

#[proc_macro_attribute]
pub fn bd_check_same_token(attr: TokenStream, item: TokenStream) -> TokenStream {
    bd_check_same_token_impl(attr, item)
}
