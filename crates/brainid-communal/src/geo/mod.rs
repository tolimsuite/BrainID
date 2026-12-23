pub mod district;

use serde_json::{Map, Value};

const XDB: &[u8] = include_bytes!("../../resources/ip2region/ip2region.xdb");
const HEADER_INFO_LENGTH: usize = 256;
const VECTOR_INDEX_COLS: usize = 256;
const VECTOR_INDEX_SIZE: usize = 8;
const SEGMENT_INDEX_SIZE: usize = 14;

fn read_u32(data: &[u8], offset: usize) -> Option<u32> {
    let bytes = data.get(offset..offset + 4)?;
    Some(u32::from_le_bytes([bytes[0], bytes[1], bytes[2], bytes[3]]))
}

fn compare_ip(ip: &[u8; 4], encoded: &[u8]) -> i32 {
    if encoded.len() < 4 {
        return 0;
    }
    for index in 0..4 {
        let left = ip[index];
        let right = encoded[3 - index];
        if left < right {
            return -1;
        }
        if left > right {
            return 1;
        }
    }
    0
}

fn search(ip: [u8; 4]) -> Option<String> {
    let data = XDB;
    let version = u16::from_le_bytes([*data.first()?, *data.get(1)?]);
    if version != 2 && version != 3 {
        return None;
    }
    let index = HEADER_INFO_LENGTH
        + (usize::from(ip[0]) * VECTOR_INDEX_COLS + usize::from(ip[1])) * VECTOR_INDEX_SIZE;
    let start_ptr = read_u32(data, index)? as usize;
    let end_ptr = read_u32(data, index + 4)? as usize;
    if start_ptr == 0 || end_ptr == 0 || end_ptr < start_ptr {
        return None;
    }
    let mut low: i64 = 0;
    let mut high: i64 = ((end_ptr - start_ptr) / SEGMENT_INDEX_SIZE) as i64;
    let mut data_ptr = 0usize;
    let mut data_len = 0usize;
    while low <= high {
        let middle = (low + high) >> 1;
        let position = start_ptr + (middle as usize) * SEGMENT_INDEX_SIZE;
        let start_compare = compare_ip(&ip, data.get(position..position + 4)?);
        if start_compare < 0 {
            high = middle - 1;
        } else if compare_ip(&ip, data.get(position + 4..position + 8)?) > 0 {
            low = middle + 1;
        } else {
            data_len =
                u16::from_le_bytes([*data.get(position + 8)?, *data.get(position + 9)?]) as usize;
            data_ptr = read_u32(data, position + 10)? as usize;
            break;
        }
    }
    if data_len == 0 {
        return None;
    }
    let region = data.get(data_ptr..data_ptr + data_len)?;
    String::from_utf8(region.to_vec()).ok()
}

fn base_location(ip: &str) -> Map<String, Value> {
    let mut object = Map::new();
    object.insert("ip".to_string(), Value::String(ip.to_string()));
    object.insert(
        "provider".to_string(),
        serde_json::json!({"provider": "default", "name": "ip2region"}),
    );
    object
}

pub fn get_geo_location(ip: &str) -> Value {
    let mut object = base_location(ip);
    let Ok(address) = ip.parse::<std::net::Ipv4Addr>() else {
        return Value::Object(object);
    };
    let Some(region) = search(address.octets()) else {
        return Value::Object(object);
    };
    let parts: Vec<&str> = region.split('|').collect();
    if parts.len() < 4 {
        return Value::Object(object);
    }
    let country_name = parts[0];
    let province_name = parts[2];
    let city_name = parts[3];
    object.insert(
        "countryName".to_string(),
        Value::String(country_name.to_string()),
    );
    object.insert(
        "provinceName".to_string(),
        Value::String(province_name.to_string()),
    );
    object.insert("cityName".to_string(), Value::String(city_name.to_string()));
    if let Some(code) = district::get_province_code(Some(province_name)) {
        object.insert("provinceCode".to_string(), Value::String(code));
    }
    if let Some(code) = district::get_city_code(Some(city_name)) {
        object.insert("cityCode".to_string(), Value::String(code));
    }
    Value::Object(object)
}

pub const GEOIP_SETTING_NAME: &str = "geoip.config";

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum GeoProviderChoice {
    Ip2Region,
    None,
    MaxMind,
}

pub fn provider_choice(setting_value: Option<&str>) -> GeoProviderChoice {
    let Some(raw) = setting_value
        .map(str::trim)
        .filter(|value| !value.is_empty())
    else {
        return GeoProviderChoice::Ip2Region;
    };
    let Ok(parsed) = serde_json::from_str::<Value>(raw) else {
        return GeoProviderChoice::None;
    };
    let Some(provider) = parsed.get("provider") else {
        return GeoProviderChoice::Ip2Region;
    };
    let (code, name) = match provider {
        Value::String(code) => (code.as_str(), None),
        Value::Object(object) => (
            object
                .get("provider")
                .and_then(Value::as_str)
                .unwrap_or_default(),
            object.get("name").and_then(Value::as_str),
        ),
        _ => ("", None),
    };
    if code == "maxmind" {
        GeoProviderChoice::MaxMind
    } else if code == "none" || name == Some("None") {
        GeoProviderChoice::None
    } else {
        GeoProviderChoice::Ip2Region
    }
}

pub fn none_geo_location(ip: &str) -> Value {
    let mut object = Map::new();
    object.insert("ip".to_string(), Value::String(ip.to_string()));
    object.insert(
        "provider".to_string(),
        serde_json::json!({"provider": "none", "name": "None"}),
    );
    Value::Object(object)
}

pub fn geo_location_for_setting(ip: &str, setting_value: Option<&str>) -> Value {
    match provider_choice(setting_value) {
        GeoProviderChoice::None => none_geo_location(ip),
        GeoProviderChoice::Ip2Region | GeoProviderChoice::MaxMind => get_geo_location(ip),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn looks_up_known_ipv4_addresses_in_the_bundled_xdb() {
        let location = get_geo_location("110.242.68.66");
        assert_eq!(location["ip"], "110.242.68.66");
        assert_eq!(location["provider"]["name"], "ip2region");
        assert!(location.get("countryName").is_some());
        assert!(location.get("provinceName").is_some());
        let invalid = get_geo_location("not-an-ip");
        assert_eq!(invalid["ip"], "not-an-ip");
        assert_eq!(invalid["provider"]["provider"], "default");
    }

    #[test]
    fn selects_none_or_ip2region_provider_from_the_geoip_setting() {
        assert_eq!(provider_choice(None), GeoProviderChoice::Ip2Region);
        assert_eq!(
            provider_choice(Some(
                "{\"provider\":{\"provider\":\"default\",\"name\":\"ip2region\"}}"
            )),
            GeoProviderChoice::Ip2Region
        );
        assert_eq!(
            provider_choice(Some(
                "{\"provider\":{\"provider\":\"none\",\"name\":\"None\"}}"
            )),
            GeoProviderChoice::None
        );
        assert_eq!(
            provider_choice(Some(
                "{\"provider\":{\"provider\":\"maxmind\",\"name\":\"MAXMIND\"}}"
            )),
            GeoProviderChoice::MaxMind
        );
        assert_eq!(provider_choice(Some("not json")), GeoProviderChoice::None);
        let none = geo_location_for_setting(
            "110.242.68.66",
            Some("{\"provider\":{\"provider\":\"none\",\"name\":\"None\"}}"),
        );
        assert_eq!(none["provider"]["provider"], "none");
        assert!(none.get("provinceCode").is_none());
        let ip2region = geo_location_for_setting("110.242.68.66", None);
        assert!(ip2region.get("provinceCode").is_some());
    }
}
