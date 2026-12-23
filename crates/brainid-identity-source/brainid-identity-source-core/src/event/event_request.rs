use std::collections::BTreeMap;

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct EventRequest {
    parameters: BTreeMap<String, Vec<String>>,
}

impl EventRequest {
    pub fn new(parameters: BTreeMap<String, Vec<String>>) -> Self {
        Self { parameters }
    }

    pub fn from_pairs<I, K, V>(pairs: I) -> Self
    where
        I: IntoIterator<Item = (K, V)>,
        K: Into<String>,
        V: Into<String>,
    {
        let mut parameters: BTreeMap<String, Vec<String>> = BTreeMap::new();
        for (key, value) in pairs {
            parameters.entry(key.into()).or_default().push(value.into());
        }
        Self { parameters }
    }

    pub fn parameter(&self, name: &str) -> Option<&str> {
        self.parameters
            .get(name)
            .and_then(|values| values.first())
            .map(String::as_str)
    }

    pub fn parameters(&self) -> &BTreeMap<String, Vec<String>> {
        &self.parameters
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn reads_parameters_from_the_first_value() {
        let mut parameters = BTreeMap::new();
        parameters.insert(
            "msg_signature".to_string(),
            vec!["first".to_string(), "second".to_string()],
        );
        parameters.insert("empty".to_string(), Vec::new());
        let request = EventRequest::new(parameters);
        assert_eq!(request.parameter("msg_signature"), Some("first"));
        assert_eq!(request.parameter("empty"), None);
        assert_eq!(request.parameter("absent"), None);
    }

    #[test]
    fn builds_parameters_from_pairs() {
        let request = EventRequest::from_pairs([("timestamp", "1700"), ("nonce", "n")]);
        assert_eq!(request.parameter("timestamp"), Some("1700"));
        assert_eq!(request.parameter("nonce"), Some("n"));
        assert_eq!(request.parameters().len(), 2);
    }
}
