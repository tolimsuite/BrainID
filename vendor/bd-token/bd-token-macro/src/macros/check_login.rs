use proc_macro::TokenStream;
use syn::{ItemFn, parse_macro_input};

use crate::utils::{check_login_async_tokens, expand_checked_fn};

pub(crate) fn bd_check_login_impl(_attr: TokenStream, item: TokenStream) -> TokenStream {
    let input = parse_macro_input!(item as ItemFn);
    let auth_check = check_login_async_tokens();
    expand_checked_fn(&input, auth_check)
}
