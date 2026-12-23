use chrono::{DateTime, Utc};
use serde::Serialize;
use serde::de::DeserializeOwned;
use serde_json::{Map, Value};

pub fn write_value_as_string<T: Serialize + ?Sized>(
    value: &T,
) -> Result<String, serde_json::Error> {
    serde_json::to_string(value)
}

pub fn write_value_as_bytes<T: Serialize + ?Sized>(
    value: &T,
) -> Result<Vec<u8>, serde_json::Error> {
    serde_json::to_vec(value)
}

pub fn read_value<T: DeserializeOwned>(input: &str) -> Result<Option<T>, serde_json::Error> {
    if has_text(input) {
        serde_json::from_str(input).map(Some)
    } else {
        Ok(None)
    }
}

pub fn read_value_from_bytes<T: DeserializeOwned>(
    data: &[u8],
) -> Result<Option<T>, serde_json::Error> {
    if data.is_empty() {
        Ok(None)
    } else {
        serde_json::from_slice(data).map(Some)
    }
}

pub fn convert_value<T: DeserializeOwned, S: Serialize + ?Sized>(
    value: &S,
) -> Result<T, serde_json::Error> {
    serde_json::from_value(serde_json::to_value(value)?)
}

pub fn read_tree(input: &str) -> Result<Option<Value>, serde_json::Error> {
    if has_text(input) {
        serde_json::from_str(input).map(Some)
    } else {
        Ok(None)
    }
}

pub fn serialize_excluding_properties<T: Serialize + ?Sized>(
    value: &T,
    properties_to_exclude: &[&str],
) -> Result<String, serde_json::Error> {
    let mut value = serde_json::to_value(value)?;
    for property in properties_to_exclude {
        exclude_property(&mut value, property);
    }
    serde_json::to_string(&value)
}

fn exclude_property(value: &mut Value, property: &str) {
    let Value::Object(object) = value else {
        return;
    };
    if let Some((head, rest)) = property.split_once('.') {
        if let Some(inner) = object.get_mut(head) {
            exclude_property(inner, rest);
        }
    } else {
        object.remove(property);
    }
}

pub fn get_node_as_string(node: &Value, field_name: &str, default_value: &str) -> String {
    match node.get(field_name) {
        None | Some(Value::Null) => default_value.to_string(),
        Some(Value::String(value)) => value.clone(),
        Some(Value::Number(value)) => value.to_string(),
        Some(Value::Bool(value)) => value.to_string(),
        Some(_) => default_value.to_string(),
    }
}

pub fn get_node_as_int(node: &Value, field_name: &str, default_value: i64) -> i64 {
    match node.get(field_name) {
        Some(Value::Number(value)) => value.as_i64().unwrap_or(default_value),
        Some(Value::String(value)) => value.parse().unwrap_or(default_value),
        Some(Value::Bool(value)) => i64::from(*value),
        _ => default_value,
    }
}

pub fn get_node_as_boolean(node: &Value, field_name: &str, default_value: bool) -> bool {
    match node.get(field_name) {
        Some(Value::Bool(value)) => *value,
        Some(Value::String(value)) => value.parse().unwrap_or(default_value),
        Some(Value::Number(value)) => value
            .as_i64()
            .map(|number| number != 0)
            .unwrap_or(default_value),
        _ => default_value,
    }
}

pub fn get_node_as_date(node: &Value, field_name: &str) -> Option<DateTime<Utc>> {
    let timestamp = node.get(field_name).and_then(Value::as_i64)?;
    if timestamp == -1 {
        return None;
    }
    DateTime::from_timestamp_millis(timestamp)
}

pub fn get_node_as_map(node: &Value) -> Option<Map<String, Value>> {
    node.as_object().cloned()
}

pub fn has_length(value: &str) -> bool {
    !value.is_empty()
}

pub fn has_text(value: &str) -> bool {
    value.chars().any(|character| !character.is_whitespace())
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde::Deserialize;

    #[derive(Debug, PartialEq, Serialize, Deserialize)]
    struct Sample {
        name: String,
        nested: Nested,
    }

    #[derive(Debug, PartialEq, Serialize, Deserialize)]
    struct Nested {
        secret: String,
        keep: i32,
    }

    #[test]
    fn serializes_and_reads_values() {
        let sample = Sample {
            name: "brainid".to_string(),
            nested: Nested {
                secret: "hidden".to_string(),
                keep: 1,
            },
        };
        let text = write_value_as_string(&sample).unwrap();
        let parsed: Sample = read_value(&text).unwrap().unwrap();
        assert_eq!(parsed, sample);
        let parsed: Sample = read_value_from_bytes(&write_value_as_bytes(&sample).unwrap())
            .unwrap()
            .unwrap();
        assert_eq!(parsed, sample);
        assert!(read_value::<Sample>("  ").unwrap().is_none());
        assert!(read_tree("").unwrap().is_none());
    }

    #[test]
    fn excludes_top_level_and_nested_properties() {
        let sample = Sample {
            name: "brainid".to_string(),
            nested: Nested {
                secret: "hidden".to_string(),
                keep: 1,
            },
        };
        let value: Value = serde_json::from_str(
            &serialize_excluding_properties(&sample, &["name", "nested.secret"]).unwrap(),
        )
        .unwrap();
        assert!(value.get("name").is_none());
        assert!(value["nested"].get("secret").is_none());
        assert_eq!(value["nested"]["keep"], 1);
    }

    #[test]
    fn reads_typed_node_fields_with_defaults() {
        let node: Value =
            serde_json::from_str(r#"{"text":"abc","number":5,"flag":true,"missing":null}"#)
                .unwrap();
        assert_eq!(get_node_as_string(&node, "text", "x"), "abc");
        assert_eq!(get_node_as_string(&node, "absent", "x"), "x");
        assert_eq!(get_node_as_int(&node, "number", 0), 5);
        assert_eq!(get_node_as_int(&node, "absent", 9), 9);
        assert!(get_node_as_boolean(&node, "flag", false));
        assert!(!get_node_as_boolean(&node, "absent", false));
        assert!(get_node_as_map(&node).unwrap().contains_key("text"));
        assert!(has_text(" a "));
        assert!(!has_text("  "));
        assert!(has_length("a"));
        let date_node: Value = serde_json::from_str("{\"ts\":1700000000000,\"none\":-1}").unwrap();
        assert_eq!(
            get_node_as_date(&date_node, "ts")
                .unwrap()
                .timestamp_millis(),
            1700000000000
        );
        assert!(get_node_as_date(&date_node, "none").is_none());
        assert!(get_node_as_date(&date_node, "absent").is_none());
    }
}
