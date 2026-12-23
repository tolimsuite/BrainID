use std::sync::Arc;
use std::time::{Duration, Instant};

use brainid_core::config;
use brainid_core::message::rabbitmq::{
    ConfigRefreshRegistry, RabbitMqConsumerHandler, RabbitMqPublisherFactory,
};
use brainid_core::security::session::PRINCIPAL_NAME_INDEX_NAME;
use brainid_core::security::session_revocation::{
    RedisLocalSessionRegistry, RedisOidcClientSessionRegistry,
};
use brainid_rabbitmq::constant::SESSION_REVOKED_ROUTING_KEY;
use brainid_rabbitmq::message::SessionRevokedMessage;
use redis::Commands;
use serde_json::json;

fn main() {
    tracing_subscriber::fmt().with_env_filter("info").init();
    let factory = RabbitMqPublisherFactory::from_env_if_configured()
        .expect("valid RabbitMQ configuration")
        .expect("BRAINID_RABBITMQ_* is not configured");
    let redis_url = config::redis_url();
    let client = redis::Client::open(redis_url.clone()).expect("redis client");
    let mut connection = client.get_connection().expect("redis connection");
    let suffix = std::process::id();
    let sid = format!("round13-smoke-sid-{suffix}");
    let session_id = format!("round13-smoke-session-{suffix}");
    let subject = format!("round13-smoke-subject-{suffix}");
    let username = format!("round13-smoke-user-{suffix}");
    let prefix = "brainid:oidc:client-session:uc";
    let entry_key = format!("{prefix}:entry:{session_id}");
    let sid_key = format!("{prefix}:sid:{sid}");
    let subject_key = format!("{prefix}:subject:{subject}");
    let session_key = format!("brainid:session:sessions:{session_id}");
    let expires_key = format!("brainid:session:sessions:expires:{session_id}");
    let principal_index_key =
        format!("brainid:session:index:{PRINCIPAL_NAME_INDEX_NAME}:{username}");
    let member = serde_json::Value::String(session_id.clone()).to_string();
    let entry = json!({
        "sessionId": session_id,
        "authorities": {},
        "subject": subject,
        "issuer": "https://auth.example.com",
        "audience": ["uc"],
        "providerSessionId": sid,
    });
    let _: () = connection
        .set(&entry_key, entry.to_string())
        .expect("set entry");
    let _: () = connection.sadd(&sid_key, &session_id).expect("sadd sid");
    let _: () = connection
        .sadd(&subject_key, &session_id)
        .expect("sadd subject");
    let context = json!({
        "authentication": {
            "authenticated": true,
            "principal": {"username": username}
        }
    });
    let _: () = connection
        .hset(
            &session_key,
            "sessionAttr:BRAINID_SECURITY_CONTEXT",
            context.to_string(),
        )
        .expect("hset session");
    let _: () = connection
        .sadd(&principal_index_key, &member)
        .expect("sadd index");
    let _: () = connection.set(&expires_key, "1").expect("set expires");
    let handler = Arc::new(
        RabbitMqConsumerHandler::new()
            .with_config_refresh(Arc::new(ConfigRefreshRegistry::new()))
            .with_session_revocation(
                Arc::new(RedisOidcClientSessionRegistry::new(
                    redis_url.clone(),
                    "brainid:oidc:client-session:uc",
                )),
                Arc::new(RedisLocalSessionRegistry::new(redis_url, "brainid:session")),
            ),
    );
    factory.spawn_consumers(handler).expect("spawn consumers");
    let payload = serde_json::to_string(&SessionRevokedMessage::new(&sid)).expect("payload");
    let deadline = Instant::now() + Duration::from_secs(20);
    let mut cleaned = false;
    while Instant::now() < deadline {
        factory
            .message_publisher()
            .publish_json(SESSION_REVOKED_ROUTING_KEY, &payload)
            .expect("publish session revoked");
        let exists: i64 = connection.exists(&entry_key).expect("exists entry");
        if exists == 0 {
            cleaned = true;
            break;
        }
        std::thread::sleep(Duration::from_millis(300));
    }
    assert!(
        cleaned,
        "session revocation smoke did not clean the registry entry"
    );
    let entry_exists: i64 = connection.exists(&entry_key).expect("exists entry");
    let session_exists: i64 = connection.exists(&session_key).expect("exists session");
    let expires_exists: i64 = connection.exists(&expires_key).expect("exists expires");
    let sid_members: i64 = connection.scard(&sid_key).expect("scard sid");
    let subject_members: i64 = connection.scard(&subject_key).expect("scard subject");
    let index_members: i64 = connection.scard(&principal_index_key).expect("scard index");
    assert_eq!(entry_exists, 0);
    assert_eq!(session_exists, 0);
    assert_eq!(expires_exists, 0);
    assert_eq!(sid_members, 0);
    assert_eq!(subject_members, 0);
    assert_eq!(index_members, 0);
    let _: () = connection
        .del(&[
            entry_key.as_str(),
            sid_key.as_str(),
            subject_key.as_str(),
            session_key.as_str(),
            expires_key.as_str(),
            principal_index_key.as_str(),
        ])
        .expect("cleanup");
    println!("rabbitmq + redis session revocation smoke ok: sid={sid}");
}
