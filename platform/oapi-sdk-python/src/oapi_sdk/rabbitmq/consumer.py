"""Optional RabbitMQ logout notification consumer (requires pika)."""

from __future__ import annotations

import threading
from typing import Any, Optional

from ..errors import InvalidMessage, InvalidRequest, InvalidToken, ServerError, StorageError
from ..models import LogoutMessageResult


class RabbitMQLogoutConsumer:
    """Consumes logout+jwt notifications from RabbitMQ with ack/nack policy."""

    def __init__(
        self,
        auth: Any,
        *,
        exchange: Optional[str] = None,
        routing_key: Optional[str] = None,
        queue: Optional[str] = None,
        prefetch_count: int = 1,
    ) -> None:
        self.auth = auth
        config = auth.config
        self.url = config.rabbitmq_url
        self.exchange = exchange or config.rabbitmq_exchange
        self.routing_key = routing_key or config.rabbitmq_routing_key
        self.queue = queue or config.rabbitmq_queue
        self.prefetch_count = prefetch_count
        self._lock = threading.Lock()
        self._connection: Any = None
        self._channel: Any = None
        self._thread: Optional[threading.Thread] = None
        self._stopping = threading.Event()

    @staticmethod
    def _import_pika() -> Any:
        try:
            import pika  # type: ignore
        except ImportError:
            raise RuntimeError(
                "pika is required for the RabbitMQ consumer; "
                "install with: pip install 'oapi-sdk-python[rabbitmq]'"
            ) from None
        return pika

    def dispatch_body(self, body: Any) -> str:
        try:
            self.auth.handle_logout_message(body)
            return "ack"
        except (InvalidMessage, InvalidRequest, InvalidToken):
            return "ack"
        except (ServerError, StorageError):
            return "nack_requeue"
        except Exception:
            return "nack_requeue"

    def handle_message(self, channel: Any, method: Any, properties: Any, body: Any) -> None:
        decision = self.dispatch_body(body)
        try:
            if decision == "ack":
                channel.basic_ack(delivery_tag=method.delivery_tag)
            else:
                channel.basic_nack(delivery_tag=method.delivery_tag, requeue=True)
        except Exception:
            pass

    def _declare_and_consume(self, pika_module: Any) -> None:
        if not self.url:
            raise RuntimeError("rabbitmq_url is not configured")
        parameters = pika_module.URLParameters(self.url)
        connection = pika_module.BlockingConnection(parameters)
        channel = connection.channel()
        channel.exchange_declare(
            exchange=self.exchange, exchange_type="topic", durable=True
        )
        channel.queue_declare(queue=self.queue, durable=True)
        channel.queue_bind(
            queue=self.queue, exchange=self.exchange, routing_key=self.routing_key
        )
        channel.basic_qos(prefetch_count=self.prefetch_count)
        channel.basic_consume(
            queue=self.queue,
            on_message_callback=self.handle_message,
            auto_ack=False,
        )
        with self._lock:
            self._connection = connection
            self._channel = channel
        try:
            channel.start_consuming()
        finally:
            with self._lock:
                self._connection = None
                self._channel = None
            try:
                connection.close()
            except Exception:
                pass

    def start(self) -> None:
        if not self.url:
            raise RuntimeError("rabbitmq_url is not configured")
        pika_module = self._import_pika()
        self._stopping.clear()
        self._declare_and_consume(pika_module)

    def start_background(self) -> "RabbitMQLogoutConsumer":
        if not self.url:
            raise RuntimeError("rabbitmq_url is not configured")
        pika_module = self._import_pika()
        self._stopping.clear()
        thread = threading.Thread(
            target=self._declare_and_consume,
            args=(pika_module,),
            name="oapi-rabbitmq-consumer",
            daemon=True,
        )
        self._thread = thread
        thread.start()
        return self

    def stop(self) -> None:
        self._stopping.set()
        with self._lock:
            connection = self._connection
            channel = self._channel
        if connection is not None and channel is not None:
            try:
                connection.add_callback_threadsafe(channel.stop_consuming)
            except Exception:
                pass
        if connection is not None:
            try:
                connection.close()
            except Exception:
                pass

    def join(self, timeout: Optional[float] = None) -> None:
        thread = self._thread
        if thread is not None:
            thread.join(timeout)
        self._thread = None

    @property
    def is_alive(self) -> bool:
        thread = self._thread
        return bool(thread is not None and thread.is_alive())


def start_rabbitmq_consumer(
    auth: Any,
    *,
    background: bool = True,
    exchange: Optional[str] = None,
    routing_key: Optional[str] = None,
    queue: Optional[str] = None,
    prefetch_count: int = 1,
) -> RabbitMQLogoutConsumer:
    consumer = RabbitMQLogoutConsumer(
        auth,
        exchange=exchange,
        routing_key=routing_key,
        queue=queue,
        prefetch_count=prefetch_count,
    )
    if not consumer.url:
        raise RuntimeError("rabbitmq_url is not configured")
    if background:
        consumer.start_background()
        return consumer
    consumer.start()
    return consumer


def handle_logout_message(auth: Any, payload: Any, now: Optional[float] = None) -> LogoutMessageResult:
    return auth.handle_logout_message(payload, now=now)
