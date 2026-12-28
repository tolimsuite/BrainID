import json
import os
import sys
import threading
import time
import unittest
from urllib.parse import parse_qs, urlsplit

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import support
from support import BASE_NOW, CLIENT_ID, CLIENT_SECRET, MockServer, make_config

from oapi_sdk import (
    AccessToken,
    BrainIDConfig,
    BrainIDOpenApiClient,
    ConfigError,
    OpenApiError,
)

API_PREFIX = "/apis/brainid.tolim.cn/v1"


class OpenApiTestBase(unittest.TestCase):
    def setUp(self):
        self.server = MockServer()
        self.config = make_config(self.server)
        self.clock = support.FakeClock(BASE_NOW)
        self.client = BrainIDOpenApiClient(self.config, clock=self.clock)
        self.token_status = 200
        self.token_response = {
            "access_token": "app-token-1",
            "expires_in": 7200,
            "code": "0",
            "msg": "ok",
        }
        self.server.route(
            "POST",
            API_PREFIX + "/auth/access_token",
            self._access_token_handler,
        )

    def tearDown(self):
        self.server.close()

    def _access_token_handler(self, req):
        body = self.token_response
        if isinstance(body, bytes):
            return self.token_status, {"Content-Type": "application/json"}, body
        if isinstance(body, str):
            return self.token_status, {"Content-Type": "application/json"}, body
        return self.token_status, {"Content-Type": "application/json"}, body

    def token_requests(self):
        return self.server.requests_for(API_PREFIX + "/auth/access_token")


class OpenApiConstructionTests(unittest.TestCase):
    def test_constructor_from_config_and_explicit(self):
        config = BrainIDConfig(
            auth_base_url="https://auth.example.com/",
            app_code="demo",
            client_id="cid",
            client_secret="csecret",
            redirect_uri="https://app.example.com/cb",
            post_logout_redirect_uri="https://app.example.com/out",
            http_timeout_seconds=7,
        )
        client = BrainIDOpenApiClient(config)
        self.assertEqual(client.base_url, "https://auth.example.com/apis/brainid.tolim.cn/v1")
        self.assertEqual(client.client_id, "cid")
        self.assertEqual(client.client_secret, "csecret")
        self.assertEqual(client.http_timeout_seconds, 7)

        client2 = BrainIDOpenApiClient(
            base_url="https://api.example.com/v1/",
            client_id="c2",
            client_secret="s2",
            http_timeout_seconds=3.5,
        )
        self.assertEqual(client2.base_url, "https://api.example.com/v1")
        self.assertEqual(client2.client_id, "c2")
        self.assertEqual(client2.client_secret, "s2")
        self.assertEqual(client2.http_timeout_seconds, 3.5)

    def test_constructor_validation(self):
        with self.assertRaises(ConfigError):
            BrainIDOpenApiClient(client_id="c", client_secret="s")
        with self.assertRaises(ConfigError):
            BrainIDOpenApiClient(base_url="not-a-url", client_id="c", client_secret="s")
        with self.assertRaises(ConfigError):
            BrainIDOpenApiClient(base_url="ftp://x", client_id="c", client_secret="s")
        with self.assertRaises(ConfigError):
            BrainIDOpenApiClient(base_url="http://x", client_id="", client_secret="s")
        with self.assertRaises(ConfigError):
            BrainIDOpenApiClient(base_url="http://x", client_id="c", client_secret="")
        with self.assertRaises(ConfigError):
            BrainIDOpenApiClient(
                base_url="http://x", client_id="c", client_secret="s", http_timeout_seconds=0
            )
        with self.assertRaises(ConfigError):
            BrainIDOpenApiClient(config="not-config")  # type: ignore[arg-type]


class OpenApiTokenTests(OpenApiTestBase):
    def test_get_access_token_request_and_cache(self):
        token = self.client.get_access_token(now=BASE_NOW)
        self.assertIsInstance(token, AccessToken)
        self.assertEqual(token.access_token, "app-token-1")
        self.assertEqual(token.expires_in, 7200)
        self.assertEqual(token.expires_at_unix, BASE_NOW + 7200 - 60)
        self.assertEqual(token.expires_at, token.expires_at_unix)

        requests = self.token_requests()
        self.assertEqual(len(requests), 1)
        req = requests[0]
        self.assertEqual(req.method, "POST")
        self.assertEqual(req.headers.get("content-type"), "application/json")
        self.assertEqual(req.headers.get("accept"), "application/json")
        self.assertEqual(
            json.loads(req.body.decode()),
            {"client_id": CLIENT_ID, "client_secret": CLIENT_SECRET},
        )
        # Keys are snake_case.
        self.assertEqual(set(json.loads(req.body.decode()).keys()), {"client_id", "client_secret"})

        cached = self.client.get_access_token(now=BASE_NOW + 7139)
        self.assertEqual(cached.access_token, "app-token-1")
        self.assertEqual(len(self.token_requests()), 1)

        self.token_response = {
            "access_token": "app-token-2",
            "expires_in": 7200,
            "code": "0",
            "msg": "ok",
        }
        refreshed = self.client.get_access_token(now=BASE_NOW + 7140)
        self.assertEqual(refreshed.access_token, "app-token-2")
        self.assertEqual(len(self.token_requests()), 2)
        self.assertEqual(refreshed.expires_at_unix, BASE_NOW + 7140 + 7140)

        self.token_response["access_token"] = "app-token-3"
        forced = self.client.get_access_token(force_refresh=True, now=BASE_NOW + 7141)
        self.assertEqual(forced.access_token, "app-token-3")
        self.assertEqual(len(self.token_requests()), 3)

    def test_short_lived_token_expiry(self):
        self.token_response = {"access_token": "short", "expires_in": 30, "code": "0"}
        first = self.client.get_access_token(now=BASE_NOW)
        self.assertEqual(first.expires_at_unix, BASE_NOW + 30)
        self.assertEqual(self.client.get_access_token(now=BASE_NOW + 29).access_token, "short")
        self.assertEqual(len(self.token_requests()), 1)
        self.client.get_access_token(now=BASE_NOW + 30)
        self.assertEqual(len(self.token_requests()), 2)

        self.token_response = {"access_token": "sixty", "expires_in": 60, "code": ""}
        first = self.client.get_access_token(now=BASE_NOW)
        self.assertEqual(first.expires_at_unix, BASE_NOW + 60)

    def test_success_code_variants(self):
        for response in (
            {"access_token": "t", "expires_in": 100},
            {"access_token": "t", "expires_in": 100, "code": ""},
            {"access_token": "t", "expires_in": 100, "code": "0"},
            {"access_token": "t", "expires_in": 100, "code": None},
            {"access_token": "t", "expires_in": 100, "code": 0},
        ):
            with self.subTest(response=response):
                self.token_response = response
                client = BrainIDOpenApiClient(self.config, clock=self.clock)
                self.assertEqual(client.get_access_token(now=BASE_NOW).access_token, "t")

    def test_token_errors(self):
        cases = [
            (200, {"access_token": "", "expires_in": 100, "code": "0", "msg": "empty"}, "invalid_response"),
            (200, {"expires_in": 100, "code": "0"}, "invalid_response"),
            (200, {"access_token": "t", "expires_in": 100, "code": "1", "msg": "bad code"}, "1"),
            (200, {"access_token": "t", "expires_in": 100, "code": 1, "msg": "bad code"}, 1),
            (200, {"access_token": "t", "expires_in": 100, "code": False}, False),
            (401, {"code": "401", "msg": "unauthorized"}, "401"),
            (500, {"msg": "server down"}, None),
        ]
        for status, body, expected_code in cases:
            with self.subTest(status=status, body=body):
                self.token_status = status
                self.token_response = body
                client = BrainIDOpenApiClient(self.config, clock=self.clock)
                with self.assertRaises(OpenApiError) as ctx:
                    client.get_access_token(now=BASE_NOW)
                err = ctx.exception
                self.assertEqual(err.status_code, status)
                if expected_code is not None:
                    self.assertEqual(err.code, expected_code)
                else:
                    self.assertEqual(err.msg, "server down")
                self.assertIsNotNone(err.body)
                self.assertNotIn(CLIENT_SECRET, str(err))

        for body in (b"not-json", b"[]", b'"string"'):
            with self.subTest(body=body):
                self.token_status = 200
                self.token_response = body
                client = BrainIDOpenApiClient(self.config, clock=self.clock)
                with self.assertRaises(OpenApiError) as ctx:
                    client.get_access_token(now=BASE_NOW)
                self.assertEqual(ctx.exception.status_code, 200)
                self.assertEqual(ctx.exception.code, "invalid_response")

    def test_token_network_error(self):
        client = BrainIDOpenApiClient(
            base_url="http://127.0.0.1:1",
            client_id=CLIENT_ID,
            client_secret=CLIENT_SECRET,
        )
        with self.assertRaises(OpenApiError) as ctx:
            client.get_access_token(now=BASE_NOW)
        self.assertIsNone(ctx.exception.status_code)
        self.assertEqual(ctx.exception.code, "network_error")
        self.assertNotIn(CLIENT_SECRET, str(ctx.exception))

    def test_concurrent_get_access_token_fetches_once(self):
        self.token_response = {"access_token": "concurrent", "expires_in": 100, "code": "0"}
        original_handler = self.token_response

        def slow_handler(req):
            time.sleep(0.1)
            return 200, {"Content-Type": "application/json"}, original_handler

        self.server.route("POST", API_PREFIX + "/auth/access_token", slow_handler)
        barrier = threading.Barrier(8)
        results = []
        errors = []

        def worker():
            try:
                barrier.wait(timeout=5)
                token = self.client.get_access_token(now=BASE_NOW)
                results.append(token.access_token)
            except Exception as exc:  # pragma: no cover
                errors.append(exc)

        threads = [threading.Thread(target=worker) for _ in range(8)]
        for thread in threads:
            thread.start()
        for thread in threads:
            thread.join(timeout=5)
        self.assertEqual(errors, [])
        self.assertEqual(results, ["concurrent"] * 8)
        self.assertEqual(len(self.token_requests()), 1)


class OpenApiManagementTests(OpenApiTestBase):
    def setUp(self):
        super().setUp()
        self.result_response = None
        self.management_status = 200
        for suffix in ("introspect", "revoke", "renew"):
            self.server.route(
                "POST",
                f"{API_PREFIX}/auth/access_token/{suffix}",
                self._make_handler(suffix),
            )

    def _make_handler(self, suffix):
        def handler(req):
            body = self.result_response
            if isinstance(body, bytes):
                return self.management_status, {"Content-Type": "application/json"}, body
            if isinstance(body, str):
                return self.management_status, {"Content-Type": "application/json"}, body
            return self.management_status, {"Content-Type": "application/json"}, body

        return handler

    def test_introspect_access_token(self):
        self.result_response = {
            "code": "0",
            "msg": "ok",
            "result": {
                "active": True,
                "clientId": CLIENT_ID,
                "expiresIn": 100,
                "expiresAt": 12345,
            },
        }
        result = self.client.introspect_access_token(now=BASE_NOW)
        self.assertEqual(result, self.result_response["result"])
        requests = self.server.requests_for(API_PREFIX + "/auth/access_token/introspect")
        self.assertEqual(len(requests), 1)
        req = requests[0]
        self.assertEqual(req.method, "POST")
        self.assertEqual(req.headers.get("x-brainid-access-token"), "app-token-1")
        self.assertEqual(req.headers.get("content-type"), "application/json")
        self.assertEqual(json.loads(req.body.decode()), {})

        self.result_response["result"]["active"] = False
        result2 = self.client.introspect_access_token("user-token", now=BASE_NOW)
        self.assertFalse(result2["active"])
        req2 = self.server.requests_for(API_PREFIX + "/auth/access_token/introspect")[-1]
        self.assertEqual(json.loads(req2.body.decode()), {"token": "user-token"})

    def test_introspect_errors(self):
        cases = [
            (200, {"code": "1", "msg": "bad"}, "1"),
            (500, {"code": "500", "msg": "fail"}, "500"),
            (200, {"code": "0", "result": "not-object"}, "invalid_response"),
            (200, {"code": "0"}, "invalid_response"),
            (200, b"not-json", "invalid_response"),
        ]
        for status, body, expected_code in cases:
            with self.subTest(status=status, body=body):
                self.management_status = status
                self.result_response = body
                client = BrainIDOpenApiClient(self.config, clock=self.clock)
                with self.assertRaises(OpenApiError) as ctx:
                    client.introspect_access_token(now=BASE_NOW)
                self.assertEqual(ctx.exception.status_code, status)
                self.assertEqual(ctx.exception.code, expected_code)

    def test_revoke_access_token(self):
        self.result_response = {"code": "0", "result": True}
        self.assertTrue(self.client.revoke_access_token(now=BASE_NOW))
        req = self.server.requests_for(API_PREFIX + "/auth/access_token/revoke")[0]
        self.assertEqual(req.headers.get("x-brainid-access-token"), "app-token-1")
        self.assertEqual(json.loads(req.body.decode()), {})

        self.result_response = {"code": "0", "result": False}
        self.assertFalse(self.client.revoke_access_token("tok", now=BASE_NOW))
        req2 = self.server.requests_for(API_PREFIX + "/auth/access_token/revoke")[-1]
        self.assertEqual(json.loads(req2.body.decode()), {"token": "tok"})

        for status, body in (
            (200, {"code": "0", "result": "yes"}),
            (200, {"code": "0"}),
            (200, {"code": "2", "msg": "bad"}),
            (502, {"code": "502", "msg": "bad"}),
        ):
            with self.subTest(body=body):
                self.management_status = status
                self.result_response = body
                with self.assertRaises(OpenApiError):
                    self.client.revoke_access_token(now=BASE_NOW)

    def test_renew_access_token_replaces_cache(self):
        initial = self.client.get_access_token(now=BASE_NOW)
        self.assertEqual(initial.access_token, "app-token-1")
        self.result_response = {
            "access_token": "app-token-renewed",
            "expires_in": 3600,
            "code": "0",
            "msg": "ok",
        }
        renewed = self.client.renew_access_token(now=BASE_NOW + 10)
        self.assertEqual(renewed.access_token, "app-token-renewed")
        self.assertEqual(renewed.expires_at_unix, BASE_NOW + 10 + 3600 - 60)
        req = self.server.requests_for(API_PREFIX + "/auth/access_token/renew")[0]
        self.assertEqual(req.method, "POST")
        self.assertEqual(req.headers.get("x-brainid-access-token"), "app-token-1")
        self.assertEqual(len(self.token_requests()), 1)

        cached = self.client.get_access_token(now=BASE_NOW + 11)
        self.assertEqual(cached.access_token, "app-token-renewed")
        self.assertEqual(len(self.token_requests()), 1)

    def test_renew_failure_keeps_cache(self):
        self.client.get_access_token(now=BASE_NOW)
        self.management_status = 500
        self.result_response = {"code": "500", "msg": "fail"}
        with self.assertRaises(OpenApiError):
            self.client.renew_access_token(now=BASE_NOW + 5)
        cached = self.client.get_access_token(now=BASE_NOW + 5)
        self.assertEqual(cached.access_token, "app-token-1")
        self.assertEqual(len(self.token_requests()), 1)

    def test_renew_auto_fetches_current_token_when_needed(self):
        self.result_response = {
            "access_token": "renewed",
            "expires_in": 100,
            "code": "0",
            "msg": "ok",
        }
        renewed = self.client.renew_access_token(now=BASE_NOW)
        self.assertEqual(renewed.access_token, "renewed")
        self.assertEqual(len(self.token_requests()), 1)
        req = self.server.requests_for(API_PREFIX + "/auth/access_token/renew")[0]
        self.assertEqual(req.headers.get("x-brainid-access-token"), "app-token-1")


class OpenApiGenericRequestTests(OpenApiTestBase):
    def setUp(self):
        super().setUp()
        self.echo_handler = None
        for path in (
            "/echo",
            "/query",
            "/protected",
            "/always401",
            "/raw-text",
            "/empty",
            "/business-code",
            "/array",
            "/number",
            "/null",
            "/string-json",
            "/status-error",
        ):
            self.server.route("*", API_PREFIX + path, self._generic_handler)
        self.server.route("*", "/absolute-path", self._generic_handler)

    def _generic_handler(self, req):
        return self.echo_handler(req)

    def _install_default_echo(self):
        def handler(req):
            return 200, {"Content-Type": "application/json"}, {
                "method": req.method,
                "path": req.path,
                "query": req.query,
                "headers": req.headers,
                "body": req.body.decode("utf-8", errors="replace"),
            }

        self.echo_handler = handler

    def test_auth_app_headers_and_path_join(self):
        self._install_default_echo()
        result = self.client.request("GET", "/echo", now=BASE_NOW)
        self.assertEqual(result["method"], "GET")
        self.assertEqual(result["path"], API_PREFIX + "/echo")
        self.assertEqual(result["headers"].get("x-brainid-access-token"), "app-token-1")
        self.assertEqual(result["headers"].get("accept"), "application/json")
        self.assertNotIn("authorization", result["headers"])

        result2 = self.client.request("GET", "echo", now=BASE_NOW)
        self.assertEqual(result2["path"], API_PREFIX + "/echo")
        self.assertEqual(len(self.token_requests()), 1)

    def test_query_encoding(self):
        self._install_default_echo()
        result = self.client.request(
            "GET",
            "/query",
            query={
                "a": "x y",
                "b": 1,
                "c": True,
                "d": False,
                "e": ["one", "two"],
                "f": None,
                "g": "a&b",
            },
            auth="none",
            now=BASE_NOW,
        )
        raw = result["query"]
        self.assertNotIn("f=", raw)
        self.assertIn("c=true", raw)
        self.assertIn("d=false", raw)
        parsed = parse_qs(raw, keep_blank_values=True)
        self.assertEqual(parsed["a"], ["x y"])
        self.assertEqual(parsed["b"], ["1"])
        self.assertEqual(parsed["c"], ["true"])
        self.assertEqual(parsed["d"], ["false"])
        self.assertEqual(parsed["e"], ["one", "two"])
        self.assertNotIn("f", parsed)
        self.assertEqual(parsed["g"], ["a&b"])
        self.assertEqual(len(self.token_requests()), 0)

    def test_query_appends_to_absolute_url_and_existing_query(self):
        self._install_default_echo()
        absolute = self.server.base_url + "/absolute-path"
        result = self.client.request(
            "GET", absolute, query={"x": "1"}, auth="none", now=BASE_NOW
        )
        self.assertEqual(result["path"], "/absolute-path")
        self.assertEqual(result["query"], "x=1")
        self.assertEqual(len(self.token_requests()), 0)

    def test_auth_user_and_none(self):
        self._install_default_echo()
        result = self.client.request(
            "GET", "/echo", auth="user", bearer_token="user-token", now=BASE_NOW
        )
        self.assertEqual(result["headers"].get("authorization"), "Bearer user-token")
        self.assertNotIn("x-brainid-access-token", result["headers"])
        self.assertEqual(len(self.token_requests()), 0)

        with self.assertRaises(ValueError):
            self.client.request("GET", "/echo", auth="user", now=BASE_NOW)
        with self.assertRaises(ValueError):
            self.client.request("GET", "/echo", auth="user", bearer_token="", now=BASE_NOW)
        with self.assertRaises(ValueError):
            self.client.request("GET", "/echo", auth="invalid", now=BASE_NOW)

        result2 = self.client.request("GET", "/echo", auth="none", now=BASE_NOW)
        self.assertNotIn("authorization", result2["headers"])
        self.assertNotIn("x-brainid-access-token", result2["headers"])
        self.assertEqual(len(self.token_requests()), 0)

    def test_json_body_and_custom_header_overrides(self):
        self._install_default_echo()
        result = self.client.request(
            "POST",
            "/echo",
            json_body={"name": "中文", "n": 1, "ok": True, "nil": None},
            headers={"Content-Type": "application/vnd.test+json", "X-Custom": "yes"},
            now=BASE_NOW,
        )
        self.assertEqual(result["method"], "POST")
        self.assertEqual(result["headers"].get("content-type"), "application/vnd.test+json")
        self.assertEqual(result["headers"].get("x-custom"), "yes")
        self.assertEqual(
            json.loads(result["body"]),
            {"name": "中文", "n": 1, "ok": True, "nil": None},
        )
        # Default JSON content type when not overridden.
        result2 = self.client.request(
            "POST", "/echo", json_body=[1, 2], now=BASE_NOW
        )
        self.assertEqual(result2["headers"].get("content-type"), "application/json")
        self.assertEqual(json.loads(result2["body"]), [1, 2])

    def test_response_parsing_variants(self):
        responses = [
            (200, b"[1,2,3]", [1, 2, 3]),
            (200, b"42", 42),
            (200, b"null", None),
            (200, b"true", True),
            (200, b'"json-string"', "json-string"),
        ]
        for status, body, expected in responses:
            with self.subTest(body=body):
                self.echo_handler = lambda req, s=status, b=body: (s, {}, b)
                self.assertEqual(
                    self.client.request("GET", "/array", auth="none", now=BASE_NOW),
                    expected,
                )
        self.echo_handler = lambda req: (
            200,
            {"Content-Type": "text/plain"},
            b"plain text body",
        )
        self.assertEqual(
            self.client.request("GET", "/raw-text", auth="none", now=BASE_NOW),
            "plain text body",
        )
        self.echo_handler = lambda req: (200, {"Content-Type": "text/plain"}, b"")
        self.assertEqual(
            self.client.request("GET", "/empty", auth="none", now=BASE_NOW), ""
        )

    def test_non_2xx_raises_openapi_error_with_body_and_status(self):
        self.echo_handler = lambda req: (
            422,
            {"Content-Type": "application/json"},
            {"code": "E_VALIDATION", "msg": "bad input", "detail": "x"},
        )
        with self.assertRaises(OpenApiError) as ctx:
            self.client.request("GET", "/status-error", auth="none", now=BASE_NOW)
        err = ctx.exception
        self.assertEqual(err.status_code, 422)
        self.assertEqual(err.code, "E_VALIDATION")
        self.assertEqual(err.msg, "bad input")
        self.assertEqual(err.body, {"code": "E_VALIDATION", "msg": "bad input", "detail": "x"})

        self.echo_handler = lambda req: (
            400,
            {"Content-Type": "text/plain"},
            b"plain error body",
        )
        with self.assertRaises(OpenApiError) as ctx2:
            self.client.request("GET", "/status-error", auth="none", now=BASE_NOW)
        self.assertEqual(ctx2.exception.status_code, 400)
        self.assertEqual(ctx2.exception.body, "plain error body")
        self.assertIsNone(ctx2.exception.code)

    def test_generic_request_is_transparent_to_business_code(self):
        body = {"code": "999", "msg": "not checked", "result": {"x": 1}}
        self.echo_handler = lambda req: (200, {}, body)
        result = self.client.request("GET", "/business-code", auth="none", now=BASE_NOW)
        self.assertEqual(result, body)

    def test_401_auto_refresh_and_retry_once(self):
        tokens = iter(
            [
                {"access_token": "token-old", "expires_in": 7200, "code": "0"},
                {"access_token": "token-new", "expires_in": 7200, "code": "0"},
            ]
        )

        def token_handler(req):
            return 200, {"Content-Type": "application/json"}, next(tokens)

        self.server.route("POST", API_PREFIX + "/auth/access_token", token_handler)

        def protected(req):
            if req.headers.get("x-brainid-access-token") == "token-old":
                return 401, {"Content-Type": "application/json"}, {"error": "expired"}
            return 200, {"Content-Type": "application/json"}, {"ok": True}

        self.echo_handler = protected
        result = self.client.request("GET", "/protected", now=BASE_NOW)
        self.assertEqual(result, {"ok": True})
        self.assertEqual(len(self.token_requests()), 2)
        protected_requests = self.server.requests_for(API_PREFIX + "/protected")
        self.assertEqual(len(protected_requests), 2)
        self.assertEqual(
            [r.headers.get("x-brainid-access-token") for r in protected_requests],
            ["token-old", "token-new"],
        )
        self.assertEqual(
            self.client.get_access_token(now=BASE_NOW + 1).access_token, "token-new"
        )

    def test_401_retry_fails_after_single_retry(self):
        counter = {"n": 0}

        def token_handler(req):
            counter["n"] += 1
            return (
                200,
                {"Content-Type": "application/json"},
                {"access_token": f"token-{counter['n']}", "expires_in": 7200, "code": "0"},
            )

        self.server.route("POST", API_PREFIX + "/auth/access_token", token_handler)
        self.echo_handler = lambda req: (
            401,
            {"Content-Type": "application/json"},
            {"error": "unauthorized"},
        )
        with self.assertRaises(OpenApiError) as ctx:
            self.client.request("GET", "/always401", now=BASE_NOW)
        self.assertEqual(ctx.exception.status_code, 401)
        self.assertEqual(counter["n"], 2)
        self.assertEqual(len(self.server.requests_for(API_PREFIX + "/always401")), 2)

    def test_user_auth_401_does_not_refresh_app_token(self):
        self.echo_handler = lambda req: (
            401,
            {"Content-Type": "application/json"},
            {"error": "unauthorized"},
        )
        with self.assertRaises(OpenApiError) as ctx:
            self.client.request(
                "GET", "/protected", auth="user", bearer_token="user-token", now=BASE_NOW
            )
        self.assertEqual(ctx.exception.status_code, 401)
        self.assertEqual(len(self.token_requests()), 0)
        self.assertEqual(len(self.server.requests_for(API_PREFIX + "/protected")), 1)


if __name__ == "__main__":
    unittest.main()
