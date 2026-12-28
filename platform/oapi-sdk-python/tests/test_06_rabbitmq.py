import json
import os
import sys
import unittest
from unittest import mock

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import support
from support import (
    APP_CODE,
    BASE_NOW,
    CLIENT_ID,
    CLIENT_SECRET,
    DROP,
    KEY1,
    KEY2,
    MockServer,
    install_jwks_routes,
    jwks_document,
    make_config,
    make_logout_token,
    make_session,
)

from oapi_sdk import (
    BrainIDAuth,
    InvalidMessage,
    InvalidToken,
    LogoutKind,
    RabbitMQLogoutConsumer,
    ServerError,
    compute_test_proof,
    handle_logout_message,
    start_rabbitmq_consumer,
)


class FakeChannel:
    def __init__(self):
        self.acks = []
        self.nacks = []

    def basic_ack(self, delivery_tag):
        self.acks.append(delivery_tag)

    def basic_nack(self, delivery_tag, requeue=False):
        self.nacks.append((delivery_tag, requeue))


class FakeMethod:
    def __init__(self, delivery_tag=1):
        self.delivery_tag = delivery_tag


class RabbitMQMessageTests(unittest.TestCase):
    def setUp(self):
        self.server = MockServer()
        install_jwks_routes(self.server, app_code=APP_CODE)
        self.config = make_config(self.server, revocation_ttl_seconds=3600)
        self.clock = support.FakeClock(BASE_NOW)
        self.auth = BrainIDAuth(self.config, clock=self.clock)
        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1"), now=BASE_NOW
        )
        self.auth.session_store.save(
            make_session("s2", subject="user-1", sid="sid-2"), now=BASE_NOW
        )
        self.auth.session_store.save(
            make_session("s3", subject="user-2", sid="sid-3"), now=BASE_NOW
        )

    def tearDown(self):
        self.server.close()

    def make_payload(self, token, **overrides):
        data = {
            "appId": "app-1",
            "clientId": CLIENT_ID,
            "token": token,
            "jwksUri": "",
        }
        for key, value in overrides.items():
            if value is DROP:
                data.pop(key, None)
            else:
                data[key] = value
        return data

    def test_valid_message_processed_as_bytes_str_and_dict(self):
        token = make_logout_token(jti="rmq-jti-1", sid="sid-1")
        payload = self.make_payload(token)
        result = self.auth.handle_logout_message(json.dumps(payload).encode("utf-8"))
        self.assertTrue(result.handled)
        self.assertIsNone(result.ignored_reason)
        self.assertEqual(result.outcome.kind, LogoutKind.OK)
        self.assertEqual(result.deleted_sessions, 1)
        self.assertFalse(result.duplicate)
        self.assertFalse(result.test)
        self.assertIsNone(result.proof)
        self.assertIsNone(self.auth.session_store.get("s1", now=BASE_NOW))
        self.assertIsNotNone(self.auth.session_store.get("s2", now=BASE_NOW))

        # Duplicate jti over JSON string payload.
        dup = self.auth.handle_logout_message(json.dumps(payload))
        self.assertTrue(dup.handled)
        self.assertTrue(dup.duplicate)
        self.assertEqual(dup.outcome.kind, LogoutKind.DUPLICATE)

        # Mapping payload with a new jti and sub-only deletion.
        token2 = make_logout_token(jti="rmq-jti-2", sid=DROP, sub="user-1")
        result2 = handle_logout_message(
            self.auth, self.make_payload(token2), now=BASE_NOW
        )
        self.assertTrue(result2.handled)
        self.assertEqual(result2.deleted_sessions, 1)
        self.assertIsNone(self.auth.session_store.get("s2", now=BASE_NOW))
        self.assertIsNotNone(self.auth.session_store.get("s3", now=BASE_NOW))

    def test_test_challenge_message(self):
        token = make_logout_token(jti="challenge-jti", brainid_test=True, sid="sid-1")
        result = self.auth.handle_logout_message(self.make_payload(token))
        self.assertTrue(result.handled)
        self.assertTrue(result.test)
        self.assertEqual(result.outcome.kind, LogoutKind.TEST_CHALLENGE)
        self.assertEqual(result.proof, compute_test_proof("challenge-jti", CLIENT_SECRET))
        self.assertEqual(result.deleted_sessions, 0)
        self.assertIsNotNone(self.auth.session_store.get("s1", now=BASE_NOW))

    def test_client_id_mismatch_ignored_without_processing_token(self):
        token = make_logout_token(sid="sid-1")
        for overrides in (
            {"clientId": "other-client"},
            {"clientId": DROP},
            {"clientId": None},
            {"clientId": 123},
        ):
            with self.subTest(overrides=overrides):
                payload = self.make_payload("invalid-token-do-not-process", **overrides)
                result = self.auth.handle_logout_message(payload)
                self.assertFalse(result.handled)
                self.assertEqual(result.ignored_reason, "client_id_mismatch")
                self.assertIsNone(result.outcome)
                self.assertEqual(result.deleted_sessions, 0)
                self.assertIsNone(result.kind)
                self.assertIsNotNone(self.auth.session_store.get("s1", now=BASE_NOW))

    def test_app_id_filtering(self):
        config = make_config(self.server, app_id="app-1")
        auth = BrainIDAuth(config, clock=self.clock)
        auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1"), now=BASE_NOW
        )
        token = make_logout_token(jti="app-filter-jti", sid="sid-1")
        mismatch = auth.handle_logout_message(
            self.make_payload(token, appId="app-2", clientId=CLIENT_ID)
        )
        self.assertFalse(mismatch.handled)
        self.assertEqual(mismatch.ignored_reason, "app_id_mismatch")
        self.assertIsNotNone(auth.session_store.get("s1", now=BASE_NOW))

        # Missing appId is not filtered.
        no_app = auth.handle_logout_message(
            self.make_payload(token, appId=DROP, clientId=CLIENT_ID)
        )
        self.assertTrue(no_app.handled)
        self.assertEqual(no_app.deleted_sessions, 1)

        # No app_id configured: any appId is accepted.
        auth2 = BrainIDAuth(make_config(self.server), clock=self.clock)
        token2 = make_logout_token(jti="app-filter-jti-2", sid="sid-1")
        accepted = auth2.handle_logout_message(
            self.make_payload(token2, appId="whatever")
        )
        self.assertTrue(accepted.handled)

        # Matching appId accepted.
        auth3 = BrainIDAuth(make_config(self.server, app_id="app-1"), clock=self.clock)
        token3 = make_logout_token(jti="app-filter-jti-3", sid="sid-1")
        matched = auth3.handle_logout_message(
            self.make_payload(token3, appId="app-1")
        )
        self.assertTrue(matched.handled)

    def test_invalid_messages_raise_invalid_message(self):
        invalid_payloads = [
            b"{not-json",
            "{not-json",
            b"\xff\xfe",
            "[]",
            "123",
            json.dumps({"clientId": CLIENT_ID}),
            json.dumps({"clientId": CLIENT_ID, "token": ""}),
            json.dumps({"clientId": CLIENT_ID, "token": "   "}),
            json.dumps({"clientId": CLIENT_ID, "token": 123}),
            json.dumps([]),
            123,
            None,
        ]
        for payload in invalid_payloads:
            with self.subTest(payload=payload):
                with self.assertRaises(InvalidMessage):
                    self.auth.handle_logout_message(payload, now=BASE_NOW)

    def test_invalid_token_in_message_raises_invalid_token(self):
        token = make_logout_token(key=KEY2, kid="key1", jti="bad-sig")
        with self.assertRaises(InvalidToken):
            self.auth.handle_logout_message(
                self.make_payload(token), now=BASE_NOW
            )

    def test_message_jwks_uri_override_used_when_not_explicit(self):
        self.server.route(
            "GET", "/alt-jwks", lambda _req: (200, {}, jwks_document((KEY2, "key2")))
        )
        self.server.clear_requests()
        token = make_logout_token(key=KEY2, kid="key2", jti="alt-jti", sid="sid-1")
        payload = self.make_payload(
            token, jwksUri=self.server.base_url + "/alt-jwks"
        )
        result = self.auth.handle_logout_message(payload, now=BASE_NOW)
        self.assertTrue(result.handled)
        self.assertEqual(result.deleted_sessions, 1)
        self.assertGreaterEqual(len(self.server.requests_for("/alt-jwks")), 1)
        self.assertEqual(len(self.server.requests_for("/connect/jwks")), 0)

    def test_explicit_logout_jwks_uri_wins_over_message_override(self):
        self.server.route(
            "GET", "/explicit-jwks", lambda _req: (200, {}, jwks_document((KEY1, "key1")))
        )
        self.server.route(
            "GET", "/alt-jwks", lambda _req: (200, {}, jwks_document((KEY2, "key2")))
        )
        self.server.clear_requests()
        config = make_config(
            self.server, logout_jwks_uri=self.server.base_url + "/explicit-jwks"
        )
        auth = BrainIDAuth(config, clock=self.clock)
        token = make_logout_token(key=KEY1, kid="key1", jti="explicit-jti", sid="sid-1")
        payload = self.make_payload(
            token, jwksUri=self.server.base_url + "/alt-jwks"
        )
        result = auth.handle_logout_message(payload, now=BASE_NOW)
        self.assertTrue(result.handled)
        self.assertGreaterEqual(len(self.server.requests_for("/explicit-jwks")), 1)
        self.assertEqual(len(self.server.requests_for("/alt-jwks")), 0)

    def test_empty_or_missing_jwks_uri_falls_back_to_default(self):
        for jwks_uri in ("", None, DROP):
            with self.subTest(jwks_uri=jwks_uri):
                auth = BrainIDAuth(make_config(self.server), clock=self.clock)
                token = make_logout_token(jti="fallback-jti", sid="sid-1")
                result = auth.handle_logout_message(
                    self.make_payload(token, jwksUri=jwks_uri), now=BASE_NOW
                )
                self.assertTrue(result.handled)

    def test_jwks_server_failure_raises_server_error(self):
        self.server.route(
            "GET", "/connect/jwks", lambda _req: (500, {}, {"error": "down"})
        )
        token = make_logout_token(jti="server-error-jti")
        with self.assertRaises(ServerError):
            self.auth.handle_logout_message(
                self.make_payload(token), now=BASE_NOW
            )


class RabbitMQConsumerPolicyTests(unittest.TestCase):
    def setUp(self):
        self.server = MockServer()
        install_jwks_routes(self.server, app_code=APP_CODE)
        self.config = make_config(
            self.server, rabbitmq_url="amqp://guest:guest@127.0.0.1:5672/%2F"
        )
        self.clock = support.FakeClock(BASE_NOW)
        self.auth = BrainIDAuth(self.config, clock=self.clock)
        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1"), now=BASE_NOW
        )
        self.consumer = RabbitMQLogoutConsumer(self.auth)
        self.assertEqual(self.consumer.exchange, "brainid.events")
        self.assertEqual(self.consumer.routing_key, "brainid.logout.notification")
        self.assertEqual(self.consumer.queue, f"brainid.logout.{APP_CODE}")

    def tearDown(self):
        self.server.close()

    def _deliver(self, body):
        channel = FakeChannel()
        method = FakeMethod(7)
        self.consumer.handle_message(channel, method, None, body)
        return channel

    def test_ack_on_success_ignored_and_permanent_errors(self):
        token = make_logout_token(jti="ack-jti", sid="sid-1")
        good = json.dumps(
            {"clientId": CLIENT_ID, "token": token, "appId": "app-1"}
        ).encode()
        channel = self._deliver(good)
        self.assertEqual(channel.acks, [7])
        self.assertEqual(channel.nacks, [])

        ignored = json.dumps({"clientId": "other", "token": "bad"}).encode()
        channel = self._deliver(ignored)
        self.assertEqual(channel.acks, [7])
        self.assertEqual(channel.nacks, [])

        invalid_message = b"{broken"
        channel = self._deliver(invalid_message)
        self.assertEqual(channel.acks, [7])
        self.assertEqual(channel.nacks, [])

        invalid_token = json.dumps(
            {"clientId": CLIENT_ID, "token": "not-a-jwt"}
        ).encode()
        channel = self._deliver(invalid_token)
        self.assertEqual(channel.acks, [7])
        self.assertEqual(channel.nacks, [])

    def test_nack_requeue_on_server_error(self):
        self.server.route(
            "GET", "/connect/jwks", lambda _req: (500, {}, {"error": "down"})
        )
        token = make_logout_token(jti="nack-jti")
        body = json.dumps({"clientId": CLIENT_ID, "token": token}).encode()
        channel = self._deliver(body)
        self.assertEqual(channel.acks, [])
        self.assertEqual(channel.nacks, [(7, True)])

    def test_dispatch_body_decisions(self):
        self.assertEqual(
            self.consumer.dispatch_body(b"bad"), "ack"
        )
        token = make_logout_token(jti="dispatch-jti", sid="sid-1")
        good = json.dumps({"clientId": CLIENT_ID, "token": token}).encode()
        self.assertEqual(self.consumer.dispatch_body(good), "ack")

    def test_start_consumer_requires_url_and_pika(self):
        no_url_auth = BrainIDAuth(make_config(self.server), clock=self.clock)
        with self.assertRaises(RuntimeError) as ctx:
            start_rabbitmq_consumer(no_url_auth)
        self.assertIn("rabbitmq_url", str(ctx.exception))

        with mock.patch.dict(sys.modules, {"pika": None}):
            with self.assertRaises(RuntimeError) as ctx2:
                start_rabbitmq_consumer(self.auth)
            self.assertIn("pika", str(ctx2.exception))
            with self.assertRaises(RuntimeError) as ctx3:
                self.auth.start_rabbitmq_consumer()
            self.assertIn("pika", str(ctx3.exception))

    def test_consumer_custom_topology_overrides(self):
        consumer = RabbitMQLogoutConsumer(
            self.auth,
            exchange="ex",
            routing_key="rk",
            queue="q",
            prefetch_count=5,
        )
        self.assertEqual(consumer.exchange, "ex")
        self.assertEqual(consumer.routing_key, "rk")
        self.assertEqual(consumer.queue, "q")
        self.assertEqual(consumer.prefetch_count, 5)
        self.assertFalse(consumer.is_alive)

    def test_consumer_constructed_without_rabbitmq_url(self):
        auth = BrainIDAuth(make_config(self.server), clock=self.clock)
        consumer = RabbitMQLogoutConsumer(auth)
        self.assertEqual(consumer.url, "")
        with self.assertRaises(RuntimeError):
            consumer.start()
        with self.assertRaises(RuntimeError):
            consumer.start_background()


if __name__ == "__main__":
    unittest.main()
