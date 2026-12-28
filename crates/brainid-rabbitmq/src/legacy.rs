use lapin::options::{QueueDeclareOptions, QueueDeleteOptions};
use lapin::protocol::{AMQPErrorKind, AMQPSoftError};
use lapin::types::{FieldTable, ShortString};
use lapin::{Connection, Error as LapinError, ErrorKind};

use crate::constant::{CONFIG_REFRESH_QUEUE, SESSION_REVOKED_QUEUE};
use crate::error::RabbitMqError;

const LEGACY_CONFIG_REFRESH_RETRY_QUEUE: &str = "brainid.config.refresh.retry";

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum LegacyQueue {
    ConfigRefresh,
    SessionRevoked,
    ConfigRefreshRetry,
}

impl LegacyQueue {
    pub const ALL: [Self; 3] = [
        Self::ConfigRefresh,
        Self::SessionRevoked,
        Self::ConfigRefreshRetry,
    ];

    pub fn name(self) -> &'static str {
        match self {
            Self::ConfigRefresh => CONFIG_REFRESH_QUEUE,
            Self::SessionRevoked => SESSION_REVOKED_QUEUE,
            Self::ConfigRefreshRetry => LEGACY_CONFIG_REFRESH_RETRY_QUEUE,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum LegacyQueueState {
    Absent,
    Present {
        message_count: u32,
        consumer_count: u32,
    },
}

impl LegacyQueueState {
    pub fn has_consumers(self) -> bool {
        matches!(
            self,
            Self::Present {
                consumer_count,
                ..
            } if consumer_count > 0
        )
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum LegacyQueueDeleteOutcome {
    Deleted { message_count: u32 },
    Absent,
    InUse,
}

pub async fn inspect_legacy_queue(
    connection: &Connection,
    queue: LegacyQueue,
) -> Result<LegacyQueueState, RabbitMqError> {
    let channel = connection.create_channel().await.map_err(transport_error)?;
    match channel
        .queue_declare(
            ShortString::from(queue.name()),
            QueueDeclareOptions {
                passive: true,
                ..QueueDeclareOptions::default()
            },
            FieldTable::default(),
        )
        .await
    {
        Ok(declared) => Ok(LegacyQueueState::Present {
            message_count: declared.message_count(),
            consumer_count: declared.consumer_count(),
        }),
        Err(error) if is_amqp_soft_error(&error, &AMQPSoftError::NOTFOUND) => {
            Ok(LegacyQueueState::Absent)
        }
        Err(error) => Err(transport_error(error)),
    }
}

pub async fn delete_legacy_queue_if_unused(
    connection: &Connection,
    queue: LegacyQueue,
) -> Result<LegacyQueueDeleteOutcome, RabbitMqError> {
    let channel = connection.create_channel().await.map_err(transport_error)?;
    match channel
        .queue_delete(
            ShortString::from(queue.name()),
            QueueDeleteOptions {
                if_unused: true,
                if_empty: false,
                nowait: false,
            },
        )
        .await
    {
        Ok(message_count) => Ok(LegacyQueueDeleteOutcome::Deleted { message_count }),
        Err(error) if is_amqp_soft_error(&error, &AMQPSoftError::NOTFOUND) => {
            Ok(LegacyQueueDeleteOutcome::Absent)
        }
        Err(error) if is_amqp_soft_error(&error, &AMQPSoftError::PRECONDITIONFAILED) => {
            Ok(LegacyQueueDeleteOutcome::InUse)
        }
        Err(error) => Err(transport_error(error)),
    }
}

fn is_amqp_soft_error(error: &LapinError, expected: &AMQPSoftError) -> bool {
    matches!(
        error.kind(),
        ErrorKind::ProtocolError(protocol_error)
            if matches!(
                protocol_error.kind(),
                AMQPErrorKind::Soft(kind) if *kind == *expected
            )
    )
}

fn transport_error(error: impl std::fmt::Display) -> RabbitMqError {
    RabbitMqError::Transport(error.to_string())
}

#[cfg(test)]
mod tests {
    use lapin::Error as LapinError;
    use lapin::ErrorKind;
    use lapin::protocol::{AMQPError, AMQPErrorKind, AMQPSoftError};
    use lapin::types::ShortString;

    use crate::constant::{
        CONFIG_REFRESH_QUEUE, CONFIG_REFRESH_RETRY_QUEUE, SESSION_REVOKED_QUEUE,
    };

    use super::{LegacyQueue, LegacyQueueState, is_amqp_soft_error};

    #[test]
    fn legacy_queue_names_are_the_removed_shared_queues() {
        assert_eq!(
            LegacyQueue::ALL.map(LegacyQueue::name),
            [
                CONFIG_REFRESH_QUEUE,
                SESSION_REVOKED_QUEUE,
                "brainid.config.refresh.retry",
            ]
        );
        assert_eq!(LegacyQueue::ConfigRefresh.name(), CONFIG_REFRESH_QUEUE);
        assert_eq!(LegacyQueue::SessionRevoked.name(), SESSION_REVOKED_QUEUE);
        assert_ne!(
            LegacyQueue::ConfigRefreshRetry.name(),
            CONFIG_REFRESH_RETRY_QUEUE
        );
        assert_eq!(
            CONFIG_REFRESH_RETRY_QUEUE,
            "brainid.config.refresh.retry.broadcast"
        );
    }

    #[test]
    fn queue_state_reports_consumers_only_when_the_queue_is_present() {
        assert!(!LegacyQueueState::Absent.has_consumers());
        assert!(
            !LegacyQueueState::Present {
                message_count: 10,
                consumer_count: 0,
            }
            .has_consumers()
        );
        assert!(
            LegacyQueueState::Present {
                message_count: 0,
                consumer_count: 2,
            }
            .has_consumers()
        );
    }

    fn protocol_error(kind: AMQPSoftError) -> LapinError {
        LapinError::from(ErrorKind::ProtocolError(AMQPError::new(
            AMQPErrorKind::Soft(kind),
            ShortString::from("test"),
        )))
    }

    #[test]
    fn classifies_expected_rabbitmq_protocol_errors() {
        let missing = protocol_error(AMQPSoftError::NOTFOUND);
        assert!(is_amqp_soft_error(&missing, &AMQPSoftError::NOTFOUND));
        assert!(!is_amqp_soft_error(
            &missing,
            &AMQPSoftError::PRECONDITIONFAILED
        ));
        let in_use = protocol_error(AMQPSoftError::PRECONDITIONFAILED);
        assert!(is_amqp_soft_error(
            &in_use,
            &AMQPSoftError::PRECONDITIONFAILED
        ));
        assert!(!is_amqp_soft_error(&in_use, &AMQPSoftError::NOTFOUND));
        assert!(!is_amqp_soft_error(
            &LapinError::from(ErrorKind::ChannelsLimitReached),
            &AMQPSoftError::NOTFOUND
        ));
    }
}
