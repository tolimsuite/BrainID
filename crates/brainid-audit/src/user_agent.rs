//! Port of the browscap-java 1.5.1 ruleset and matcher used by
//! `cn.tolim.brainid.support.web.useragent.UserAgentUtils`.
//!
//! The rule data is the same browscap release bundled with browscap-java
//! (browscap-6001008), projected to the six fields the audit entity stores.
//! `rust/scripts/gen-browscap-data.py` regenerates the resource.

use std::io::Read;
use std::sync::OnceLock;

use flate2::read::ZlibDecoder;

use crate::entity::UserAgent;

const UNKNOWN: &str = "Unknown";

/// `UserAgentParserImpl.COMMON` from browscap-java 1.5.1.
const COMMON: [&str; 75] = [
    "-",
    "0",
    "1",
    "2",
    "3",
    "4",
    "5",
    "6",
    "7",
    "8",
    "9",
    "profile",
    "player",
    "compatible",
    "android",
    "google",
    "tab",
    "transformer",
    "lenovo",
    "micro",
    "edge",
    "safari",
    "opera",
    "chrome",
    "firefox",
    "msie",
    "chromium",
    "cpu os ",
    "cpu iphone os ",
    "windows nt ",
    "mac os x ",
    "linux",
    "bsd",
    "windows phone",
    "iphone",
    "pad",
    "blackberry",
    "nokia",
    "alcatel",
    "ucbrowser",
    "mobile",
    "ie",
    "mercury",
    "samsung",
    "browser",
    "wow64",
    "silk",
    "lunascape",
    "crios",
    "epiphany",
    "konqueror",
    "version",
    "rv:",
    "build",
    "bot",
    "like gecko",
    "applewebkit",
    "trident",
    "mozilla",
    "windows nt 4",
    "windows nt 5.0",
    "windows nt 5.1",
    "windows nt 5.2",
    "windows nt 6.0",
    "windows nt 6.1",
    "windows nt 6.2",
    "windows nt 6.3",
    "windows nt 10.0",
    "android?4.0",
    "android?4.1",
    "android?4.2",
    "android?4.3",
    "android?4.4",
    "android?2.3",
    "android?5",
];

/// `UserAgentParserImpl.FILTER_PREFIXES` from browscap-java 1.5.1.
const FILTER_PREFIXES: [&str; 2] = ["mozilla/5.0", "mozilla/4"];

const DATA: &[u8] = include_bytes!("../resources/browscap/browscap-6001008.tsv.z");

struct Capability {
    browser: &'static str,
    browser_type: &'static str,
    browser_major_version: &'static str,
    platform: &'static str,
    platform_version: &'static str,
    device_type: &'static str,
}

struct Rule {
    pattern: &'static str,
    prefix: Option<&'static str>,
    postfix: Option<&'static str>,
    suffixes: Box<[&'static str]>,
    requires: u128,
    capability: u32,
    size: u32,
    wildcard: bool,
}

struct Ruleset {
    rules: Vec<Rule>,
    capabilities: Vec<Capability>,
}

fn ruleset() -> &'static Ruleset {
    static RULESET: OnceLock<Ruleset> = OnceLock::new();
    RULESET.get_or_init(load_ruleset)
}

fn load_ruleset() -> Ruleset {
    let mut text = String::new();
    ZlibDecoder::new(DATA)
        .read_to_string(&mut text)
        .expect("bundled browscap ruleset is valid zlib text");
    let text: &'static str = Box::leak(text.into_boxed_str());
    let mut lines = text.lines();
    let capability_count: usize = lines
        .next()
        .expect("browscap ruleset header")
        .parse()
        .expect("browscap capability count");
    let mut capabilities = Vec::with_capacity(capability_count);
    for _ in 0..capability_count {
        let line = lines.next().expect("browscap capability line");
        let fields: Vec<&'static str> = line.split('\u{1f}').collect();
        capabilities.push(Capability {
            browser: fields[0],
            browser_type: fields[1],
            browser_major_version: fields[2],
            platform: fields[3],
            platform_version: fields[4],
            device_type: fields[5],
        });
    }
    let mut rules = Vec::with_capacity(446_408);
    for line in lines {
        let mut fields = line.split('\u{1f}');
        let capability: u32 = fields
            .next()
            .expect("browscap rule capability")
            .parse()
            .expect("browscap rule capability id");
        let requires = u128::from_str_radix(fields.next().expect("browscap rule mask"), 16)
            .expect("browscap rule mask");
        let pattern = fields.next().expect("browscap rule pattern");
        let (prefix, postfix, suffixes, wildcard) = split_pattern(pattern);
        rules.push(Rule {
            pattern,
            prefix,
            postfix,
            suffixes,
            requires,
            capability,
            size: pattern.len() as u32,
            wildcard,
        });
    }
    rules.sort_by(|left, right| {
        right
            .size
            .cmp(&left.size)
            .then_with(|| left.pattern.cmp(right.pattern))
    });
    Ruleset {
        rules,
        capabilities,
    }
}

fn split_pattern(
    pattern: &'static str,
) -> (
    Option<&'static str>,
    Option<&'static str>,
    Box<[&'static str]>,
    bool,
) {
    let segments: Vec<&'static str> = pattern.split('*').collect();
    if segments.len() == 1 {
        return (Some(segments[0]), None, Box::new([]), false);
    }
    let prefix = if segments[0].is_empty() {
        None
    } else {
        Some(segments[0])
    };
    let last = segments[segments.len() - 1];
    let postfix = if last.is_empty() { None } else { Some(last) };
    let suffixes: Box<[&'static str]> = segments[1..segments.len() - 1]
        .iter()
        .copied()
        .filter(|part| !part.is_empty())
        .collect();
    (prefix, postfix, suffixes, true)
}

fn unknown_agent() -> UserAgent {
    UserAgent {
        device_type: Some(UNKNOWN.to_string()),
        platform: Some(UNKNOWN.to_string()),
        platform_version: Some(UNKNOWN.to_string()),
        browser: Some(UNKNOWN.to_string()),
        browser_type: Some(UNKNOWN.to_string()),
        browser_major_version: Some(UNKNOWN.to_string()),
    }
}

/// Parses a request `User-Agent` header the same way Java's browscap parser does.
pub fn parse(header: Option<&str>) -> UserAgent {
    let Some(header) = header else {
        return unknown_agent();
    };
    if header.is_empty() {
        return unknown_agent();
    }
    let ruleset = ruleset();
    let value = header.to_lowercase();
    let present = present_literals(&value);
    for rule in &ruleset.rules {
        if rule.requires & !present != 0 {
            continue;
        }
        if rule.matches(&value) {
            let capability = &ruleset.capabilities[rule.capability as usize];
            return UserAgent {
                device_type: Some(capability.device_type.to_string()),
                platform: Some(capability.platform.to_string()),
                platform_version: Some(capability.platform_version.to_string()),
                browser: Some(capability.browser.to_string()),
                browser_type: Some(capability.browser_type.to_string()),
                browser_major_version: Some(capability.browser_major_version.to_string()),
            };
        }
    }
    unknown_agent()
}

fn present_literals(value: &str) -> u128 {
    let bytes = value.as_bytes();
    let mut mask = 0u128;
    for (index, literal) in COMMON.iter().enumerate() {
        if literal_contains(bytes, literal.as_bytes()) {
            mask |= 1 << index;
        }
    }
    for (offset, prefix) in FILTER_PREFIXES.iter().enumerate() {
        if value.starts_with(prefix) {
            mask |= 1 << (COMMON.len() + offset);
        }
    }
    mask
}

fn literal_contains(haystack: &[u8], literal: &[u8]) -> bool {
    first_index(haystack, literal, 0).is_some()
}

fn first_index(haystack: &[u8], literal: &[u8], from: isize) -> Option<isize> {
    let start = usize::try_from(from).unwrap_or(0);
    let max = haystack.len().checked_sub(literal.len())?;
    if start > max {
        return None;
    }
    (start..=max)
        .find(|&index| literal_matches_at(haystack, index, literal))
        .map(|index| index as isize)
}

fn literal_matches_at(haystack: &[u8], at: usize, literal: &[u8]) -> bool {
    if at > haystack.len() || literal.len() > haystack.len() - at {
        return false;
    }
    haystack[at..at + literal.len()]
        .iter()
        .zip(literal)
        .all(|(value, expected)| *expected == b'?' || expected == value)
}

impl Rule {
    fn matches(&self, value: &str) -> bool {
        let bytes = value.as_bytes();
        let start: isize;
        if let Some(prefix) = self.prefix {
            let literal = prefix.as_bytes();
            if !literal_matches_at(bytes, 0, literal) {
                return false;
            }
            start = literal.len() as isize;
        } else {
            start = 0;
        }
        let end: isize;
        if let Some(postfix) = self.postfix {
            let literal = postfix.as_bytes();
            let Some(at) = bytes.len().checked_sub(literal.len()) else {
                return false;
            };
            if !literal_matches_at(bytes, at, literal) {
                return false;
            }
            end = bytes.len() as isize - 1 - literal.len() as isize;
        } else {
            end = bytes.len() as isize - 1;
        }
        if !self.wildcard {
            return start == end + 1;
        }
        if self.suffixes.is_empty() {
            return start <= end + 1;
        }
        let mut from = start;
        for suffix in &self.suffixes {
            let literal = suffix.as_bytes();
            let Some(index) = first_index(bytes, literal, from) else {
                return false;
            };
            from = index + literal.len() as isize;
            if from > end + 1 {
                return false;
            }
        }
        true
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn assert_agent(
        header: &str,
        browser: &str,
        browser_type: &str,
        browser_major_version: &str,
        device_type: &str,
        platform: &str,
        platform_version: &str,
    ) {
        let agent = parse(Some(header));
        assert_eq!(
            agent.browser.as_deref(),
            Some(browser),
            "browser for {header}"
        );
        assert_eq!(
            agent.browser_type.as_deref(),
            Some(browser_type),
            "browserType for {header}"
        );
        assert_eq!(
            agent.browser_major_version.as_deref(),
            Some(browser_major_version),
            "browserMajorVersion for {header}"
        );
        assert_eq!(
            agent.device_type.as_deref(),
            Some(device_type),
            "deviceType for {header}"
        );
        assert_eq!(
            agent.platform.as_deref(),
            Some(platform),
            "platform for {header}"
        );
        assert_eq!(
            agent.platform_version.as_deref(),
            Some(platform_version),
            "platformVersion for {header}"
        );
    }

    #[test]
    fn missing_and_empty_headers_use_all_unknown_capabilities() {
        for agent in [parse(None), parse(Some(""))] {
            assert_eq!(agent.browser.as_deref(), Some("Unknown"));
            assert_eq!(agent.browser_type.as_deref(), Some("Unknown"));
            assert_eq!(agent.browser_major_version.as_deref(), Some("Unknown"));
            assert_eq!(agent.device_type.as_deref(), Some("Unknown"));
            assert_eq!(agent.platform.as_deref(), Some("Unknown"));
            assert_eq!(agent.platform_version.as_deref(), Some("Unknown"));
        }
    }

    #[test]
    fn unknown_agents_match_the_wildcard_rule() {
        assert_agent(
            "node",
            "Default Browser",
            "Default Browser",
            "Unknown",
            "Unknown",
            "Unknown",
            "Unknown",
        );
    }

    #[test]
    fn parses_real_browsers_like_the_java_browscap_parser() {
        let cases: &[(&str, &str, &str, &str, &str, &str, &str)] = &[
            (
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
                "Chrome",
                "Browser",
                "120",
                "Desktop",
                "Win10",
                "10.0",
            ),
            (
                "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
                "Chrome",
                "Browser",
                "120",
                "Desktop",
                "macOS",
                "10.15",
            ),
            (
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:121.0) Gecko/20100101 Firefox/121.0",
                "Firefox",
                "Browser",
                "121",
                "Desktop",
                "Win10",
                "10.0",
            ),
            (
                "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.1 Safari/605.1.15",
                "Safari",
                "Browser",
                "0",
                "Desktop",
                "macOS",
                "10.15",
            ),
            (
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36 Edg/120.0.0.0",
                "Edge",
                "Browser",
                "120",
                "Desktop",
                "Win10",
                "10.0",
            ),
            (
                "Mozilla/5.0 (iPhone; CPU iPhone OS 17_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.1 Mobile/15E148 Safari/604.1",
                "Safari",
                "Browser",
                "0",
                "Mobile Phone",
                "iOS",
                "Unknown",
            ),
            (
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36",
                "Chrome",
                "Browser",
                "120",
                "Mobile Phone",
                "Android",
                "Unknown",
            ),
            (
                "Mozilla/5.0 (Linux; Android 13; SAMSUNG SM-S918B) AppleWebKit/537.36 (KHTML, like Gecko) SamsungBrowser/23.0 Chrome/115.0.0.0 Mobile Safari/537.36",
                "Samsung Browser",
                "Browser",
                "0",
                "Mobile Phone",
                "Android",
                "13.0",
            ),
            (
                "Mozilla/5.0 (X11; CrOS x86_64 14541.0.0) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
                "Chrome",
                "Browser",
                "120",
                "Desktop",
                "ChromeOS",
                "Unknown",
            ),
            (
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36 OPR/106.0.0.0",
                "Opera",
                "Browser",
                "106",
                "Desktop",
                "Win10",
                "10.0",
            ),
            (
                "Mozilla/5.0 (iPad; CPU OS 17_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.1 Mobile/15E148 Safari/604.1",
                "Safari",
                "Browser",
                "0",
                "Tablet",
                "iOS",
                "Unknown",
            ),
            (
                "Mozilla/5.0 (X11; Ubuntu; Linux x86_64; rv:121.0) Gecko/20100101 Firefox/121.0",
                "Firefox",
                "Browser",
                "121",
                "Desktop",
                "Ubuntu",
                "Unknown",
            ),
            (
                "Mozilla/5.0 (Windows NT 10.0; WOW64; Trident/7.0; rv:11.0) like Gecko",
                "IE",
                "Browser",
                "11",
                "Desktop",
                "Win10",
                "10.0",
            ),
        ];
        for (header, browser, browser_type, major, device, platform, platform_version) in cases {
            assert_agent(
                header,
                browser,
                browser_type,
                major,
                device,
                platform,
                platform_version,
            );
        }
    }
}
