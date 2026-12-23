use std::collections::HashMap;
use std::sync::OnceLock;

const ZH_BUNDLE: &str = include_str!("../../brainid-communal/resources/i18n/messages.properties");
const EN_BUNDLE: &str =
    include_str!("../../brainid-communal/resources/i18n/messages_en.properties");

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

fn parse_bundle(source: &str) -> HashMap<String, String> {
    let mut entries = HashMap::new();
    let mut lines = source.lines().peekable();
    while let Some(raw) = lines.next() {
        let line = raw.trim_start_matches([' ', '\t', '\u{feff}']);
        if line.is_empty() || line.starts_with('#') || line.starts_with('!') {
            continue;
        }
        let mut logical = line.to_string();
        while has_continuation(&logical) {
            logical.pop();
            if let Some(next) = lines.next() {
                logical.push_str(next.trim_start_matches([' ', '\t']));
            }
        }
        if let Some((key, value)) = split_property(&logical) {
            entries.insert(unescape(&key), unescape(&value));
        }
    }
    entries
}

fn has_continuation(line: &str) -> bool {
    let trailing = line.chars().rev().take_while(|c| *c == '\\').count();
    trailing % 2 == 1
}

fn split_property(line: &str) -> Option<(String, String)> {
    let mut escaped = false;
    for (index, ch) in line.char_indices() {
        if escaped {
            escaped = false;
            continue;
        }
        if ch == '\\' {
            escaped = true;
            continue;
        }
        if ch == '=' || ch == ':' {
            let key = line[..index].trim().to_string();
            let value = line[index + ch.len_utf8()..].trim_start().to_string();
            return Some((key, value));
        }
        if ch == ' ' || ch == '\t' {
            let rest = line[index..].trim_start();
            if let Some(stripped) = rest.strip_prefix(['=', ':']) {
                return Some((
                    line[..index].trim().to_string(),
                    stripped.trim_start().to_string(),
                ));
            }
            if rest.is_empty() {
                return Some((line[..index].trim().to_string(), String::new()));
            }
        }
    }
    None
}

fn unescape(value: &str) -> String {
    let mut out = String::with_capacity(value.len());
    let mut chars = value.chars().peekable();
    while let Some(ch) = chars.next() {
        if ch != '\\' {
            out.push(ch);
            continue;
        }
        match chars.next() {
            Some('u') => {
                let digits: String = (0..4).filter_map(|_| chars.next()).collect();
                if let Ok(code) = u32::from_str_radix(&digits, 16) {
                    out.extend(char::from_u32(code));
                }
            }
            Some('n') => out.push('\n'),
            Some('t') => out.push('\t'),
            Some('r') => out.push('\r'),
            Some(other) => out.push(other),
            None => out.push('\\'),
        }
    }
    out
}

fn zh_bundle() -> &'static HashMap<String, String> {
    static BUNDLE: OnceLock<HashMap<String, String>> = OnceLock::new();
    BUNDLE.get_or_init(|| parse_bundle(ZH_BUNDLE))
}

fn en_bundle() -> &'static HashMap<String, String> {
    static BUNDLE: OnceLock<HashMap<String, String>> = OnceLock::new();
    BUNDLE.get_or_init(|| parse_bundle(EN_BUNDLE))
}

pub struct Messages;

impl Messages {
    pub fn find(locale: Locale, key: &str) -> Option<String> {
        let bundle = match locale {
            Locale::ZhCn => zh_bundle(),
            Locale::EnUs => en_bundle(),
        };
        bundle.get(key).cloned()
    }

    pub fn get_locale(locale: Locale, key: &str, args: &[String]) -> String {
        let Some(pattern) = Self::find(locale, key) else {
            return key.to_string();
        };
        if args.is_empty() {
            return pattern;
        }
        format_pattern(&pattern, args)
    }

    pub fn get(key: &str, args: &[String]) -> String {
        Self::get_locale(current_locale(), key, args)
    }

    pub fn get0(key: &str) -> String {
        Self::get(key, &[])
    }
}

fn format_pattern(pattern: &str, args: &[String]) -> String {
    let mut out = String::with_capacity(pattern.len());
    let mut chars = pattern.chars().peekable();
    while let Some(ch) = chars.next() {
        if ch != '{' {
            out.push(ch);
            continue;
        }
        let mut token = String::new();
        let mut closed = false;
        for c in chars.by_ref() {
            if c == '}' {
                closed = true;
                break;
            }
            token.push(c);
        }
        if !closed {
            out.push('{');
            out.push_str(&token);
            continue;
        }
        let index_part = token.split(',').next().unwrap_or_default().trim();
        if let Ok(index) = index_part.parse::<usize>() {
            if let Some(arg) = args.get(index) {
                out.push_str(arg);
            } else {
                out.push('{');
                out.push_str(&token);
                out.push('}');
            }
        } else {
            out.push('{');
            out.push_str(&token);
            out.push('}');
        }
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn bundles_have_the_same_keys() {
        let zh = zh_bundle();
        let en = en_bundle();
        assert!(zh.len() > 1000);
        let mut zh_keys: Vec<_> = zh.keys().collect();
        let mut en_keys: Vec<_> = en.keys().collect();
        zh_keys.sort();
        en_keys.sort();
        assert_eq!(zh_keys, en_keys);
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
            Messages::get_locale(Locale::EnUs, "missing.key", &[]),
            "missing.key"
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
