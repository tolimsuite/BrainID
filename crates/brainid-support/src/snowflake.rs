use std::fmt;
use std::time::{SystemTime, UNIX_EPOCH};

use crate::i18n::Messages;

const NODE_ID_BITS: i64 = 10;
const SEQUENCE_BITS: i64 = 12;
const MAX_NODE_ID: i64 = (1 << NODE_ID_BITS) - 1;
const MAX_SEQUENCE: i64 = (1 << SEQUENCE_BITS) - 1;
pub const DEFAULT_CUSTOM_EPOCH: i64 = 1_420_070_400_000;

#[derive(Debug, Clone, Copy, PartialEq, Eq, thiserror::Error)]
pub enum SnowflakeError {
    #[error("{}", Messages::get("error.support.snowflake.node_id_out_of_range", &["0".to_string(), MAX_NODE_ID.to_string()]))]
    NodeIdOutOfRange,
    #[error("{}", Messages::get0("error.support.snowflake.invalid_system_clock"))]
    InvalidSystemClock,
}

#[derive(Debug, Clone)]
pub struct Snowflake {
    node_id: i64,
    custom_epoch: i64,
    last_timestamp: i64,
    sequence: i64,
}

impl Snowflake {
    pub fn new(node_id: i64, custom_epoch: i64) -> Result<Self, SnowflakeError> {
        if !(0..=MAX_NODE_ID).contains(&node_id) {
            return Err(SnowflakeError::NodeIdOutOfRange);
        }
        Ok(Self {
            node_id,
            custom_epoch,
            last_timestamp: -1,
            sequence: 0,
        })
    }

    pub fn with_node_id(node_id: i64) -> Result<Self, SnowflakeError> {
        Self::new(node_id, DEFAULT_CUSTOM_EPOCH)
    }

    pub fn with_generated_node_id() -> Self {
        let node_id = i64::from(rand::random::<i32>()) & MAX_NODE_ID;
        Self {
            node_id,
            custom_epoch: DEFAULT_CUSTOM_EPOCH,
            last_timestamp: -1,
            sequence: 0,
        }
    }

    pub fn node_id(&self) -> i64 {
        self.node_id
    }

    pub fn custom_epoch(&self) -> i64 {
        self.custom_epoch
    }

    pub fn next_id(&mut self) -> Result<i64, SnowflakeError> {
        let now = now_millis()?;
        self.next_id_at(now)
    }

    fn next_id_at(&mut self, current_millis: i64) -> Result<i64, SnowflakeError> {
        let mut current_timestamp = current_millis - self.custom_epoch;
        if current_timestamp < self.last_timestamp {
            return Err(SnowflakeError::InvalidSystemClock);
        }
        if current_timestamp == self.last_timestamp {
            self.sequence = (self.sequence + 1) & MAX_SEQUENCE;
            if self.sequence == 0 {
                current_timestamp = self.wait_next_millis(current_timestamp)?;
            }
        } else {
            self.sequence = 0;
        }
        self.last_timestamp = current_timestamp;
        Ok((current_timestamp << (NODE_ID_BITS + SEQUENCE_BITS))
            | (self.node_id << SEQUENCE_BITS)
            | self.sequence)
    }

    fn wait_next_millis(&self, mut current_timestamp: i64) -> Result<i64, SnowflakeError> {
        while current_timestamp == self.last_timestamp {
            current_timestamp = now_millis()? - self.custom_epoch;
        }
        Ok(current_timestamp)
    }

    pub fn parse(&self, id: i64) -> (i64, i64, i64) {
        let mask_node_id = ((1 << NODE_ID_BITS) - 1) << SEQUENCE_BITS;
        let mask_sequence = (1 << SEQUENCE_BITS) - 1;
        let timestamp = (id >> (NODE_ID_BITS + SEQUENCE_BITS)) + self.custom_epoch;
        let node_id = (id & mask_node_id) >> SEQUENCE_BITS;
        let sequence = id & mask_sequence;
        (timestamp, node_id, sequence)
    }
}

impl Default for Snowflake {
    fn default() -> Self {
        Self::with_generated_node_id()
    }
}

impl fmt::Display for Snowflake {
    fn fmt(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(
            formatter,
            "Snowflake Settings [EPOCH_BITS=41, NODE_ID_BITS={NODE_ID_BITS}, SEQUENCE_BITS={SEQUENCE_BITS}, CUSTOM_EPOCH={}, NodeId={}]",
            self.custom_epoch, self.node_id
        )
    }
}

fn now_millis() -> Result<i64, SnowflakeError> {
    let duration = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map_err(|_| SnowflakeError::InvalidSystemClock)?;
    i64::try_from(duration.as_millis()).map_err(|_| SnowflakeError::InvalidSystemClock)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rejects_node_id_out_of_range() {
        assert_eq!(
            Snowflake::new(-1, DEFAULT_CUSTOM_EPOCH).unwrap_err(),
            SnowflakeError::NodeIdOutOfRange
        );
        assert_eq!(
            Snowflake::new(1024, DEFAULT_CUSTOM_EPOCH).unwrap_err(),
            SnowflakeError::NodeIdOutOfRange
        );
        assert!(Snowflake::with_node_id(1023).is_ok());
    }

    #[test]
    fn generates_and_parses_ids() {
        let mut snowflake = Snowflake::with_node_id(7).unwrap();
        let first = snowflake.next_id().unwrap();
        let second = snowflake.next_id().unwrap();
        assert!(second > first);
        let (_, node_id, _) = snowflake.parse(second);
        assert_eq!(node_id, 7);
    }

    #[test]
    fn increments_sequence_within_the_same_millisecond() {
        let mut snowflake = Snowflake::new(7, 1_600_000_000_000).unwrap();
        let first = snowflake.next_id_at(1_600_000_000_123).unwrap();
        let second = snowflake.next_id_at(1_600_000_000_123).unwrap();
        let (timestamp, node_id, sequence) = snowflake.parse(first);
        assert_eq!(timestamp, 1_600_000_000_123);
        assert_eq!(node_id, 7);
        assert_eq!(sequence, 0);
        let (_, _, second_sequence) = snowflake.parse(second);
        assert_eq!(second_sequence, 1);
    }

    #[test]
    fn rejects_a_clock_moving_backwards() {
        let mut snowflake = Snowflake::new(1, 1_600_000_000_000).unwrap();
        snowflake.next_id_at(1_600_000_000_500).unwrap();
        assert_eq!(
            snowflake.next_id_at(1_600_000_000_400).unwrap_err(),
            SnowflakeError::InvalidSystemClock
        );
    }

    #[test]
    fn default_generates_a_valid_node_id() {
        let snowflake = Snowflake::default();
        assert!((0..=MAX_NODE_ID).contains(&snowflake.node_id()));
        assert_eq!(snowflake.custom_epoch(), DEFAULT_CUSTOM_EPOCH);
        assert!(snowflake.to_string().contains("NODE_ID_BITS=10"));
    }
}
