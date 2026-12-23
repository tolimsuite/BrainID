use crate::error::{JwtError, JwtErrorParseError, SERVER_ERROR};

const LOGIN_REDIRECT_TEMPLATE: &str = include_str!("template/jwt_redirect.html");

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct JwtFailureResponse {
    pub status: u16,
    pub content_type: Option<&'static str>,
    pub body: String,
}

pub fn failure_response(
    error: &JwtError,
    html_request: bool,
) -> Result<JwtFailureResponse, JwtErrorParseError> {
    if html_request {
        return Ok(JwtFailureResponse {
            status: 400,
            content_type: None,
            body: error.to_string(),
        });
    }
    let status = if error.error_code() == SERVER_ERROR {
        500
    } else {
        400
    };
    Ok(JwtFailureResponse {
        status,
        content_type: Some("application/json"),
        body: error.to_json()?,
    })
}

pub fn escape_html(value: &str) -> String {
    let mut output = String::with_capacity(value.len());
    for character in value.chars() {
        match character {
            '&' => output.push_str("&amp;"),
            '<' => output.push_str("&lt;"),
            '>' => output.push_str("&gt;"),
            '"' => output.push_str("&quot;"),
            '\'' => output.push_str("&#39;"),
            _ => output.push(character),
        }
    }
    output
}

pub fn render_login_redirect_page(
    url: &str,
    binding_type_method: &str,
    id_token: &str,
    target_url: Option<&str>,
    nonce: &str,
) -> String {
    let target_url_input = target_url
        .map(|target_url| {
            format!(
                "            <input type=\"hidden\" name=\"target_url\" value=\"{}\"/>\n",
                escape_html(target_url)
            )
        })
        .unwrap_or_default();
    LOGIN_REDIRECT_TEMPLATE
        .replace("{{url}}", &escape_html(url))
        .replace("{{binding_type}}", &escape_html(binding_type_method))
        .replace("{{id_token}}", &escape_html(id_token))
        .replace("{{target_url_input}}", &target_url_input)
        .replace("{{nonce}}", &escape_html(nonce))
}
