use serde::Serialize;
use serde::de::DeserializeOwned;
use urlencoding::encode;

pub const JSON_MEDIA_TYPE: &str = "application/json";

pub fn read_json<T: DeserializeOwned>(body: &[u8]) -> Result<T, serde_json::Error> {
    serde_json::from_slice(body)
}

pub fn write_json<T: Serialize + ?Sized>(value: &T) -> Result<Vec<u8>, serde_json::Error> {
    serde_json::to_vec(value)
}

pub fn supports_json_media_type(media_type: Option<&str>) -> bool {
    let Some(media_type) = media_type else {
        return false;
    };
    let essence = media_type.split(';').next().unwrap_or("").trim();
    if essence.eq_ignore_ascii_case(JSON_MEDIA_TYPE) {
        return true;
    }
    essence.split_once('/').is_some_and(|(kind, subtype)| {
        kind.eq_ignore_ascii_case("application") && subtype.to_ascii_lowercase().ends_with("+json")
    })
}

pub fn append_query_parameter(url: &str, name: &str, value: &str) -> String {
    let (base, fragment) = match url.split_once('#') {
        Some((base, fragment)) => (base, Some(fragment)),
        None => (url, None),
    };
    let separator = if !base.contains('?') {
        "?"
    } else if base.ends_with('?') || base.ends_with('&') {
        ""
    } else {
        "&"
    };
    let mut result = format!("{base}{separator}{name}={}", encode(value));
    if let Some(fragment) = fragment {
        result.push('#');
        result.push_str(fragment);
    }
    result
}

#[cfg(test)]
mod tests {
    use std::collections::BTreeMap;

    use super::*;

    #[test]
    fn reads_and_writes_json_with_generic_maps() {
        let mut values = BTreeMap::new();
        values.insert("status", "ok");
        let bytes = write_json(&values).unwrap();
        let decoded: BTreeMap<String, String> = read_json(&bytes).unwrap();
        assert_eq!(decoded.get("status").map(String::as_str), Some("ok"));
        assert_eq!(JSON_MEDIA_TYPE, "application/json");
    }

    #[test]
    fn accepts_json_and_json_suffix_media_types() {
        assert!(supports_json_media_type(Some("application/json")));
        assert!(supports_json_media_type(Some(
            "application/json;charset=UTF-8"
        )));
        assert!(supports_json_media_type(Some("application/vnd.api+json")));
        assert!(!supports_json_media_type(Some("text/json")));
        assert!(!supports_json_media_type(Some("application/xml")));
        assert!(!supports_json_media_type(None));
    }

    #[test]
    fn appends_encoded_query_parameters_before_fragments() {
        assert_eq!(
            append_query_parameter("https://app.example.com/cas", "ticket", "ST-1"),
            "https://app.example.com/cas?ticket=ST-1"
        );
        assert_eq!(
            append_query_parameter("https://app.example.com/cas?a=1#section", "ticket", "ST+1"),
            "https://app.example.com/cas?a=1&ticket=ST%2B1#section"
        );
        assert_eq!(
            append_query_parameter("https://app.example.com/cas?", "ticket", "ST-1"),
            "https://app.example.com/cas?ticket=ST-1"
        );
    }
}
