use std::collections::BTreeMap;
use std::fmt;

use crate::i18n::{Locale, Messages};

pub const DEFAULT_EXCEPTION: &str = "unknown_exception";
pub const CONSTRAINT_VIOLATION_EXCEPTION: &str = "constraint_violation_exception";
pub const BIND_EXCEPTION: &str = "bind_exception";
pub const DEFAULT_STATUS: u16 = 500;
pub const ERROR: &str = "error";
pub const DESCRIPTION: &str = "error_description";
pub const STATUS: &str = "status";

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct BrainIdException {
    status: u16,
    error: String,
    description: String,
    additional: BTreeMap<String, String>,
}

impl BrainIdException {
    pub fn new(message: impl Into<String>) -> Self {
        Self::detailed(DEFAULT_EXCEPTION, message, DEFAULT_STATUS)
    }

    pub fn with_status(message: impl Into<String>, status: u16) -> Self {
        Self::detailed(DEFAULT_EXCEPTION, message, status)
    }

    pub fn with_error(error: impl Into<String>, description: impl Into<String>) -> Self {
        Self::detailed(error, description, DEFAULT_STATUS)
    }

    pub fn detailed(error: impl Into<String>, description: impl Into<String>, status: u16) -> Self {
        Self {
            status,
            error: error.into(),
            description: description.into(),
            additional: BTreeMap::new(),
        }
    }

    pub fn value_of(params: &BTreeMap<String, String>) -> Self {
        let error = params
            .get(ERROR)
            .cloned()
            .unwrap_or_else(|| DEFAULT_EXCEPTION.to_string());
        let description = params.get(DESCRIPTION).cloned().unwrap_or_default();
        let status = params
            .get(STATUS)
            .and_then(|value| value.parse::<u16>().ok())
            .unwrap_or(DEFAULT_STATUS);
        let mut exception = Self::detailed(error, description, status);
        for (key, value) in params {
            if key != ERROR && key != DESCRIPTION {
                exception.add_information(key.clone(), value.clone());
            }
        }
        exception
    }

    pub fn error_code(&self) -> &str {
        &self.error
    }

    pub fn http_status(&self) -> u16 {
        self.status
    }

    pub fn description(&self) -> &str {
        &self.description
    }

    pub fn additional_information(&self) -> &BTreeMap<String, String> {
        &self.additional
    }

    pub fn add_information(&mut self, key: impl Into<String>, value: impl Into<String>) {
        self.additional.insert(key.into(), value.into());
    }

    pub fn summary(&self) -> String {
        let mut builder = String::new();
        let mut delim = "";
        builder.push_str(delim);
        builder.push_str("error=\"");
        builder.push_str(&self.error);
        builder.push('"');
        delim = ", ";
        builder.push_str(delim);
        builder.push_str("error_description=\"");
        builder.push_str(&self.description);
        builder.push('"');
        delim = ", ";
        for (key, value) in &self.additional {
            builder.push_str(delim);
            builder.push_str(key);
            builder.push_str("=\"");
            builder.push_str(value);
            builder.push('"');
            delim = ", ";
        }
        builder
    }
}

impl fmt::Display for BrainIdException {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        formatter.write_str(&self.summary())
    }
}

impl std::error::Error for BrainIdException {}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum ExceptionStatus {
    Ex900000,
    Ex900001,
    Ex900002,
    Ex900003,
    Ex900004,
    Ex900005,
    Ex900006,
    Ex900008,
    Ex900009,
    Ex000100,
    Ex000101,
    Ex000102,
    Ex000103,
    Ex000104,
    Ex000105,
    Ex000106,
    Ex000107,
    Ex000108,
    Ex000109,
    Ex000201,
    Ex000202,
    Ex000203,
    Ex000205,
}

impl ExceptionStatus {
    pub fn code(self) -> &'static str {
        match self {
            Self::Ex900000 => "EX900000",
            Self::Ex900001 => "EX900001",
            Self::Ex900002 => "EX900002",
            Self::Ex900003 => "EX900003",
            Self::Ex900004 => "EX900004",
            Self::Ex900005 => "EX900005",
            Self::Ex900006 => "EX900006",
            Self::Ex900008 => "EX900008",
            Self::Ex900009 => "EX900009",
            Self::Ex000100 => "EX000100",
            Self::Ex000101 => "EX000101",
            Self::Ex000102 => "EX000102",
            Self::Ex000103 => "EX000103",
            Self::Ex000104 => "EX000104",
            Self::Ex000105 => "EX000105",
            Self::Ex000106 => "EX000106",
            Self::Ex000107 => "EX000107",
            Self::Ex000108 => "EX000108",
            Self::Ex000109 => "EX000109",
            Self::Ex000201 => "EX000201",
            Self::Ex000202 => "EX000202",
            Self::Ex000203 => "EX000203",
            Self::Ex000205 => "EX000205",
        }
    }

    pub fn message_key(self) -> &'static str {
        match self {
            Self::Ex900000 => "error.status.ex900000",
            Self::Ex900001 => "error.status.ex900001",
            Self::Ex900002 => "error.status.ex900002",
            Self::Ex900003 => "error.status.ex900003",
            Self::Ex900004 => "error.status.ex900004",
            Self::Ex900005 => "error.status.ex900005",
            Self::Ex900006 => "error.status.ex900006",
            Self::Ex900008 => "error.status.ex900008",
            Self::Ex900009 => "error.status.ex900009",
            Self::Ex000100 => "error.status.ex000100",
            Self::Ex000101 => "error.status.ex000101",
            Self::Ex000102 => "error.status.ex000102",
            Self::Ex000103 => "error.status.ex000103",
            Self::Ex000104 => "error.status.ex000104",
            Self::Ex000105 => "error.status.ex000105",
            Self::Ex000106 => "error.status.ex000106",
            Self::Ex000107 => "error.status.ex000107",
            Self::Ex000108 => "error.status.ex000108",
            Self::Ex000109 => "error.status.ex000109",
            Self::Ex000201 => "error.status.ex000201",
            Self::Ex000202 => "error.status.ex000202",
            Self::Ex000203 => "error.status.ex000203",
            Self::Ex000205 => "error.status.ex000204",
        }
    }

    pub fn message(self, locale: Locale) -> String {
        Messages::get_locale(locale, self.message_key(), &[])
    }
}
