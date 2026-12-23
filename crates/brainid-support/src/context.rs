use crate::constant::COLON;

pub const HTTPS: &str = "https";
pub const HTTP: &str = "http";

#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum PublicBaseUrlError {
    #[error("Unsupported scheme '{0}'")]
    UnsupportedScheme(String),
    #[error("scheme cannot be null")]
    MissingScheme,
    #[error("serverName cannot be null")]
    MissingServerName,
}

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct PublicBaseUrlBuilder {
    scheme: Option<String>,
    server_name: Option<String>,
    port: u16,
}

impl PublicBaseUrlBuilder {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn with_endpoint(
        scheme: &str,
        server_name: &str,
        port: u16,
    ) -> Result<Self, PublicBaseUrlError> {
        let mut builder = Self::new();
        builder.set_scheme(scheme)?;
        builder.set_server_name(server_name);
        builder.set_port(port);
        Ok(builder)
    }

    pub fn set_scheme(&mut self, scheme: &str) -> Result<(), PublicBaseUrlError> {
        if scheme != HTTP && scheme != HTTPS {
            return Err(PublicBaseUrlError::UnsupportedScheme(scheme.to_string()));
        }
        self.scheme = Some(scheme.to_string());
        Ok(())
    }

    pub fn set_server_name(&mut self, server_name: impl Into<String>) {
        self.server_name = Some(server_name.into());
    }

    pub fn set_port(&mut self, port: u16) {
        self.port = port;
    }

    pub fn scheme(&self) -> Option<&str> {
        self.scheme.as_deref()
    }

    pub fn server_name(&self) -> Option<&str> {
        self.server_name.as_deref()
    }

    pub fn port(&self) -> u16 {
        self.port
    }

    pub fn url(&self) -> Result<String, PublicBaseUrlError> {
        let scheme = self
            .scheme
            .as_deref()
            .ok_or(PublicBaseUrlError::MissingScheme)?;
        let server_name = self
            .server_name
            .as_deref()
            .ok_or(PublicBaseUrlError::MissingServerName)?;
        let default_port = if scheme == HTTP { 80 } else { 443 };
        let mut url = format!("{scheme}://{server_name}");
        if self.port != default_port {
            url.push_str(COLON);
            url.push_str(&self.port.to_string());
        }
        Ok(url)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn omits_default_ports() {
        let builder = PublicBaseUrlBuilder::with_endpoint(HTTP, "uc.example.com", 80).unwrap();
        assert_eq!(builder.url().unwrap(), "http://uc.example.com");
        let builder = PublicBaseUrlBuilder::with_endpoint(HTTPS, "uc.example.com", 443).unwrap();
        assert_eq!(builder.url().unwrap(), "https://uc.example.com");
    }

    #[test]
    fn keeps_non_default_ports() {
        let builder = PublicBaseUrlBuilder::with_endpoint(HTTP, "uc.example.com", 8080).unwrap();
        assert_eq!(builder.url().unwrap(), "http://uc.example.com:8080");
        let builder = PublicBaseUrlBuilder::with_endpoint(HTTPS, "uc.example.com", 8443).unwrap();
        assert_eq!(builder.url().unwrap(), "https://uc.example.com:8443");
    }

    #[test]
    fn rejects_unsupported_schemes_and_missing_parts() {
        let mut builder = PublicBaseUrlBuilder::new();
        assert_eq!(
            builder.set_scheme("ftp"),
            Err(PublicBaseUrlError::UnsupportedScheme("ftp".to_string()))
        );
        assert_eq!(builder.url(), Err(PublicBaseUrlError::MissingScheme));
        builder.set_scheme(HTTPS).unwrap();
        assert_eq!(builder.url(), Err(PublicBaseUrlError::MissingServerName));
    }
}
