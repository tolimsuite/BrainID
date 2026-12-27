use std::sync::OnceLock;

use fluent_bundle::concurrent::FluentBundle;
use fluent_bundle::resolver::ResolverError;
use fluent_bundle::resolver::errors::ReferenceKind;
use fluent_bundle::{FluentArgs, FluentError, FluentResource, FluentValue};

const ZH_BUNDLE: &str = include_str!("../../brainid-communal/assets/i18n/zh-CN/main.flt");
const EN_BUNDLE: &str = include_str!("../../brainid-communal/assets/i18n/en-US/main.flt");

#[derive(Debug, Clone, Copy, PartialEq, Eq, Default)]
pub enum Locale {
    #[default]
    ZhCn,
    EnUs,
}

impl Locale {
    pub fn match_tag(tag: &str) -> Option<Locale> {
        let normalized = tag.trim().to_ascii_lowercase();
        if normalized.starts_with("zh") {
            Some(Locale::ZhCn)
        } else if normalized.starts_with("en") {
            Some(Locale::EnUs)
        } else {
            None
        }
    }

    pub fn resolve(cookie: Option<&str>, accept_language: Option<&str>) -> Locale {
        if let Some(locale) = cookie.and_then(Self::match_tag) {
            return locale;
        }
        if let Some(header) = accept_language {
            for range in header.split(",") {
                let tag = range.split(";").next().unwrap_or_default();
                if let Some(locale) = Self::match_tag(tag) {
                    return locale;
                }
            }
        }
        Locale::ZhCn
    }
}

tokio::task_local! {
    static CURRENT_LOCALE: Locale;
}

pub fn current_locale() -> Locale {
    CURRENT_LOCALE
        .try_with(|locale| *locale)
        .unwrap_or(Locale::ZhCn)
}

pub async fn with_locale<F: std::future::Future>(locale: Locale, future: F) -> F::Output {
    CURRENT_LOCALE.scope(locale, future).await
}

fn build_bundle(source: &str, locale_tag: &str) -> FluentBundle<FluentResource> {
    let resource = FluentResource::try_new(source.to_string()).unwrap_or_else(|(_, errors)| {
        panic!("invalid {locale_tag} message bundle: {errors:?}");
    });
    let mut bundle =
        FluentBundle::new_concurrent(vec![locale_tag.parse().unwrap_or_else(|error| {
            panic!("invalid {locale_tag} message bundle locale: {error}")
        })]);
    bundle.set_use_isolating(false);
    bundle.add_resource(resource).unwrap_or_else(|errors| {
        panic!("invalid {locale_tag} message bundle: {errors:?}");
    });
    bundle
}

fn zh_bundle() -> &'static FluentBundle<FluentResource> {
    static BUNDLE: OnceLock<FluentBundle<FluentResource>> = OnceLock::new();
    BUNDLE.get_or_init(|| build_bundle(ZH_BUNDLE, "zh-CN"))
}

fn en_bundle() -> &'static FluentBundle<FluentResource> {
    static BUNDLE: OnceLock<FluentBundle<FluentResource>> = OnceLock::new();
    BUNDLE.get_or_init(|| build_bundle(EN_BUNDLE, "en-US"))
}

fn bundle(locale: Locale) -> &'static FluentBundle<FluentResource> {
    match locale {
        Locale::ZhCn => zh_bundle(),
        Locale::EnUs => en_bundle(),
    }
}

fn message_id(key: &str) -> String {
    key.replace('.', "-")
}

fn render_message(locale: Locale, key: &str, args: &[String]) -> Option<String> {
    let bundle = bundle(locale);
    let message = bundle.get_message(&message_id(key))?;
    let pattern = message.value()?;
    let mut fluent_args = FluentArgs::new();
    for (index, arg) in args.iter().enumerate() {
        fluent_args.set(format!("arg{index}"), FluentValue::from(arg.as_str()));
    }
    let mut errors = Vec::new();
    let mut formatted = bundle
        .format_pattern(pattern, Some(&fluent_args), &mut errors)
        .into_owned();
    for error in errors {
        let FluentError::ResolverError(ResolverError::Reference(ReferenceKind::Variable { id })) =
            error
        else {
            continue;
        };
        let placeholder = id
            .strip_prefix("arg")
            .and_then(|index| index.parse::<usize>().ok())
            .map_or_else(|| format!("{{{id}}}"), |index| format!("{{{index}}}"));
        formatted = formatted.replace(&format!("{{${id}}}"), &placeholder);
    }
    Some(formatted)
}

pub struct Messages;

impl Messages {
    pub fn find(locale: Locale, key: &str) -> Option<String> {
        render_message(locale, key, &[])
    }

    pub fn get_locale(locale: Locale, key: &str, args: &[String]) -> String {
        render_message(locale, key, args).unwrap_or_else(|| key.to_string())
    }

    pub fn get(key: &str, args: &[String]) -> String {
        Self::get_locale(current_locale(), key, args)
    }

    pub fn get0(key: &str) -> String {
        Self::get(key, &[])
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn message_ids(source: &str) -> Vec<String> {
        let mut ids: Vec<String> = source
            .lines()
            .filter_map(|line| line.split_once(" = ").map(|(id, _)| id.to_string()))
            .collect();
        ids.sort();
        ids
    }

    #[test]
    fn bundles_have_the_same_keys() {
        let zh = FluentResource::try_new(ZH_BUNDLE.to_string()).expect("zh-CN bundle parses");
        let en = FluentResource::try_new(EN_BUNDLE.to_string()).expect("en-US bundle parses");
        let zh_ids = message_ids(ZH_BUNDLE);
        let en_ids = message_ids(EN_BUNDLE);
        assert!(zh_ids.len() > 1000);
        assert_eq!(zh_ids, en_ids);
        assert_eq!(zh.entries().count(), zh_ids.len());
        assert_eq!(en.entries().count(), en_ids.len());
    }

    #[test]
    fn lookup_and_format_match_the_bundles() {
        assert_eq!(
            Messages::get_locale(Locale::ZhCn, "error.support.result.success", &[]),
            "操作成功"
        );
        assert_eq!(
            Messages::get_locale(Locale::EnUs, "error.support.result.success", &[]),
            "Operation succeeded"
        );
        assert_eq!(
            Messages::get_locale(
                Locale::ZhCn,
                "error.audit.aggregation_missing",
                &["agg".to_string()]
            ),
            "缺少审计聚合 [agg]"
        );
        assert_eq!(
            Messages::get_locale(
                Locale::ZhCn,
                "error.support.password.length",
                &["8".to_string(), "64".to_string()]
            ),
            "密码长度必须在 8 到 64 个字符之间"
        );
        assert_eq!(
            Messages::get_locale(Locale::EnUs, "missing.key", &[]),
            "missing.key"
        );
    }

    #[test]
    fn preserves_unresolved_placeholders_and_raw_patterns() {
        assert_eq!(
            Messages::get_locale(
                Locale::ZhCn,
                "error.support.password.length",
                &["8".to_string()]
            ),
            "密码长度必须在 8 到 {1} 个字符之间"
        );
        assert_eq!(
            Messages::get_locale(Locale::EnUs, "validation.support.page.size.range", &[]),
            "Page size must be between {min} and {max}"
        );
        assert_eq!(
            Messages::find(Locale::ZhCn, "error.support.password.length"),
            Some("密码长度必须在 {0} 到 {1} 个字符之间".to_string())
        );
    }

    #[test]
    fn decodes_escaped_newline() {
        assert_eq!(
            Messages::get_locale(Locale::ZhCn, "log.open_api.password_policy.rejected", &[]),
            "密码策略拒绝了该密码\n"
        );
    }

    #[test]
    fn locale_resolution_prefers_cookie_then_header_then_chinese() {
        assert_eq!(Locale::resolve(Some("en-US"), Some("zh-CN")), Locale::EnUs);
        assert_eq!(
            Locale::resolve(Some("fr"), Some("en-GB,en;q=0.8")),
            Locale::EnUs
        );
        assert_eq!(Locale::resolve(None, None), Locale::ZhCn);
        assert_eq!(Locale::resolve(None, Some("fr-FR")), Locale::ZhCn);
    }
}
