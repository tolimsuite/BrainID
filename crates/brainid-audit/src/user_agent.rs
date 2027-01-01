use std::io::Read;
use std::sync::OnceLock;

use flate2::read::ZlibDecoder;

use crate::entity::UserAgent;

const UNKNOWN: &str = "Unknown";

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

const FILTER_PREFIXES: [&str; 2] = ["mozilla/5.0", "mozilla/4"];

const DATA: &[u8] = include_bytes!("../assets/browscap/browscap-6001008.tsv.z");

#[cfg(test)]
const EXPECTED_CAPABILITIES: usize = 85_582;
const EXPECTED_RULES: usize = 446_408;

/// Byte span into the owned decompressed ruleset text.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
struct Span {
    start: u32,
    len: u32,
}

impl Span {
    const fn empty() -> Self {
        Self { start: 0, len: 0 }
    }

    const fn new(start: u32, len: u32) -> Self {
        Self { start, len }
    }

    const fn is_empty(self) -> bool {
        self.len == 0
    }

    fn get(self, text: &str) -> &str {
        let start = self.start as usize;
        let end = start.saturating_add(self.len as usize);
        text.get(start..end).unwrap_or("")
    }
}

struct Capability {
    browser: Span,
    browser_type: Span,
    browser_major_version: Span,
    platform: Span,
    platform_version: Span,
    device_type: Span,
}

/// A browscap rule stored as spans into [`Ruleset::text`] and the shared suffix
/// table. This keeps the decompressed TSV owned by the `OnceLock` instead of
/// leaking it with `Box::leak`, and avoids hundreds of thousands of small
/// `Box<[&str]>` allocations.
struct Rule {
    pattern: Span,
    prefix: Span,
    postfix: Span,
    suffixes_start: u32,
    suffixes_count: u32,
    requires: u128,
    capability: u32,
    size: u32,
    wildcard: bool,
}

struct Ruleset {
    text: Box<str>,
    rules: Vec<Rule>,
    capabilities: Vec<Capability>,
    suffixes: Vec<Span>,
}

fn ruleset() -> &'static Ruleset {
    static RULESET: OnceLock<Ruleset> = OnceLock::new();
    RULESET.get_or_init(load_ruleset)
}

fn load_ruleset() -> Ruleset {
    let mut raw_text = String::new();
    ZlibDecoder::new(DATA)
        .read_to_string(&mut raw_text)
        .expect("bundled browscap ruleset is valid zlib text");
    let text: Box<str> = raw_text.into_boxed_str();
    let mut lines = text.split_inclusive('\n');
    let mut offset = 0usize;

    let header_line = lines.next().expect("browscap ruleset header");
    let capability_count: usize = strip_line_ending(header_line)
        .parse()
        .expect("browscap capability count");
    offset += header_line.len();

    let mut capabilities = Vec::with_capacity(capability_count);
    for _ in 0..capability_count {
        let raw_line = lines.next().expect("browscap capability line");
        let line_start = offset;
        offset += raw_line.len();
        let line = strip_line_ending(raw_line);
        let mut spans = [Span::empty(); 6];
        let mut cursor = 0usize;
        let mut fields = line.split('\u{1f}');
        for span in &mut spans {
            let Some(field) = fields.next() else {
                break;
            };
            *span = Span::new((line_start + cursor) as u32, field.len() as u32);
            cursor += field.len() + 1;
        }
        capabilities.push(Capability {
            browser: spans[0],
            browser_type: spans[1],
            browser_major_version: spans[2],
            platform: spans[3],
            platform_version: spans[4],
            device_type: spans[5],
        });
    }

    let mut rules = Vec::with_capacity(EXPECTED_RULES);
    let mut suffixes: Vec<Span> = Vec::new();
    for raw_line in lines {
        let line_start = offset;
        offset += raw_line.len();
        let line = strip_line_ending(raw_line);
        if line.is_empty() {
            continue;
        }
        let first_separator = line.find('\u{1f}').expect("browscap rule capability");
        let capability: u32 = line[..first_separator]
            .parse()
            .expect("browscap rule capability id");
        let rest = &line[first_separator + 1..];
        let second_separator = rest.find('\u{1f}').expect("browscap rule mask");
        let requires =
            u128::from_str_radix(&rest[..second_separator], 16).expect("browscap rule mask");
        let pattern_start = first_separator + 1 + second_separator + 1;
        let pattern = &line[pattern_start..];
        let (prefix, postfix, wildcard, suffix_count) =
            split_pattern(pattern, (line_start + pattern_start) as u32, &mut suffixes);
        rules.push(Rule {
            pattern: Span::new((line_start + pattern_start) as u32, pattern.len() as u32),
            prefix,
            postfix,
            suffixes_start: (suffixes.len() - suffix_count as usize) as u32,
            suffixes_count: suffix_count,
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
            .then_with(|| left.pattern.get(&text).cmp(right.pattern.get(&text)))
    });
    Ruleset {
        text,
        rules,
        capabilities,
        suffixes,
    }
}

fn strip_line_ending(line: &str) -> &str {
    let line = line.strip_suffix('\n').unwrap_or(line);
    line.strip_suffix('\r').unwrap_or(line)
}

fn split_pattern(pattern: &str, base: u32, suffixes: &mut Vec<Span>) -> (Span, Span, bool, u32) {
    let mut stars = pattern
        .match_indices('*')
        .map(|(index, _)| index)
        .peekable();
    let Some(first_star) = stars.next() else {
        return (
            Span::new(base, pattern.len() as u32),
            Span::empty(),
            false,
            0,
        );
    };
    let prefix = if first_star == 0 {
        Span::empty()
    } else {
        Span::new(base, first_star as u32)
    };
    let mut previous_star = first_star;
    let mut suffix_count = 0u32;
    let last_segment_start = loop {
        if let Some(next_star) = stars.next() {
            let segment_start = previous_star + 1;
            let segment_len = next_star - segment_start;
            if segment_len > 0 {
                suffixes.push(Span::new(base + segment_start as u32, segment_len as u32));
                suffix_count += 1;
            }
            previous_star = next_star;
        } else {
            break previous_star + 1;
        }
    };
    let postfix = if last_segment_start >= pattern.len() {
        Span::empty()
    } else {
        Span::new(
            base + last_segment_start as u32,
            (pattern.len() - last_segment_start) as u32,
        )
    };
    (prefix, postfix, true, suffix_count)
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
        if rule.matches(&ruleset.text, &ruleset.suffixes, &value) {
            let capability = &ruleset.capabilities[rule.capability as usize];
            return UserAgent {
                device_type: Some(capability.device_type.get(&ruleset.text).to_string()),
                platform: Some(capability.platform.get(&ruleset.text).to_string()),
                platform_version: Some(capability.platform_version.get(&ruleset.text).to_string()),
                browser: Some(capability.browser.get(&ruleset.text).to_string()),
                browser_type: Some(capability.browser_type.get(&ruleset.text).to_string()),
                browser_major_version: Some(
                    capability
                        .browser_major_version
                        .get(&ruleset.text)
                        .to_string(),
                ),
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
    fn matches(&self, text: &str, suffixes: &[Span], value: &str) -> bool {
        let bytes = value.as_bytes();
        let start: isize = if !self.prefix.is_empty() {
            let literal = self.prefix.get(text).as_bytes();
            if !literal_matches_at(bytes, 0, literal) {
                return false;
            }
            literal.len() as isize
        } else {
            0
        };
        let end: isize = if !self.postfix.is_empty() {
            let literal = self.postfix.get(text).as_bytes();
            let Some(at) = bytes.len().checked_sub(literal.len()) else {
                return false;
            };
            if !literal_matches_at(bytes, at, literal) {
                return false;
            }
            bytes.len() as isize - 1 - literal.len() as isize
        } else {
            bytes.len() as isize - 1
        };
        if !self.wildcard {
            return start == end + 1;
        }
        if self.suffixes_count == 0 {
            return start <= end + 1;
        }
        let mut from = start;
        let suffix_start = self.suffixes_start as usize;
        let suffix_end = suffix_start.saturating_add(self.suffixes_count as usize);
        for suffix in &suffixes[suffix_start..suffix_end] {
            let literal = suffix.get(text).as_bytes();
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
    fn ruleset_is_owned_compact_and_keeps_the_expected_shape() {
        let ruleset = ruleset();
        assert_eq!(ruleset.capabilities.len(), EXPECTED_CAPABILITIES);
        assert_eq!(ruleset.rules.len(), EXPECTED_RULES);
        assert!(ruleset.text.len() < 64 * 1024 * 1024);
        assert!(
            std::mem::size_of::<Rule>() <= 64,
            "Rule grew to {} bytes",
            std::mem::size_of::<Rule>()
        );
        let estimated_bytes = ruleset.text.len()
            + ruleset.rules.len() * std::mem::size_of::<Rule>()
            + ruleset.capabilities.len() * std::mem::size_of::<Capability>()
            + ruleset.suffixes.len() * std::mem::size_of::<Span>();
        assert!(
            estimated_bytes < 120 * 1024 * 1024,
            "ruleset memory budget exceeded: {estimated_bytes} bytes"
        );
        for rule in ruleset.rules.iter().take(64) {
            let pattern = rule.pattern.get(&ruleset.text);
            assert!(!pattern.is_empty());
            assert_eq!(pattern.len(), rule.size as usize);
            let suffix_start = rule.suffixes_start as usize;
            for span in &ruleset.suffixes[suffix_start..suffix_start + rule.suffixes_count as usize]
            {
                assert!(!span.get(&ruleset.text).is_empty());
            }
        }
    }

    #[test]
    fn parses_real_browsers_like_the_legacy_browscap_parser() {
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
