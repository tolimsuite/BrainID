"""RabbitMQ consumer exports."""

from .consumer import (
    RabbitMQLogoutConsumer,
    handle_logout_message,
    start_rabbitmq_consumer,
)

RabbitMQConsumer = RabbitMQLogoutConsumer

__all__ = [
    "RabbitMQLogoutConsumer",
    "RabbitMQConsumer",
    "start_rabbitmq_consumer",
    "handle_logout_message",
]
