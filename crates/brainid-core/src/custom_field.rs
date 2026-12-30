use brainid_communal::entity::custom_field::CustomFieldEntity;
use brainid_communal::enums::account::{CustomFieldScope, CustomFieldType};
use chrono::NaiveDate;
use serde_json::{Map, Value};
use sqlx::postgres::PgRow;
use sqlx::{PgPool, Row};

pub const MAX_CUSTOM_FIELD_KEY_CHARS: usize = 64;
pub const MAX_CUSTOM_FIELD_LABEL_CHARS: usize = 128;
pub const MAX_CUSTOM_FIELD_OPTIONS: usize = 100;

pub const CUSTOM_FIELD_COLUMNS: &str = "id_, scope, field_key, label_, field_type, is_required, options_, is_enabled, sort_, create_by, create_time, update_by, update_time, remark_";

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct CustomFieldDefinition {
    pub key: String,
    pub label: String,
    pub field_type: CustomFieldType,
    pub required: bool,
    pub options: Vec<String>,
    pub enabled: bool,
}

impl CustomFieldDefinition {
    pub fn from_entity(entity: &CustomFieldEntity) -> Option<Self> {
        let key = entity.key.as_deref()?.trim().to_string();
        let label = entity.label.as_deref()?.trim().to_string();
        let field_type = entity.field_type?;
        Some(Self {
            key,
            label,
            field_type,
            required: entity.required,
            options: entity.options.clone(),
            enabled: entity.enabled,
        })
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum CustomFieldValueError {
    UnknownKey(String),
    MissingRequired(String),
    InvalidValue(String),
}

impl CustomFieldValueError {
    pub fn key(&self) -> &str {
        match self {
            Self::UnknownKey(key) | Self::MissingRequired(key) | Self::InvalidValue(key) => key,
        }
    }

    pub fn message_key(&self) -> &'static str {
        match self {
            Self::UnknownKey(_) => "validation.mgt.custom_field.unknown_key",
            Self::MissingRequired(_) => "validation.mgt.custom_field.required",
            Self::InvalidValue(_) => "validation.mgt.custom_field.invalid_value",
        }
    }
}

pub fn is_valid_field_key(value: &str) -> bool {
    if value.is_empty() || value.chars().count() > MAX_CUSTOM_FIELD_KEY_CHARS {
        return false;
    }
    let mut chars = value.chars();
    let Some(first) = chars.next() else {
        return false;
    };
    first.is_ascii_alphabetic()
        && chars.all(|character| character.is_ascii_alphanumeric() || character == '_')
}

pub fn parse_options(raw: Option<&str>) -> Result<Vec<String>, serde_json::Error> {
    match raw {
        Some(raw) if !raw.trim().is_empty() => serde_json::from_str(raw),
        _ => Ok(Vec::new()),
    }
}

pub fn encode_options(options: &[String]) -> Option<String> {
    if options.is_empty() {
        return None;
    }
    Some(serde_json::to_string(options).expect("custom field option strings serialize"))
}

pub fn normalize_options(
    field_type: CustomFieldType,
    raw: &[String],
) -> Result<Vec<String>, &'static str> {
    if field_type != CustomFieldType::Select {
        return Ok(Vec::new());
    }
    if raw.is_empty() {
        return Err("validation.mgt.custom_field.options.required");
    }
    if raw.len() > MAX_CUSTOM_FIELD_OPTIONS {
        return Err("validation.mgt.custom_field.options.invalid");
    }
    let mut options: Vec<String> = Vec::with_capacity(raw.len());
    for option in raw {
        let option = option.trim().to_string();
        if option.is_empty() || options.contains(&option) {
            return Err("validation.mgt.custom_field.options.invalid");
        }
        options.push(option);
    }
    Ok(options)
}

fn normalize_value(
    field_type: CustomFieldType,
    options: &[String],
    value: &Value,
) -> Result<Option<Value>, ()> {
    if value.is_null() {
        return Ok(None);
    }
    match field_type {
        CustomFieldType::Text => {
            let text = value.as_str().ok_or(())?;
            if text.trim().is_empty() {
                Ok(None)
            } else {
                Ok(Some(Value::String(text.to_string())))
            }
        }
        CustomFieldType::Number => {
            if let Some(number) = value.as_number() {
                Ok(Some(Value::Number(number.clone())))
            } else {
                let text = value.as_str().ok_or(())?.trim();
                if let Ok(parsed) = text.parse::<i64>() {
                    return Ok(Some(Value::Number(serde_json::Number::from(parsed))));
                }
                let parsed = text.parse::<f64>().map_err(|_| ())?;
                serde_json::Number::from_f64(parsed)
                    .map(|number| Some(Value::Number(number)))
                    .ok_or(())
            }
        }
        CustomFieldType::Date => {
            let text = value.as_str().ok_or(())?.trim();
            if text.is_empty() {
                return Ok(None);
            }
            let date = NaiveDate::parse_from_str(text, "%Y-%m-%d").map_err(|_| ())?;
            Ok(Some(Value::String(date.format("%Y-%m-%d").to_string())))
        }
        CustomFieldType::Boolean => {
            let flag = value.as_bool().ok_or(())?;
            Ok(Some(Value::Bool(flag)))
        }
        CustomFieldType::Select => {
            let text = value.as_str().ok_or(())?.trim();
            if text.is_empty() {
                return Ok(None);
            }
            if options.iter().any(|option| option == text) {
                Ok(Some(Value::String(text.to_string())))
            } else {
                Err(())
            }
        }
    }
}

pub fn parse_custom_fields(raw: Option<&str>) -> Map<String, Value> {
    let Some(raw) = raw else {
        return Map::new();
    };
    match serde_json::from_str::<Value>(raw) {
        Ok(Value::Object(map)) => map,
        _ => Map::new(),
    }
}

pub fn serialize_custom_fields(fields: &Map<String, Value>) -> String {
    serde_json::to_string(fields).expect("custom field JSON object serializes")
}

pub fn validate_and_merge_custom_fields(
    existing_raw: Option<&str>,
    submitted: Option<&Map<String, Value>>,
    definitions: &[CustomFieldDefinition],
    enforce_required: bool,
) -> Result<Map<String, Value>, CustomFieldValueError> {
    let mut merged = parse_custom_fields(existing_raw);
    if let Some(submitted) = submitted {
        for (key, value) in submitted {
            let Some(definition) = definitions.iter().find(|definition| definition.key == *key)
            else {
                return Err(CustomFieldValueError::UnknownKey(key.clone()));
            };
            let normalized = normalize_value(definition.field_type, &definition.options, value)
                .map_err(|_| CustomFieldValueError::InvalidValue(key.clone()))?;
            match normalized {
                Some(value) => {
                    merged.insert(key.clone(), value);
                }
                None => {
                    merged.remove(key);
                }
            }
        }
    }
    if enforce_required || submitted.is_some() {
        for definition in definitions
            .iter()
            .filter(|definition| definition.enabled && definition.required)
        {
            let present = merged.get(&definition.key).is_some_and(|value| {
                normalize_value(definition.field_type, &definition.options, value)
                    .ok()
                    .flatten()
                    .is_some()
            });
            if !present {
                return Err(CustomFieldValueError::MissingRequired(
                    definition.key.clone(),
                ));
            }
        }
    }
    Ok(merged)
}

pub fn custom_field_entity_from_row(row: &PgRow) -> Result<CustomFieldEntity, sqlx::Error> {
    let scope: Option<String> = row.try_get("scope")?;
    let field_type: Option<String> = row.try_get("field_type")?;
    let raw_options: Option<String> = row.try_get("options_")?;
    let options = parse_options(raw_options.as_deref())
        .map_err(|error| sqlx::Error::Decode(Box::new(error)))?;
    Ok(CustomFieldEntity {
        base: brainid_support::repository::base::BaseEntity {
            id: row.try_get("id_")?,
            create_by: row.try_get("create_by")?,
            create_time: row.try_get("create_time")?,
            update_by: row.try_get("update_by")?,
            update_time: row.try_get("update_time")?,
            remark: row.try_get("remark_")?,
        },
        scope: scope.as_deref().and_then(CustomFieldScope::from_code),
        key: row.try_get("field_key")?,
        label: row.try_get("label_")?,
        field_type: field_type.as_deref().and_then(CustomFieldType::from_code),
        required: row.try_get("is_required")?,
        options,
        enabled: row.try_get("is_enabled")?,
        sort: row.try_get("sort_")?,
    })
}

pub async fn load_custom_field_definitions(
    pool: &PgPool,
    scope: CustomFieldScope,
) -> Result<Vec<CustomFieldDefinition>, sqlx::Error> {
    let sql = format!(
        "SELECT {CUSTOM_FIELD_COLUMNS} FROM brainid_custom_field WHERE scope = $1 AND (is_deleted IS NULL OR is_deleted = FALSE) ORDER BY sort_ ASC, create_time ASC, id_ ASC"
    );
    let rows = sqlx::query(&sql)
        .bind(scope.code_str())
        .fetch_all(pool)
        .await?;
    let mut definitions = Vec::with_capacity(rows.len());
    for row in &rows {
        let entity = custom_field_entity_from_row(row)?;
        if let Some(definition) = CustomFieldDefinition::from_entity(&entity) {
            definitions.push(definition);
        }
    }
    Ok(definitions)
}

#[cfg(test)]
mod tests {
    use brainid_communal::enums::account::CustomFieldType;
    use serde_json::json;

    use super::*;

    fn definition(
        key: &str,
        field_type: CustomFieldType,
        required: bool,
        options: &[&str],
    ) -> CustomFieldDefinition {
        CustomFieldDefinition {
            key: key.to_string(),
            label: key.to_string(),
            field_type,
            required,
            options: options.iter().map(|value| (*value).to_string()).collect(),
            enabled: true,
        }
    }

    #[test]
    fn validates_field_keys() {
        assert!(is_valid_field_key("employee_no"));
        assert!(is_valid_field_key("level1"));
        assert!(!is_valid_field_key(""));
        assert!(!is_valid_field_key("1level"));
        assert!(!is_valid_field_key("employee-no"));
        assert!(!is_valid_field_key("employee.no"));
        assert!(!is_valid_field_key(&"a".repeat(65)));
    }

    #[test]
    fn normalizes_select_options_and_rejects_duplicates() {
        assert!(
            normalize_options(CustomFieldType::Text, &["a".to_string()])
                .unwrap()
                .is_empty()
        );
        assert_eq!(
            normalize_options(
                CustomFieldType::Select,
                &[" A ".to_string(), "B".to_string()]
            )
            .unwrap(),
            vec!["A".to_string(), "B".to_string()]
        );
        assert_eq!(
            normalize_options(CustomFieldType::Select, &[]).unwrap_err(),
            "validation.mgt.custom_field.options.required"
        );
        assert_eq!(
            normalize_options(CustomFieldType::Select, &["A".to_string(), "A".to_string()])
                .unwrap_err(),
            "validation.mgt.custom_field.options.invalid"
        );
        assert_eq!(
            normalize_options(CustomFieldType::Select, &[" ".to_string()]).unwrap_err(),
            "validation.mgt.custom_field.options.invalid"
        );
    }

    #[test]
    fn validates_typed_values_and_merges_with_existing_fields() {
        let definitions = vec![
            definition("employee_no", CustomFieldType::Text, true, &[]),
            definition("level", CustomFieldType::Number, false, &[]),
            definition("hired_on", CustomFieldType::Date, false, &[]),
            definition("active", CustomFieldType::Boolean, false, &[]),
            definition("grade", CustomFieldType::Select, false, &["A", "B"]),
        ];
        let existing = r#"{"legacy":"keep"}"#;
        let submitted = json!({
            "employee_no": " E-001 ",
            "level": "3",
            "hired_on": "2026-12-30",
            "active": true,
            "grade": "A"
        });
        let merged = validate_and_merge_custom_fields(
            Some(existing),
            submitted.as_object(),
            &definitions,
            true,
        )
        .unwrap();
        assert_eq!(
            merged.get("legacy"),
            Some(&Value::String("keep".to_string()))
        );
        assert_eq!(merged.get("employee_no"), Some(&json!(" E-001 ")));
        assert_eq!(merged.get("level"), Some(&json!(3)));
        assert_eq!(merged.get("active"), Some(&json!(true)));
        assert_eq!(merged.get("grade"), Some(&json!("A")));
    }

    #[test]
    fn rejects_missing_required_unknown_and_invalid_values() {
        let definitions = vec![
            definition("employee_no", CustomFieldType::Text, true, &[]),
            definition("grade", CustomFieldType::Select, false, &["A"]),
        ];
        assert_eq!(
            validate_and_merge_custom_fields(None, None, &definitions, true).unwrap_err(),
            CustomFieldValueError::MissingRequired("employee_no".to_string())
        );
        let unknown = json!({"employee_no": "E-1", "other": "x"});
        assert_eq!(
            validate_and_merge_custom_fields(None, unknown.as_object(), &definitions, true)
                .unwrap_err(),
            CustomFieldValueError::UnknownKey("other".to_string())
        );
        let invalid = json!({"employee_no": "E-1", "grade": "C"});
        assert_eq!(
            validate_and_merge_custom_fields(None, invalid.as_object(), &definitions, true)
                .unwrap_err(),
            CustomFieldValueError::InvalidValue("grade".to_string())
        );
        assert_eq!(
            CustomFieldValueError::MissingRequired("x".to_string()).message_key(),
            "validation.mgt.custom_field.required"
        );
    }

    #[test]
    fn parses_custom_fields_and_entities_safely() {
        assert_eq!(parse_custom_fields(Some("not json")).len(), 0);
        assert_eq!(parse_custom_fields(Some("[1]")).len(), 0);
        let fields = parse_custom_fields(Some(r#"{"a":"b"}"#));
        assert_eq!(fields.get("a"), Some(&json!("b")));
        assert_eq!(serialize_custom_fields(&fields), r#"{"a":"b"}"#);
        let entity = CustomFieldEntity {
            key: Some("employee_no".to_string()),
            label: Some("Employee".to_string()),
            field_type: Some(CustomFieldType::Text),
            required: true,
            enabled: true,
            ..CustomFieldEntity::default()
        };
        let parsed = CustomFieldDefinition::from_entity(&entity).unwrap();
        assert_eq!(parsed.key, "employee_no");
        assert_eq!(parsed.field_type, CustomFieldType::Text);
        assert!(parsed.required);
    }
}
