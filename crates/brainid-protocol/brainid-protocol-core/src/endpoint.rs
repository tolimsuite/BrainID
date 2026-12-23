use std::collections::BTreeMap;

use http::Method;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct EndpointMatcher {
    pattern: String,
    segments: Vec<PathSegment>,
    methods: Vec<Method>,
    access: bool,
}

#[derive(Debug, Clone, PartialEq, Eq)]
enum PathSegment {
    Literal(String),
    Variable(String),
    Rest,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct EndpointMatch {
    pub index: usize,
    pub access: bool,
    pub variables: BTreeMap<String, String>,
}

impl EndpointMatch {
    pub fn variable(&self, name: &str) -> Option<&str> {
        self.variables.get(name).map(String::as_str)
    }
}

impl EndpointMatcher {
    pub fn new(
        pattern: impl Into<String>,
        methods: impl IntoIterator<Item = Method>,
        access: bool,
    ) -> Self {
        let pattern = pattern.into();
        let segments = parse_pattern(&pattern);
        Self {
            pattern,
            segments,
            methods: methods.into_iter().collect(),
            access,
        }
    }

    pub fn get(pattern: impl Into<String>, access: bool) -> Self {
        Self::new(pattern, [Method::GET], access)
    }

    pub fn post(pattern: impl Into<String>, access: bool) -> Self {
        Self::new(pattern, [Method::POST], access)
    }

    pub fn get_post(pattern: impl Into<String>, access: bool) -> Self {
        Self::new(pattern, [Method::GET, Method::POST], access)
    }

    pub fn pattern(&self) -> &str {
        &self.pattern
    }

    pub fn access(&self) -> bool {
        self.access
    }

    pub fn methods(&self) -> &[Method] {
        &self.methods
    }

    pub fn matches(&self, method: &Method, path: &str) -> Option<BTreeMap<String, String>> {
        if !self.methods.iter().any(|allowed| allowed == method) {
            return None;
        }
        let path = path.split('?').next().unwrap_or(path);
        let actual = path_segments(path);
        let has_rest = matches!(self.segments.last(), Some(PathSegment::Rest));
        let fixed_len = if has_rest {
            self.segments.len() - 1
        } else {
            self.segments.len()
        };
        if has_rest {
            if actual.len() < fixed_len {
                return None;
            }
        } else if actual.len() != fixed_len {
            return None;
        }
        let mut variables = BTreeMap::new();
        for (index, segment) in self.segments.iter().enumerate() {
            match segment {
                PathSegment::Literal(literal) => {
                    if actual.get(index).copied() != Some(literal.as_str()) {
                        return None;
                    }
                }
                PathSegment::Variable(name) => {
                    let value = decode_path_variable(actual.get(index).copied()?);
                    variables.insert(name.clone(), value);
                }
                PathSegment::Rest => break,
            }
        }
        Some(variables)
    }
}

pub fn match_endpoint(
    matchers: &[EndpointMatcher],
    method: &Method,
    path: &str,
) -> Option<EndpointMatch> {
    let mut matched = None;
    for (index, matcher) in matchers.iter().enumerate() {
        if let Some(variables) = matcher.matches(method, path) {
            matched = Some(EndpointMatch {
                index,
                access: matcher.access,
                variables,
            });
        }
    }
    matched
}

fn parse_pattern(pattern: &str) -> Vec<PathSegment> {
    let segments = path_segments(pattern);
    let last_index = segments.len().saturating_sub(1);
    segments
        .iter()
        .enumerate()
        .map(|(index, segment)| {
            if *segment == "**" && index == last_index {
                PathSegment::Rest
            } else if let Some(name) = variable_name(segment) {
                PathSegment::Variable(name.to_string())
            } else {
                PathSegment::Literal((*segment).to_string())
            }
        })
        .collect()
}

fn variable_name(segment: &str) -> Option<&str> {
    segment
        .strip_prefix('{')
        .and_then(|inner| inner.strip_suffix('}'))
        .filter(|inner| !inner.is_empty())
}

fn path_segments(path: &str) -> Vec<&str> {
    let stripped = path.strip_prefix('/').unwrap_or(path);
    if stripped.is_empty() {
        Vec::new()
    } else {
        stripped.split('/').collect()
    }
}

fn decode_path_variable(value: &str) -> String {
    urlencoding::decode(value)
        .map(|decoded| decoded.into_owned())
        .unwrap_or_else(|_| value.to_string())
}

#[cfg(test)]
mod tests {
    use brainid_communal::constant::protocol_constants::APP_CODE;
    use brainid_communal::constant::protocol_constants::cas_endpoint_constants::CAS_LOGIN_PATH;

    use super::*;

    const CAS_LOGIN_PATTERN: &str = "/apis/brainid.tolim.cn/v1/authorize/cas/{appCode}/login";

    #[test]
    fn matches_path_and_extracts_variables() {
        assert_eq!(CAS_LOGIN_PATH, CAS_LOGIN_PATTERN);
        let matcher = EndpointMatcher::get_post(CAS_LOGIN_PATTERN, true);
        let variables = matcher
            .matches(
                &Method::GET,
                "/apis/brainid.tolim.cn/v1/authorize/cas/app-code/login",
            )
            .unwrap();
        assert_eq!(
            variables.get(APP_CODE).map(String::as_str),
            Some("app-code")
        );
        assert!(
            matcher
                .matches(
                    &Method::GET,
                    "/apis/brainid.tolim.cn/v1/authorize/cas/app-code/login",
                )
                .is_some()
        );
        assert!(matcher.matches(&Method::PUT, CAS_LOGIN_PATTERN).is_none());
        assert!(
            matcher
                .matches(
                    &Method::GET,
                    "/apis/brainid.tolim.cn/v1/authorize/cas/other/logout"
                )
                .is_none()
        );
    }

    #[test]
    fn decodes_variable_segments_and_ignores_query() {
        let matcher = EndpointMatcher::get(CAS_LOGIN_PATTERN, true);
        let variables = matcher
            .matches(
                &Method::GET,
                "/apis/brainid.tolim.cn/v1/authorize/cas/app%20code/login?x=1",
            )
            .unwrap();
        assert_eq!(
            variables.get(APP_CODE).map(String::as_str),
            Some("app code")
        );
    }

    #[test]
    fn matches_rest_suffix_with_and_without_trailing_segments() {
        let matcher = EndpointMatcher::get(
            "/apis/brainid.tolim.cn/v1/authorize/cas/{appCode}/**",
            false,
        );
        let base = "/apis/brainid.tolim.cn/v1/authorize/cas/app-code";
        assert!(matcher.matches(&Method::GET, base).is_some());
        assert!(
            matcher
                .matches(&Method::GET, &format!("{base}/p3/serviceValidate"))
                .is_some()
        );
        assert!(
            matcher
                .matches(&Method::GET, &format!("{base}/p3/serviceValidate/"))
                .is_some()
        );
        let strict = EndpointMatcher::get(CAS_LOGIN_PATTERN, true);
        assert!(
            strict
                .matches(
                    &Method::GET,
                    "/apis/brainid.tolim.cn/v1/authorize/cas/app-code/login/"
                )
                .is_none()
        );
    }

    #[test]
    fn last_matching_endpoint_controls_access_and_variables() {
        let matchers = vec![
            EndpointMatcher::get_post(
                "/apis/brainid.tolim.cn/v1/authorize/cas/{appCode}/**",
                false,
            ),
            EndpointMatcher::get_post(CAS_LOGIN_PATTERN, true),
        ];
        let path = "/apis/brainid.tolim.cn/v1/authorize/cas/app-code/login";
        let matched = match_endpoint(&matchers, &Method::POST, path).unwrap();
        assert_eq!(matched.index, 1);
        assert!(matched.access);
        assert_eq!(matched.variable(APP_CODE), Some("app-code"));
        assert!(match_endpoint(&matchers, &Method::DELETE, path).is_none());
    }
}
