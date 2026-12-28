#![cfg(feature = "rabbitmq")]

mod common;

use brainid_oapi_sdk::rabbitmq::{
    DeliveryAction, RabbitMqLogoutConsumer, declare_logout_topology, delivery_action_for_result,
};
use brainid_oapi_sdk::{BrainIDError, LogoutOutcome, OpenApiError};

#[test]
fn delivery_action_ack_and_nack_policy() {
    assert_eq!(
        delivery_action_for_result(&Ok(LogoutOutcome::Ok { deleted_sessions: 2 })),
        DeliveryAction::Ack
    );
    assert_eq!(
        delivery_action_for_result(&Ok(LogoutOutcome::Duplicate)),
        DeliveryAction::Ack
    );
    assert_eq!(
        delivery_action_for_result(&Ok(LogoutOutcome::TestChallenge {
            proof: "abc".to_string()
        })),
        DeliveryAction::Ack
    );
    assert_eq!(
        delivery_action_for_result(&Ok(LogoutOutcome::Ignored {
            reason: "client_id_mismatch".to_string()
        })),
        DeliveryAction::Ack
    );
    assert_eq!(
        delivery_action_for_result(&Err(BrainIDError::InvalidMessage("bad".to_string()))),
        DeliveryAction::Ack
    );
    assert_eq!(
        delivery_action_for_result(&Err(BrainIDError::InvalidToken("bad".to_string()))),
        DeliveryAction::Ack
    );
    assert_eq!(
        delivery_action_for_result(&Err(BrainIDError::InvalidRequest("bad".to_string()))),
        DeliveryAction::Ack
    );
    assert_eq!(
        delivery_action_for_result(&Err(BrainIDError::OpenApiError(OpenApiError::new(
            Some(400),
            None,
            None,
            None
        )))),
        DeliveryAction::Ack
    );
    assert_eq!(
        delivery_action_for_result(&Err(BrainIDError::ServerError("jwks".to_string()))),
        DeliveryAction::NackRequeue
    );
    assert_eq!(
        delivery_action_for_result(&Err(BrainIDError::StorageError("io".to_string()))),
        DeliveryAction::NackRequeue
    );
}

#[tokio::test]
async fn consumer_interface_requires_rabbitmq_url() {
    let config = common::test_config("https://auth.example.com");
    let auth = std::sync::Arc::new(brainid_oapi_sdk::BrainIDAuth::new(config).unwrap());
    let consumer = RabbitMqLogoutConsumer::new(auth.clone());
    assert!(std::sync::Arc::ptr_eq(consumer.auth(), &auth));
    let error = consumer.run().await.unwrap_err();
    assert!(matches!(error, BrainIDError::ConfigError(_)));
    // Topology declaration function is exported and takes a channel from lapin.
    let _ = declare_logout_topology;
}
