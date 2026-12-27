use proc_macro::TokenStream;
use quote::quote;
use syn::{Item, parse_macro_input};

use crate::utils::has_sa_check;

pub(crate) fn bd_ignore_impl(_attr: TokenStream, item: TokenStream) -> TokenStream {
    let input = parse_macro_input!(item as Item);
    match input {
        Item::Fn(item_fn) => {
            if has_sa_check(&item_fn.attrs) {
                return syn::Error::new_spanned(
                    &item_fn.sig.ident,
                    "cannot combine #[bd_ignore] with #[bd_check_*]; pick one",
                )
                .to_compile_error()
                .into();
            }
            quote! { #item_fn }.into()
        }
        Item::Struct(s) => quote! { #s }.into(),
        Item::Impl(i) => quote! { #i }.into(),
        other => quote! { #other }.into(),
    }
}
