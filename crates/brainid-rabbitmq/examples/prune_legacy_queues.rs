use std::process::ExitCode;
use std::time::Duration;

use brainid_rabbitmq::config::RabbitMqConfig;
use brainid_rabbitmq::legacy::{
    LegacyQueue, LegacyQueueDeleteOutcome, LegacyQueueState, delete_legacy_queue_if_unused,
    inspect_legacy_queue,
};
use lapin::{Connection, ConnectionProperties};

const CONNECT_TIMEOUT: Duration = Duration::from_secs(10);
const USAGE: &str = "\
Usage: cargo run -p brainid-rabbitmq --example prune_legacy_queues -- [--apply]

Reads the standard BRAINID_RABBITMQ_* connection settings.
Without flags the command only inspects the legacy queues and changes nothing.
--apply deletes only legacy queues that have no consumers.

Exit status:
  0  completed; in --apply mode every existing legacy queue was deleted or absent
  1  connection, inspection or deletion failed, or queues were kept due to consumers
  2  invalid arguments";

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
enum Mode {
    DryRun,
    Apply,
}

#[derive(Debug, Default)]
struct Summary {
    would_delete: u32,
    deleted: u32,
    kept: u32,
    absent: u32,
    failed: u32,
}

#[tokio::main(flavor = "current_thread")]
async fn main() -> ExitCode {
    match parse_mode() {
        Ok(Some(mode)) => match run(mode).await {
            Ok(code) => code,
            Err(error) => {
                eprintln!("{error}");
                ExitCode::from(1)
            }
        },
        Ok(None) => ExitCode::SUCCESS,
        Err(error) => {
            eprintln!("{error}");
            ExitCode::from(2)
        }
    }
}

fn parse_mode() -> Result<Option<Mode>, String> {
    let mut mode = Mode::DryRun;
    for argument in std::env::args().skip(1) {
        match argument.as_str() {
            "--apply" => mode = Mode::Apply,
            "-h" | "--help" => {
                println!("{USAGE}");
                return Ok(None);
            }
            other => return Err(format!("unknown argument: {other}\n\n{USAGE}")),
        }
    }
    Ok(Some(mode))
}

async fn run(mode: Mode) -> Result<ExitCode, String> {
    if let Err(error) = brainid_support::config::init() {
        return Err(format!(
            "cannot load BrainID default configuration: {error}"
        ));
    }
    let config = RabbitMqConfig::from_env_if_configured()
        .map_err(|error| error.to_string())?
        .ok_or_else(|| {
            "RabbitMQ is not configured; set the BRAINID_RABBITMQ_* environment variables"
                .to_string()
        })?;
    let connected = tokio::time::timeout(
        CONNECT_TIMEOUT,
        Connection::connect(&config.amqp_uri(), ConnectionProperties::default()),
    )
    .await;
    let connection = match connected {
        Ok(Ok(connection)) => connection,
        Ok(Err(error)) => return Err(format!("cannot connect to RabbitMQ: {error}")),
        Err(_) => return Err("timed out connecting to RabbitMQ".to_string()),
    };
    let mode_label = match mode {
        Mode::DryRun => "dry-run",
        Mode::Apply => "apply",
    };
    println!("mode={mode_label} vhost={}", config.virtual_host);
    if mode == Mode::DryRun {
        println!("dry run: nothing is deleted; pass --apply to delete eligible legacy queues");
    }
    let mut summary = Summary::default();
    for queue in LegacyQueue::ALL {
        let name = queue.name();
        let state = match inspect_legacy_queue(&connection, queue).await {
            Ok(state) => state,
            Err(error) => {
                eprintln!("{name}: inspect failed: {error}");
                summary.failed += 1;
                continue;
            }
        };
        match state {
            LegacyQueueState::Absent => {
                println!("{name}: absent");
                summary.absent += 1;
            }
            LegacyQueueState::Present {
                message_count,
                consumer_count,
            } if state.has_consumers() => {
                println!(
                    "{name}: messages={message_count} consumers={consumer_count} action=keep (consumers present)"
                );
                summary.kept += 1;
            }
            LegacyQueueState::Present {
                message_count,
                consumer_count,
            } => {
                if mode == Mode::DryRun {
                    println!(
                        "{name}: messages={message_count} consumers={consumer_count} action=would-delete"
                    );
                    summary.would_delete += 1;
                } else {
                    match delete_legacy_queue_if_unused(&connection, queue).await {
                        Ok(LegacyQueueDeleteOutcome::Deleted {
                            message_count: deleted_messages,
                        }) => {
                            println!(
                                "{name}: messages={message_count} consumers={consumer_count} action=deleted messages_deleted={deleted_messages}"
                            );
                            summary.deleted += 1;
                        }
                        Ok(LegacyQueueDeleteOutcome::Absent) => {
                            println!("{name}: absent");
                            summary.absent += 1;
                        }
                        Ok(LegacyQueueDeleteOutcome::InUse) => {
                            println!(
                                "{name}: messages={message_count} consumers={consumer_count} action=keep (consumer appeared before delete)"
                            );
                            summary.kept += 1;
                        }
                        Err(error) => {
                            eprintln!("{name}: delete failed: {error}");
                            summary.failed += 1;
                        }
                    }
                }
            }
        }
    }
    if mode == Mode::DryRun {
        println!(
            "summary: mode=dry-run would_delete={} kept_with_consumers={} absent={} failed={}",
            summary.would_delete, summary.kept, summary.absent, summary.failed
        );
    } else {
        println!(
            "summary: mode=apply deleted={} kept_with_consumers={} absent={} failed={}",
            summary.deleted, summary.kept, summary.absent, summary.failed
        );
    }
    if summary.failed > 0 {
        return Ok(ExitCode::from(1));
    }
    if mode == Mode::Apply && summary.kept > 0 {
        eprintln!(
            "some legacy queues were left untouched because they still have consumers; rerun --apply after all 0.1.9 instances have stopped"
        );
        return Ok(ExitCode::from(1));
    }
    Ok(ExitCode::SUCCESS)
}
