use std::collections::BTreeMap;

pub mod mail;
pub mod msg_variable;
pub mod rabbitmq;
pub mod sms;

pub use mail::MailPublisher;
pub use sms::SmsPublisher;

pub type MessageParameters = BTreeMap<String, String>;
