import os
import sys
import unittest
from urllib.parse import urlsplit

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import support
from support import BASE_NOW, MockServer, make_config

from oapi_sdk import BrainIDAuth, BrainIDConfig
from oapi_sdk.core.crypto import pkce_challenge
from oapi_sdk.errors import ConfigError


VALID_KWARGS = {
    "auth_base_url": "https://auth.example.com",
    "app_code": "demo",
    "client_id": "client-demo",
    "client_secret": "secret-demo",
    "redirect_uri": "https://app.example.com/auth/callback",
    "post_logout_redirect_uri": "https://app.example.com/after-logout",
}


class ConfigTests(unittest.TestCase):
    def test_defaults_and_derived_urls(self):
        config = BrainIDConfig(
            auth_base_url="https://auth.example.com/",
            auth_internal_base_url="http://auth-internal:1990/",
            app_code="demo",
            client_id="client-demo",
            client_secret="secret-demo",
            redirect_uri="https://app.example.com/auth/callback",
            post_logout_redirect_uri="https://app.example.com/after-logout",
        )
        self.assertEqual(config.auth_base_url, "https://auth.example.com")
        self.assertEqual(config.auth_internal_base_url, "http://auth-internal:1990")
        self.assertEqual(config.issuer, "https://auth.example.com/connect/demo")
        self.assertEqual(
            config.authorization_endpoint, "https://auth.example.com/connect/demo/authorize"
        )
        self.assertEqual(config.token_endpoint, "http://auth-internal:1990/connect/demo/token")
        self.assertEqual(config.app_jwks_uri, "http://auth-internal:1990/connect/demo/jwks")
        self.assertEqual(
            config.userinfo_endpoint, "http://auth-internal:1990/connect/demo/userinfo"
        )
        self.assertEqual(
            config.introspection_endpoint,
            "http://auth-internal:1990/connect/demo/introspect",
        )
        self.assertEqual(
            config.revocation_endpoint, "http://auth-internal:1990/connect/demo/revoke"
        )
        self.assertEqual(config.end_session_endpoint, "https://auth.example.com/connect/logout")
        self.assertEqual(config.logout_jwks_uri, "http://auth-internal:1990/connect/jwks")
        self.assertFalse(config.logout_jwks_uri_explicit)
        self.assertEqual(config.openapi_base_url, "https://auth.example.com/apis/brainid.tolim.cn/v1")
        self.assertEqual(config.scopes, ["openid", "profile", "email", "phone"])
        self.assertEqual(config.app_id, "")
        self.assertEqual(config.login_path, "/auth/login")
        self.assertEqual(config.callback_path, "/auth/callback")
        self.assertEqual(config.logout_path, "/logout")
        self.assertEqual(config.logout_notification_path, "/logout/connect/back-channel/demo")
        self.assertEqual(config.session_check_path, "/auth/session-check")
        self.assertEqual(config.session_cookie_name, "brainid_session")
        self.assertEqual(config.session_ttl_seconds, 18000)
        self.assertEqual(config.pending_login_ttl_seconds, 600)
        self.assertEqual(config.clock_skew_seconds, 60)
        self.assertEqual(config.jwks_cache_ttl_seconds, 300)
        self.assertEqual(config.revocation_ttl_seconds, 86400)
        self.assertEqual(config.http_timeout_seconds, 10)
        self.assertTrue(config.cookie_secure)
        self.assertFalse(config.introspection_enabled)
        self.assertEqual(config.rabbitmq_exchange, "brainid.events")
        self.assertEqual(config.rabbitmq_routing_key, "brainid.logout.notification")
        self.assertEqual(config.rabbitmq_queue, "brainid.logout.demo")
        self.assertEqual(config.rabbitmq_url, "")

    def test_internal_base_falls_back_and_http_cookie_not_secure(self):
        config = BrainIDConfig(
            auth_base_url="http://auth.example.com/",
            app_code="demo",
            client_id="c",
            client_secret="s",
            redirect_uri="http://app.example.com/cb",
            post_logout_redirect_uri="http://app.example.com/out",
        )
        self.assertEqual(config.auth_internal_base_url, "http://auth.example.com")
        self.assertEqual(config.token_endpoint, "http://auth.example.com/connect/demo/token")
        self.assertFalse(config.cookie_secure)
        self.assertEqual(config.logout_jwks_uri, "http://auth.example.com/connect/jwks")

    def test_explicit_overrides(self):
        config = BrainIDConfig(
            **VALID_KWARGS,
            scopes=["openid", "profile"],
            app_id="app-123",
            login_path="login",
            callback_path="cb",
            logout_path="signout",
            logout_notification_path="/notify/logout",
            session_check_path="/check",
            session_cookie_name="sid_cookie",
            session_ttl_seconds=100,
            pending_login_ttl_seconds=0,
            clock_skew_seconds=5,
            jwks_cache_ttl_seconds=10,
            revocation_ttl_seconds=20,
            http_timeout_seconds=3,
            cookie_secure=True,
            introspection_enabled=True,
            logout_jwks_uri="https://internal.example.com/jwks/",
            openapi_base_url="https://api.example.com/openapi/",
            rabbitmq_url="amqp://user:pass@rabbit:5672/%2F",
            rabbitmq_exchange="custom.exchange",
            rabbitmq_routing_key="custom.key",
            rabbitmq_queue="custom.queue",
        )
        self.assertEqual(config.login_path, "/login")
        self.assertEqual(config.callback_path, "/cb")
        self.assertEqual(config.logout_path, "/signout")
        self.assertEqual(config.logout_notification_path, "/notify/logout")
        self.assertEqual(config.session_check_path, "/check")
        self.assertEqual(config.session_cookie_name, "sid_cookie")
        self.assertEqual(config.app_id, "app-123")
        self.assertEqual(config.scopes, ["openid", "profile"])
        self.assertEqual(config.pending_login_ttl_seconds, 0)
        self.assertTrue(config.cookie_secure)
        self.assertTrue(config.introspection_enabled)
        self.assertEqual(config.logout_jwks_uri, "https://internal.example.com/jwks")
        self.assertTrue(config.logout_jwks_uri_explicit)
        self.assertEqual(config.openapi_base_url, "https://api.example.com/openapi")
        self.assertEqual(config.rabbitmq_url, "amqp://user:pass@rabbit:5672/%2F")
        self.assertEqual(config.rabbitmq_exchange, "custom.exchange")
        self.assertEqual(config.rabbitmq_routing_key, "custom.key")
        self.assertEqual(config.rabbitmq_queue, "custom.queue")

    def test_required_fields_missing_or_empty(self):
        for field in VALID_KWARGS:
            for bad in (None, "", "   "):
                kwargs = dict(VALID_KWARGS)
                kwargs[field] = bad
                with self.subTest(field=field, value=bad):
                    with self.assertRaises(ConfigError):
                        BrainIDConfig(**kwargs)

    def test_invalid_urls(self):
        bad_values = {
            "auth_base_url": ["ftp://auth.example.com", "auth.example.com", "https://", "http://", "https://a b.com"],
            # Intentionally invalid WebSocket URL test input.
            "auth_internal_base_url": ["not-a-url", "ws://internal.example.com"],  # nosemgrep: javascript.lang.security.detect-insecure-websocket.detect-insecure-websocket
            "redirect_uri": ["/relative/callback", "not a url", "http://"],
            "post_logout_redirect_uri": ["relative", "://bad"],
            "logout_jwks_uri": ["ftp://x/y", "missing"],
            "openapi_base_url": ["not-a-url", "https://api.example.com?x=1"],
            "rabbitmq_url": ["http://rabbit:5672", "amqp://"],
        }
        for field, values in bad_values.items():
            for value in values:
                kwargs = dict(VALID_KWARGS)
                kwargs[field] = value
                with self.subTest(field=field, value=value):
                    with self.assertRaises(ConfigError):
                        BrainIDConfig(**kwargs)
        kwargs = dict(VALID_KWARGS)
        kwargs["auth_base_url"] = "https://auth.example.com?query=1"
        with self.assertRaises(ConfigError):
            BrainIDConfig(**kwargs)

    def test_invalid_numeric_and_bool_values(self):
        invalid = {
            "session_ttl_seconds": [-1, "10", True],
            "pending_login_ttl_seconds": [-5, 1.5],
            "clock_skew_seconds": [-1, False],
            "jwks_cache_ttl_seconds": [-1],
            "revocation_ttl_seconds": [-1],
            "http_timeout_seconds": [0, -1, "10"],
        }
        for field, values in invalid.items():
            for value in values:
                with self.subTest(field=field, value=value):
                    with self.assertRaises(ConfigError):
                        BrainIDConfig(**VALID_KWARGS, **{field: value})
        with self.assertRaises(ConfigError):
            BrainIDConfig(**VALID_KWARGS, cookie_secure="yes")
        with self.assertRaises(ConfigError):
            BrainIDConfig(**VALID_KWARGS, introspection_enabled=1)
        with self.assertRaises(ConfigError):
            BrainIDConfig(**VALID_KWARGS, scopes=["openid", ""])

    def test_from_mapping_and_scopes_string(self):
        values = dict(VALID_KWARGS)
        values["scopes"] = "openid profile email"
        values["unknown_extra"] = "ignored"
        config = BrainIDConfig.from_mapping(values)
        self.assertEqual(config.scopes, ["openid", "profile", "email"])


class StartLoginTests(unittest.TestCase):
    def setUp(self):
        self.server = MockServer()
        self.config = make_config(self.server)
        self.clock = support.FakeClock(BASE_NOW)
        self.auth = BrainIDAuth(self.config, clock=self.clock)

    def tearDown(self):
        self.server.close()

    def test_start_login_url_and_pkce(self):
        result = self.auth.start_login()
        self.assertEqual(set(result.keys()), {"url", "state"})
        state = result["state"]
        parsed = urlsplit(result["url"])
        self.assertEqual(parsed.scheme, "http")
        self.assertEqual(parsed.path, f"/connect/{support.APP_CODE}/authorize")
        params = support.parse_query_values(result["url"])
        self.assertEqual(
            set(params.keys()),
            {
                "response_type",
                "client_id",
                "redirect_uri",
                "scope",
                "state",
                "nonce",
                "code_challenge",
                "code_challenge_method",
            },
        )
        self.assertEqual(params["response_type"], "code")
        self.assertEqual(params["client_id"], support.CLIENT_ID)
        self.assertEqual(params["redirect_uri"], self.config.redirect_uri)
        self.assertEqual(params["scope"], "openid profile email phone")
        self.assertEqual(params["state"], state)
        self.assertEqual(len(state), 32)
        self.assertEqual(params["code_challenge_method"], "S256")
        self.assertTrue(len(params["nonce"]) >= 16)

        pending = self.auth.pending_login_store.consume(state, now=BASE_NOW)
        self.assertIsNotNone(pending)
        self.assertEqual(pending.state, state)
        self.assertEqual(pending.nonce, params["nonce"])
        self.assertEqual(pending.redirect_after, "/")
        self.assertEqual(pending.created_at, BASE_NOW)
        self.assertRegex(pending.code_verifier, r"^[A-Za-z0-9\-._~]{43,128}$")
        self.assertEqual(len(pending.code_verifier), 43)
        self.assertEqual(pkce_challenge(pending.code_verifier), params["code_challenge"])

        # One-time consumption.
        self.assertIsNone(self.auth.pending_login_store.consume(state, now=BASE_NOW))

    def test_redirect_after_sanitization(self):
        cases = {
            "/dashboard": "/dashboard",
            "/dashboard?tab=1#top": "/dashboard?tab=1#top",
            "https://evil.example.com": "/",
            "//evil.example.com": "/",
            "relative/path": "/",
            "": "/",
            None: "/",
            "/\\evil.example.com": "/",
            "/line\nbreak": "/",
        }
        for raw, expected in cases.items():
            with self.subTest(raw=raw):
                auth = BrainIDAuth(self.config, clock=self.clock)
                result = auth.start_login(raw)
                pending = auth.pending_login_store.consume(result["state"], now=BASE_NOW)
                self.assertIsNotNone(pending)
                self.assertEqual(pending.redirect_after, expected)

    def test_login_uses_public_url_while_server_uses_internal(self):
        config = make_config(
            self.server,
            auth_base_url="https://public.example.com",
            auth_internal_base_url="http://internal.example.com:1990",
        )
        auth = BrainIDAuth(config, clock=self.clock)
        result = auth.start_login()
        self.assertTrue(result["url"].startswith("https://public.example.com/connect/app/authorize?"))
        self.assertEqual(config.token_endpoint, "http://internal.example.com:1990/connect/app/token")

    def test_pending_login_ttl(self):
        auth = BrainIDAuth(
            make_config(self.server, pending_login_ttl_seconds=600), clock=self.clock
        )
        state = auth.start_login()["state"]
        self.assertIsNotNone(
            auth.pending_login_store.consume(state, now=BASE_NOW + 599)
        )
        state2 = auth.start_login()["state"]
        self.assertIsNone(
            auth.pending_login_store.consume(state2, now=BASE_NOW + 600)
        )


if __name__ == "__main__":
    unittest.main()
