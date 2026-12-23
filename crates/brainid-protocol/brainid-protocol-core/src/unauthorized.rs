use brainid_support::result::ApiRestResult;

#[derive(Debug, Clone, PartialEq)]
pub enum UnauthorizedResponse {
    Redirect {
        location: String,
    },
    Json {
        status: u16,
        body: ApiRestResult<()>,
    },
}

pub fn is_html_request(accept: Option<&str>) -> bool {
    let Some(accept) = accept else {
        return false;
    };
    if accept.trim().is_empty() {
        return false;
    }
    let mut selected: Option<(f32, &str, &str)> = None;
    for range in accept.split(',') {
        let range = range.trim();
        if range.is_empty() {
            return false;
        }
        let mut parameters = range.split(';');
        let Some((media_type, subtype)) = parameters.next().unwrap_or("").trim().split_once('/')
        else {
            return false;
        };
        let media_type = media_type.trim();
        let subtype = subtype.trim();
        if media_type.is_empty() || subtype.is_empty() || subtype.contains('/') {
            return false;
        }
        let mut quality = 1.0_f32;
        for parameter in parameters {
            let parameter = parameter.trim();
            if parameter.is_empty() {
                continue;
            }
            let Some((name, value)) = parameter.split_once('=') else {
                return false;
            };
            if name.trim().eq_ignore_ascii_case("q") {
                let value = value.trim().trim_matches('"');
                let Ok(parsed) = value.parse::<f32>() else {
                    return false;
                };
                if !parsed.is_finite() || !(0.0..=1.0).contains(&parsed) {
                    return false;
                }
                quality = parsed;
            }
        }
        if media_type.contains('*') || subtype.contains('*') {
            continue;
        }
        let is_first = selected.is_none();
        let is_better = selected.is_some_and(|(selected_quality, _, _)| quality > selected_quality);
        if is_first || is_better {
            selected = Some((quality, media_type, subtype));
        }
    }
    matches!(
        selected,
        Some((_, media_type, subtype))
            if media_type.eq_ignore_ascii_case("text")
                && subtype.eq_ignore_ascii_case("html")
    )
}

pub fn unauthorized_response(
    accept: Option<&str>,
    message: Option<&str>,
    uc_login_url: &str,
) -> UnauthorizedResponse {
    if is_html_request(accept) {
        return UnauthorizedResponse::Redirect {
            location: uc_login_url.to_string(),
        };
    }
    let body = ApiRestResult::err_message(message.unwrap_or("Unauthorized"), "401");
    UnauthorizedResponse::Json { status: 401, body }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn writes_json_response_for_api_request() {
        let response =
            unauthorized_response(Some("application/json"), Some("auth required"), "/login");
        let UnauthorizedResponse::Json { status, body } = response else {
            panic!("expected json response");
        };
        assert_eq!(status, 401);
        let value = serde_json::to_value(body).unwrap();
        assert_eq!(value["status"], "401");
        assert_eq!(value["message"], "auth required");
        assert_eq!(value["success"], false);
        assert_eq!(value["status"].as_str(), Some("401"));
    }

    #[test]
    fn redirects_browser_requests_to_login() {
        let response = unauthorized_response(
            Some("text/html,application/xhtml+xml;q=0.9,*/*;q=0.8"),
            None,
            "https://uc.example.com/login",
        );
        assert_eq!(
            response,
            UnauthorizedResponse::Redirect {
                location: "https://uc.example.com/login".to_string(),
            }
        );
    }

    #[test]
    fn select_media_type_follows_highest_quality_concrete_type() {
        assert!(is_html_request(Some("text/html")));
        assert!(is_html_request(Some(
            "text/html;q=0.8,application/json;q=0.5"
        )));
        assert!(!is_html_request(Some(
            "text/html;q=0.5,application/json;q=0.8"
        )));
        assert!(is_html_request(Some("text/html,application/xhtml+xml")));
        assert!(!is_html_request(Some("application/xhtml+xml,text/html")));
        assert!(!is_html_request(Some("*/*")));
        assert!(!is_html_request(Some("application/json")));
        assert!(!is_html_request(Some("")));
        assert!(!is_html_request(None));
        assert!(!is_html_request(Some("not-a-media-type")));
        assert!(!is_html_request(Some("text/html;q=2")));
    }

    #[test]
    fn missing_message_uses_http_reason_phrase() {
        let response = unauthorized_response(None, None, "/login");
        let UnauthorizedResponse::Json { body, .. } = response else {
            panic!("expected json response");
        };
        assert_eq!(body.message, "Unauthorized");
    }
}
