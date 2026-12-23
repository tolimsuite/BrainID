pub mod constant;
pub mod credentials;
pub mod decoder;
pub mod endpoint;
pub mod error;
pub mod logout_message;
pub mod message;
pub mod metadata;
pub mod redirect;
pub mod replay;
pub mod request;
pub mod response_generator;
pub mod signature;
pub mod urls;
pub mod user;
pub mod validator;
pub mod xml_security;

#[cfg(test)]
mod test_support;
#[cfg(test)]
mod tests;
