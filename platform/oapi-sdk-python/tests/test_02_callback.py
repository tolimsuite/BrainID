import base64
import json
import os
import re
import sys
import unittest
import uuid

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
    PeekPendingStore,
    install_jwks_routes,
    make_config,
    make_id_token,
    make_session,
    token_response,
)

from oapi_sdk import BrainIDAuth
from oapi_sdk.errors import InvalidRequest, InvalidToken, TokenExchangeError


class CallbackTests(unittest.TestCase):
    def setUp(self):
        self.server = MockServer()
        install_jwks_routes(self.server)
        self.config = make_config(self.server)
        self.clock = support.FakeClock(BASE_NOW)
        self.pending_store = PeekPendingStore()
        self.auth = BrainIDAuth(
            self.config,
            pending_login_store=self.pending_store,
            clock=self.clock,
        )
        self.token_payload = None
        self.token_status = 200
        self.server.route("POST", f"/connect/{APP_CODE}/token", self._token_handler)

    def tearDown(self):
        self.server.close()

    def _token_handler(self, req):
        if self.token_status != 200:
            return (
                self.token_status,
                {"Content-Type": "application/json"},
                self.token_payload
                if isinstance(self.token_payload, (dict, str))
                else json.dumps(self.token_payload),
            )
        if isinstance(self.token_payload, bytes):
            return 200, {"Content-Type": "application/json"}, self.token_payload
        if isinstance(self.token_payload, str):
            return 200, {"Content-Type": "application/json"}, self.token_payload
        return 200, {"Content-Type": "application/json"}, self.token_payload or {}

    def _begin_login(self, redirect_after=None):
        result = self.auth.start_login(redirect_after, now=BASE_NOW)
        pending = self.pending_store.saved[result["state"]]
        return result["state"], pending

    def _prepare_success(self, redirect_after=None, **id_token_overrides):
        state, pending = self._begin_login(redirect_after)
        id_token = make_id_token(kid="key1", now=BASE_NOW, nonce=pending.nonce, **id_token_overrides)
        self.token_payload = token_response(id_token)
        return state, pending, id_token

    def test_successful_callback_creates_session(self):
        state, pending, id_token = self._prepare_success("/dashboard?tab=1")
        result = self.auth.handle_callback(
            {"code": "auth-code-1", "state": state}, now=BASE_NOW
        )
        self.assertEqual(set(result.keys()), {"session", "redirect_after"})
        self.assertEqual(result["redirect_after"], "/dashboard?tab=1")
        session = result["session"]
        self.assertRegex(
            session.session_id,
            r"^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$",
        )
        self.assertEqual(uuid.UUID(session.session_id).version, 4)
        self.assertEqual(session.subject, "user-1")
        self.assertEqual(session.sid, "sid-1")
        self.assertEqual(session.id_token, id_token)
        self.assertEqual(session.access_token, "access-1")
        self.assertEqual(session.refresh_token, "refresh-1")
        self.assertEqual(session.claims["sub"], "user-1")
        self.assertEqual(session.claims["sid"], "sid-1")
        self.assertEqual(session.created_at, BASE_NOW)
        self.assertEqual(session.last_accessed_at, BASE_NOW)
        self.assertEqual(session.expires_at, BASE_NOW + self.config.session_ttl_seconds)

        stored = self.auth.session_store.get(session.session_id, now=BASE_NOW)
        self.assertIsNotNone(stored)
        self.assertEqual(stored.subject, "user-1")

        # Verify sid/subject indexes.
        other = make_session("session-other", subject="user-1", sid="sid-other", expires_at=BASE_NOW + 1000)
        self.auth.session_store.save(other, now=BASE_NOW)
        self.assertEqual(self.auth.session_store.delete_sessions_by_sid("sid-1", now=BASE_NOW), 1)
        self.assertIsNotNone(self.auth.session_store.get("session-other", now=BASE_NOW))
        self.assertEqual(self.auth.session_store.delete_sessions_by_subject("user-1", now=BASE_NOW), 1)
        self.assertIsNone(self.auth.session_store.get("session-other", now=BASE_NOW))

        # Token exchange request shape.
        token_requests = self.server.requests_for(f"/connect/{APP_CODE}/token")
        self.assertEqual(len(token_requests), 1)
        req = token_requests[0]
        self.assertEqual(req.method, "POST")
        expected_basic = base64.b64encode(
            f"{CLIENT_ID}:{CLIENT_SECRET}".encode("utf-8")
        ).decode("ascii")
        self.assertEqual(req.headers.get("authorization"), f"Basic {expected_basic}")
        self.assertEqual(req.headers.get("content-type"), "application/x-www-form-urlencoded")
        self.assertEqual(req.headers.get("accept"), "application/json")
        form = req.form()
        self.assertEqual(form["grant_type"], "authorization_code")
        self.assertEqual(form["code"], "auth-code-1")
        self.assertEqual(form["redirect_uri"], self.config.redirect_uri)
        self.assertEqual(form["code_verifier"], pending.code_verifier)

        # Pending login was consumed.
        self.auth.token_payload = token_response(make_id_token(now=BASE_NOW, nonce=pending.nonce))
        with self.assertRaises(InvalidRequest):
            self.auth.handle_callback({"code": "auth-code-2", "state": state}, now=BASE_NOW)
        self.assertEqual(len(self.server.requests_for(f"/connect/{APP_CODE}/token")), 1)

    def test_callback_empty_access_token_and_optional_refresh(self):
        state, pending = self._begin_login()
        id_token = make_id_token(now=BASE_NOW, nonce=pending.nonce)
        self.token_payload = {"id_token": id_token, "access_token": "", "expires_in": 100}
        result = self.auth.handle_callback({"code": "c", "state": state}, now=BASE_NOW)
        session = result["session"]
        self.assertEqual(session.access_token, "")
        self.assertIsNone(session.refresh_token)
        self.assertEqual(result["redirect_after"], "/")

    def test_callback_audience_list_containing_client_id(self):
        state, pending = self._begin_login()
        id_token = make_id_token(now=BASE_NOW, nonce=pending.nonce, aud=["other", CLIENT_ID])
        self.token_payload = token_response(id_token)
        result = self.auth.handle_callback({"code": "c", "state": state}, now=BASE_NOW)
        self.assertEqual(result["session"].subject, "user-1")

    def test_callback_error_parameter(self):
        with self.assertRaises(InvalidRequest) as ctx:
            self.auth.handle_callback(
                {"error": "access_denied", "error_description": "user cancelled"}, now=BASE_NOW
            )
        self.assertIn("access_denied", str(ctx.exception))

    def test_callback_missing_code_or_state(self):
        cases = [
            {},
            {"code": "x"},
            {"state": "s"},
            {"code": "", "state": "s"},
            {"code": "x", "state": ""},
        ]
        for params in cases:
            with self.subTest(params=params):
                with self.assertRaises(InvalidRequest):
                    self.auth.handle_callback(params, now=BASE_NOW)

    def test_callback_unknown_state(self):
        with self.assertRaises(InvalidRequest):
            self.auth.handle_callback({"code": "x", "state": "does-not-exist"}, now=BASE_NOW)
        self.assertEqual(self.server.requests_for(f"/connect/{APP_CODE}/token"), [])

    def test_callback_repeated_state(self):
        state, _pending, _id_token = self._prepare_success()
        self.auth.handle_callback({"code": "c", "state": state}, now=BASE_NOW)
        with self.assertRaises(InvalidRequest):
            self.auth.handle_callback({"code": "c", "state": state}, now=BASE_NOW)

    def test_callback_expired_pending_state(self):
        state, _pending = self._begin_login()
        with self.assertRaises(InvalidRequest):
            self.auth.handle_callback(
                {"code": "c", "state": state},
                now=BASE_NOW + self.config.pending_login_ttl_seconds,
            )

    def test_callback_nonce_mismatch(self):
        state, pending = self._begin_login()
        id_token = make_id_token(now=BASE_NOW, nonce="wrong-nonce")
        self.token_payload = token_response(id_token)
        with self.assertRaises(InvalidToken):
            self.auth.handle_callback({"code": "c", "state": state}, now=BASE_NOW)

    def test_callback_missing_nonce(self):
        state, pending = self._begin_login()
        id_token = make_id_token(now=BASE_NOW, nonce=DROP)
        self.token_payload = token_response(id_token)
        with self.assertRaises(InvalidToken):
            self.auth.handle_callback({"code": "c", "state": state}, now=BASE_NOW)

    def test_callback_audience_mismatch(self):
        for aud in ("other-client", ["other-client"], ["other", "another"]):
            with self.subTest(aud=aud):
                self.server.clear_requests()
                state, pending = self._begin_login()
                id_token = make_id_token(now=BASE_NOW, nonce=pending.nonce, aud=aud)
                self.token_payload = token_response(id_token)
                with self.assertRaises(InvalidToken):
                    self.auth.handle_callback({"code": "c", "state": state}, now=BASE_NOW)

    def test_callback_token_time_failures(self):
        cases = [
            {"exp": BASE_NOW - 300},
            {"exp": BASE_NOW - self.config.clock_skew_seconds},
            {"exp": DROP},
            {"exp": "soon"},
            {"iat": BASE_NOW + self.config.clock_skew_seconds + 1},
            {"iat": "now"},
        ]
        for overrides in cases:
            with self.subTest(overrides=overrides):
                state, pending = self._begin_login()
                id_token = make_id_token(
                    now=BASE_NOW, nonce=pending.nonce, **overrides
                )
                self.token_payload = token_response(id_token)
                with self.assertRaises(InvalidToken):
                    self.auth.handle_callback({"code": "c", "state": state}, now=BASE_NOW)

    def test_callback_token_iat_within_skew_is_accepted(self):
        state, pending = self._begin_login()
        id_token = make_id_token(
            now=BASE_NOW,
            nonce=pending.nonce,
            iat=BASE_NOW + self.config.clock_skew_seconds,
            exp=BASE_NOW + 300,
        )
        self.token_payload = token_response(id_token)
        result = self.auth.handle_callback({"code": "c", "state": state}, now=BASE_NOW)
        self.assertIsNotNone(result["session"])

    def test_callback_wrong_issuer_or_subject(self):
        for overrides in ({"iss": "http://wrong.example.com/connect/app"}, {"sub": ""}, {"sub": DROP}, {"sub": 123}):
            with self.subTest(overrides=overrides):
                state, pending = self._begin_login()
                id_token = make_id_token(now=BASE_NOW, nonce=pending.nonce, **overrides)
                self.token_payload = token_response(id_token)
                with self.assertRaises(InvalidToken):
                    self.auth.handle_callback({"code": "c", "state": state}, now=BASE_NOW)

    def test_callback_issuer_trailing_slash_accepted(self):
        state, pending = self._begin_login()
        id_token = make_id_token(
            now=BASE_NOW, nonce=pending.nonce, iss=self.config.issuer + "/"
        )
        self.token_payload = token_response(id_token)
        result = self.auth.handle_callback({"code": "c", "state": state}, now=BASE_NOW)
        self.assertEqual(result["session"].subject, "user-1")

    def test_callback_bad_signature_and_jwks_refresh(self):
        self.server.clear_requests()
        state, pending = self._begin_login()
        id_token = make_id_token(key=KEY2, kid="key1", now=BASE_NOW, nonce=pending.nonce)
        self.token_payload = token_response(id_token)
        with self.assertRaises(InvalidToken):
            self.auth.handle_callback({"code": "c", "state": state}, now=BASE_NOW)
        jwks_requests = self.server.requests_for(f"/connect/{APP_CODE}/jwks")
        self.assertEqual(len(jwks_requests), 2)

    def test_callback_invalid_alg(self):
        for alg in ("none", "HS256", "RS512"):
            with self.subTest(alg=alg):
                state, pending = self._begin_login()
                id_token = make_id_token(
                    now=BASE_NOW, nonce=pending.nonce, alg=alg
                )
                self.token_payload = token_response(id_token)
                with self.assertRaises(InvalidToken):
                    self.auth.handle_callback({"code": "c", "state": state}, now=BASE_NOW)

    def test_callback_token_exchange_non_2xx_error(self):
        state, _pending = self._begin_login()
        self.token_status = 400
        self.token_payload = {
            "error": "invalid_grant",
            "error_description": "code expired",
        }
        with self.assertRaises(TokenExchangeError) as ctx:
            self.auth.handle_callback({"code": "secret-code", "state": state}, now=BASE_NOW)
        exc = ctx.exception
        self.assertEqual(exc.status_code, 400)
        self.assertEqual(exc.error, "invalid_grant")
        self.assertEqual(exc.error_description, "code expired")
        self.assertIn("400", str(exc))
        self.assertIn("invalid_grant", str(exc))
        self.assertNotIn(CLIENT_SECRET, str(exc))
        self.assertNotIn("secret-code", str(exc))

    def test_callback_token_exchange_non_json_error_body(self):
        state, _pending = self._begin_login()
        self.token_status = 502
        self.token_payload = "<html>bad gateway</html>"
        with self.assertRaises(TokenExchangeError) as ctx:
            self.auth.handle_callback({"code": "c", "state": state}, now=BASE_NOW)
        self.assertEqual(ctx.exception.status_code, 502)
        self.assertEqual(ctx.exception.error, "http_error")
        self.assertNotIn(CLIENT_SECRET, str(ctx.exception))

    def test_callback_token_endpoint_invalid_json(self):
        state, _pending = self._begin_login()
        self.token_payload = b"{not-json"
        with self.assertRaises(TokenExchangeError) as ctx:
            self.auth.handle_callback({"code": "c", "state": state}, now=BASE_NOW)
        self.assertEqual(ctx.exception.status_code, 200)
        self.assertEqual(ctx.exception.error, "invalid_response")

    def test_callback_token_response_missing_or_bad_id_token(self):
        for payload in (
            {"access_token": "a"},
            {"id_token": "", "access_token": "a"},
            {"id_token": 123},
            {"id_token": "abc.def.ghi", "access_token": 5},
        ):
            with self.subTest(payload=payload):
                state, _pending = self._begin_login()
                self.token_payload = payload
                with self.assertRaises(TokenExchangeError):
                    self.auth.handle_callback({"code": "c", "state": state}, now=BASE_NOW)

    def test_callback_token_endpoint_network_failure(self):
        config = make_config(self.server, auth_internal_base_url="http://127.0.0.1:1")
        auth = BrainIDAuth(config, pending_login_store=PeekPendingStore(), clock=self.clock)
        result = auth.start_login(now=BASE_NOW)
        with self.assertRaises(TokenExchangeError) as ctx:
            auth.handle_callback({"code": "c", "state": result["state"]}, now=BASE_NOW)
        self.assertIsNone(ctx.exception.status_code)
        self.assertEqual(ctx.exception.error, "network_error")
        self.assertNotIn(CLIENT_SECRET, str(ctx.exception))

    def test_verify_id_token_public_method(self):
        state, pending = self._begin_login()
        id_token = make_id_token(now=BASE_NOW, nonce=pending.nonce)
        claims = self.auth.verify_id_token(id_token, expected_nonce=pending.nonce, now=BASE_NOW)
        self.assertEqual(claims["sub"], "user-1")
        self.assertEqual(claims["nonce"], pending.nonce)


if __name__ == "__main__":
    unittest.main()
