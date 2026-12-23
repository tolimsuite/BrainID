pub fn integrate(basic_url: &str, parameters: &[(&str, &str)]) -> String {
    let mut url = String::with_capacity(basic_url.len() + 1);
    url.push_str(basic_url);
    url.push('?');
    for (key, value) in parameters {
        url.push('&');
        url.push_str(key);
        url.push('=');
        url.push_str(value);
    }
    if let Some(index) = url.find("?&") {
        url.remove(index + 1);
    } else {
        url.remove(0);
    }
    url
}

pub fn format(url: &str) -> String {
    let bytes = url.as_bytes();
    let mut result = String::with_capacity(url.len());
    let mut index = 0;
    while index < bytes.len() {
        if bytes[index] != b'/' {
            let start = index;
            while index < bytes.len() && bytes[index] != b'/' {
                index += 1;
            }
            result.push_str(&url[start..index]);
            continue;
        }
        let start = index;
        while index < bytes.len() && bytes[index] == b'/' {
            index += 1;
        }
        let preceding = &url[..start];
        if preceding.ends_with("http:") || preceding.ends_with("https:") {
            result.push_str(&url[start..index]);
        } else {
            result.push('/');
        }
    }
    result
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn formats_repeated_slashes_but_keeps_scheme_separator() {
        assert_eq!(
            format("https://example.com//apps///login"),
            "https://example.com/apps/login"
        );
        assert_eq!(format("http:///example.com"), "http:///example.com");
        assert_eq!(format("https://example.com"), "https://example.com");
    }

    #[test]
    fn integrates_parameters() {
        assert_eq!(
            integrate("https://example.com/apps", &[("a", "1"), ("b", "2")]),
            "https://example.com/apps?a=1&b=2"
        );
    }
}
