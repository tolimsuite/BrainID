const POST_REDIRECT_TEMPLATE: &str = include_str!("template/saml_post_redirect.html");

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

pub fn render_post_redirect_page(
    acs_url: &str,
    saml_response_base64: &str,
    relay_state: Option<&str>,
    nonce: &str,
) -> String {
    let relay_state_input = relay_state
        .filter(|value| !value.is_empty())
        .map(|value| {
            format!(
                "        <input type=\"hidden\" name=\"RelayState\" value=\"{}\"/>\n",
                escape_html(value)
            )
        })
        .unwrap_or_default();
    POST_REDIRECT_TEMPLATE
        .replace("{{acsUrl}}", &escape_html(acs_url))
        .replace("{{samlResponse}}", &escape_html(saml_response_base64))
        .replace("{{relayStateInput}}", &relay_state_input)
        .replace("{{nonce}}", &escape_html(nonce))
}
