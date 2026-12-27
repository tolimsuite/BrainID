use proc_macro::TokenStream;
use proc_macro2::TokenStream as TokenStream2;
use quote::quote;
use syn::{Attribute, ItemFn, LitStr, ReturnType, Token, parse::Parser, punctuated::Punctuated};

pub(crate) fn ensure_async_fn(input: &ItemFn) -> Option<TokenStream> {
    if input.sig.asyncness.is_none() {
        let msg = format!(
            "bd_check_* requires `{}` to be async (`async fn`)",
            input.sig.ident
        );
        return Some(
            syn::Error::new_spanned(&input.sig.ident, msg)
                .to_compile_error()
                .into(),
        );
    }
    None
}

pub(crate) fn ensure_result_fn(input: &ItemFn) -> Option<TokenStream> {
    if matches!(input.sig.output, ReturnType::Default) {
        let msg = format!(
            "bd_check_* requires `{}` to return `Result<T, E>` where `E: From<bd_token_core::BdTokenError>`",
            input.sig.ident
        );
        return Some(
            syn::Error::new_spanned(&input.sig.ident, msg)
                .to_compile_error()
                .into(),
        );
    }
    None
}

pub(crate) fn has_sa_ignore(attrs: &[Attribute]) -> bool {
    attrs.iter().any(|a| a.path().is_ident("bd_ignore"))
}

pub(crate) fn has_sa_check(attrs: &[Attribute]) -> bool {
    attrs.iter().any(|a| {
        a.path()
            .get_ident()
            .is_some_and(|id| id.to_string().starts_with("bd_check_"))
    })
}

pub(crate) fn reject_ignore_conflict(input: &ItemFn) -> Option<TokenStream> {
    if has_sa_ignore(&input.attrs) && has_sa_check(&input.attrs) {
        return Some(
            syn::Error::new_spanned(
                &input.sig.ident,
                "cannot combine #[bd_ignore] with #[bd_check_*]; pick one",
            )
            .to_compile_error()
            .into(),
        );
    }
    None
}

pub(crate) fn expand_checked_fn(input: &ItemFn, check_code: TokenStream2) -> TokenStream {
    if let Some(err) = ensure_async_fn(input) {
        return err;
    }
    if let Some(err) = ensure_result_fn(input) {
        return err;
    }
    if let Some(err) = reject_ignore_conflict(input) {
        return err;
    }

    let fn_name = &input.sig.ident;
    let fn_inputs = &input.sig.inputs;
    let fn_output = &input.sig.output;
    let fn_body = &input.block;
    let fn_attrs = &input.attrs;
    let fn_vis = &input.vis;
    let fn_asyncness = &input.sig.asyncness;
    let fn_generics = &input.sig.generics;
    let fn_where_clause = &input.sig.generics.where_clause;

    quote! {
        #(#fn_attrs)*
        #fn_vis #fn_asyncness fn #fn_name #fn_generics(#fn_inputs) #fn_output #fn_where_clause {
            #check_code
            #fn_body
        }
    }
    .into()
}

pub(crate) fn parse_nonempty_str_list(
    attr: TokenStream,
    empty_msg: &str,
) -> Result<Vec<LitStr>, TokenStream> {
    let parser = Punctuated::<LitStr, Token![,]>::parse_terminated;
    match parser.parse(attr) {
        Ok(list) => {
            let lits: Vec<LitStr> = list.into_iter().collect();
            if lits.is_empty() {
                Err(syn::Error::new(proc_macro2::Span::call_site(), empty_msg)
                    .to_compile_error()
                    .into())
            } else {
                Ok(lits)
            }
        }
        Err(e) => Err(e.to_compile_error().into()),
    }
}

pub(crate) fn resolve_login_id_tokens() -> TokenStream2 {
    quote! {
        let __sa_login_id = bd_token_core::StpUtil::get_login_id_as_string().await?;
    }
}

pub(crate) fn check_login_async_tokens() -> TokenStream2 {
    quote! {
        bd_token_core::StpUtil::check_login_current_async().await?;
    }
}
