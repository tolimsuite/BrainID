import base64
import json
import os
import sys
import threading
import unittest
import urllib.parse
from http.server import ThreadingHTTPServer

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import support
from support import (
    BASE_NOW,
    CLIENT_ID,
    CLIENT_SECRET,
    MockServer,
    SAML_FIXED_NOW,
    SAML_FIXTURE_RELAY_STATE,
    SAML_FIXTURE_REQUEST_ID,
    asgi_request,
    build_saml_metadata_xml,
    build_test_saml_response,
    call_wsgi,
    http_request_without_redirects,
    make_saml_config,
    saml_cert_pem,
    saml_key_pem,
    saml_seed_pending,
)

from oapi_sdk import (
    BrainIDASGIMiddleware,
    BrainIDAuth,
    BrainIDConfig,
    BrainIDWSGIMiddleware,
    make_http_handler,
)
from oapi_sdk.core.crypto import b64url_encode
from oapi_sdk.core.jwt import encode_jwt_unsigned_parts
from oapi_sdk.core.rsa import parse_rsa_private_key, rsa_sign_pkcs1v15

FORM_BASE = "https://auth.example.com"
FORM_APP = "demo-app"
JWT_ISSUER = f"{FORM_BASE}/connect/{FORM_APP}/jwt/sso"


def jwt_config(**overrides):
    values = {
        "auth_base_url": FORM_BASE,
        "app_code": FORM_APP,
        "client_id": CLIENT_ID,
        "client_secret": CLIENT_SECRET,
        "redirect_uri": "https://app.example.com/auth/callback",
        "post_logout_redirect_uri": "https://app.example.com/",
        "protocol": "jwt",
        "jwt_public_key": saml_cert_pem(),
    }
    values.update(overrides)
    return BrainIDConfig(**values)


def form_config(**overrides):
    values = {
        "auth_base_url": FORM_BASE,
        "app_code": FORM_APP,
        "client_id": CLIENT_ID,
        "client_secret": CLIENT_SECRET,
        "redirect_uri": "https://app.example.com/auth/callback",
        "post_logout_redirect_uri": "https://app.example.com/",
        "protocol": "form",
    }
    values.update(overrides)
    return BrainIDConfig(**values)


def make_jwt_token(**overrides):
    claims = {
        "iss": JWT_ISSUER,
        "aud": FORM_APP,
        "sub": "user-jwt",
        "iat": BASE_NOW,
        "exp": BASE_NOW + 300,
        "jti": "jti-adapter-default",
    }
    claims.update(overrides)
    key = parse_rsa_private_key(saml_key_pem())
    header_b64, payload_b64, signing_input = encode_jwt_unsigned_parts(
        {"alg": "RS256", "typ": "JWT"}, claims
    )
    signature = rsa_sign_pkcs1v15(key, "sha256", signing_input)
    return f"{header_b64}.{payload_b64}.{b64url_encode(signature)}"


def dummy_wsgi_app(environ, start_response):
    body = b'{"app":true}'
    start_response(
        "200 OK",
        [("Content-Type", "application/json"), ("Content-Length", str(len(body)))],
    )
    return [body]


async def dummy_asgi_app(scope, receive, send):
    await send(
        {
            "type": "http.response.start",
            "status": 200,
            "headers": [(b"content-type", b"application/json")],
        }
    )
    await send({"type": "http.response.body", "body": b'{"app":true}'})


class AdapterProtocolTestBase(unittest.TestCase):
    def setUp(self):
        self.pending_store = support.PeekPendingStore()
        self.http_server = None
        self.http_thread = None

    def tearDown(self):
        if self.http_server is not None:
            self.http_server.shutdown()
            self.http_server.server_close()
        if self.http_thread is not None:
            self.http_thread.join(timeout=5)

    def form_auth(self):
        auth = BrainIDAuth(
            form_config(
                form_username_field="user",
                form_password_field="pass",
                form_subject_field="uid",
            ),
            pending_login_store=self.pending_store,
            clock=support.FakeClock(BASE_NOW),
        )
        return auth

    def jwt_auth(self):
        return BrainIDAuth(
            jwt_config(),
            pending_login_store=self.pending_store,
            clock=support.FakeClock(BASE_NOW),
        )

    def begin_login(self, auth, redirect_after=None, now=BASE_NOW):
        start = auth.start_login(redirect_after, now=now)
        return start["state"], self.pending_store.saved[start["state"]]

    def saml_auth(self, **overrides):
        overrides.setdefault("saml_idp_certificate", saml_cert_pem())
        auth = BrainIDAuth(
            make_saml_config(**overrides),
            pending_login_store=self.pending_store,
            clock=support.FakeClock(SAML_FIXED_NOW),
        )
        return auth

    def start_http_server(self, handler_cls):
        self.http_server = ThreadingHTTPServer(("127.0.0.1", 0), handler_cls)
        self.http_server.daemon_threads = True
        self.http_thread = threading.Thread(
            target=self.http_server.serve_forever,
            kwargs={"poll_interval": 0.05},
            daemon=True,
        )
        self.http_thread.start()
        host, port = self.http_server.server_address
        return f"http://{host}:{port}"


class WsgiProtocolAdapterTests(AdapterProtocolTestBase):
    def test_form_post_callback_and_logout(self):
        auth = self.form_auth()
        middleware = BrainIDWSGIMiddleware(dummy_wsgi_app, auth)
        body = urllib.parse.urlencode(
            {"user": "alice", "pass": "secret-password", "uid": "user-42", "email": "a@example.com"}
        ).encode()
        state, pending = self.begin_login(auth)
        response = call_wsgi(
            middleware,
            method="POST",
            path="/auth/callback",
            headers={
                "Content-Type": "application/x-www-form-urlencoded",
                "Cookie": f"brainid_login_state={state}",
            },
            body=body,
        )
        self.assertEqual(response.status, 302)
        self.assertEqual(response.header("Location"), "/")
        cookie = response.header("Set-Cookie")
        self.assertIn("brainid_session=", cookie)
        session_id = cookie.split(";", 1)[0].split("=", 1)[1]
        session = auth.session_store.get(session_id, now=BASE_NOW)
        self.assertIsNotNone(session)
        self.assertEqual(session.subject, "user-42")
        self.assertEqual(session.claims["username"], "alice")
        self.assertNotIn("pass", session.claims)
        self.assertNotIn(
            "secret-password", json.dumps(session.to_dict(), ensure_ascii=False)
        )

        check = call_wsgi(
            middleware,
            path="/auth/session-check",
            headers={"Cookie": f"brainid_session={session_id}"},
        )
        self.assertEqual(check.status, 200)
        self.assertEqual(check.json()["subject"], "user-42")

        state2, _ = self.begin_login(auth)
        missing = call_wsgi(
            middleware,
            method="POST",
            path="/auth/callback",
            headers={
                "Content-Type": "application/x-www-form-urlencoded",
                "Cookie": f"brainid_login_state={state2}",
            },
            body=b"pass=leaked-password",
        )
        self.assertEqual(missing.status, 400)
        self.assertEqual(missing.json()["error"], "invalid_request")
        self.assertNotIn("leaked-password", missing.text)

        logout = call_wsgi(
            middleware,
            path="/logout",
            headers={"Cookie": f"brainid_session={session_id}"},
        )
        self.assertEqual(logout.status, 302)
        self.assertEqual(logout.header("Location"), f"{FORM_BASE}/connect/logout")
        self.assertEqual(
            logout.header("Set-Cookie"),
            "brainid_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax; Secure",
        )

    def test_jwt_post_form_and_query_merge(self):
        auth = self.jwt_auth()
        middleware = BrainIDWSGIMiddleware(dummy_wsgi_app, auth)
        state, pending = self.begin_login(auth)
        token = make_jwt_token(nonce=pending.nonce, jti="jti-wsgi-1")
        body = urllib.parse.urlencode({"id_token": token}).encode()
        response = call_wsgi(
            middleware,
            method="POST",
            path="/auth/callback",
            query="target_url=%2Ffrom-query",
            headers={
                "Content-Type": "application/x-www-form-urlencoded",
                "Cookie": f"brainid_login_state={state}",
            },
            body=body,
        )
        self.assertEqual(response.status, 302)
        self.assertEqual(response.header("Location"), "/from-query")
        cookie = response.header("Set-Cookie")
        self.assertIn("brainid_session=", cookie)

        # Form values take precedence over query values with same key.
        state2, pending2 = self.begin_login(auth)
        token2 = make_jwt_token(
            sub="user-jwt-2", nonce=pending2.nonce, jti="jti-wsgi-2"
        )
        body2 = urllib.parse.urlencode(
            {"id_token": token2, "target_url": "/from-form"}
        ).encode()
        response2 = call_wsgi(
            middleware,
            method="POST",
            path="/auth/callback",
            query="target_url=%2Ffrom-query",
            headers={
                "Content-Type": "application/x-www-form-urlencoded",
                "Cookie": f"brainid_login_state={state2}",
            },
            body=body2,
        )
        self.assertEqual(response2.status, 302)
        self.assertEqual(response2.header("Location"), "/from-form")

        # GET query still works for JWT.
        state3, pending3 = self.begin_login(auth)
        token3 = make_jwt_token(nonce=pending3.nonce, jti="jti-wsgi-3")
        response3 = call_wsgi(
            middleware,
            path="/auth/callback",
            query="id_token=" + urllib.parse.quote(token3)
            + "&target_url=%2Fget-target",
            headers={"Cookie": f"brainid_login_state={state3}"},
        )
        self.assertEqual(response3.status, 302)
        self.assertEqual(response3.header("Location"), "/get-target")

    def test_saml_post_callback_success_and_failure(self):
        auth = self.saml_auth()
        middleware = BrainIDWSGIMiddleware(dummy_wsgi_app, auth)
        saml_seed_pending(
            auth,
            state="relay-wsgi",
            request_id="_req-1",
            redirect_after="/saml-wsgi",
            now=SAML_FIXED_NOW,
        )
        _xml, encoded = build_test_saml_response(
            sign_response=True,
            response_id="_wsgi-saml-r",
            assertion_id="_wsgi-saml-a",
        )
        body = urllib.parse.urlencode(
            {"SAMLResponse": encoded, "RelayState": "relay-wsgi"}
        ).encode()
        response = call_wsgi(
            middleware,
            method="POST",
            path="/auth/callback",
            headers={
                "Content-Type": "application/x-www-form-urlencoded",
                "Cookie": "brainid_login_state=relay-wsgi",
            },
            body=body,
        )
        self.assertEqual(response.status, 302)
        self.assertEqual(response.header("Location"), "/saml-wsgi")
        cookie = response.header("Set-Cookie")
        session_id = cookie.split(";", 1)[0].split("=", 1)[1]
        session = auth.session_store.get(session_id, now=SAML_FIXED_NOW)
        self.assertEqual(session.subject, "user-1")
        self.assertEqual(session.sid, "sid-test-1")

        bad = call_wsgi(
            middleware,
            method="POST",
            path="/auth/callback",
            headers={
                "Content-Type": "application/x-www-form-urlencoded",
                "Cookie": "brainid_login_state=x",
            },
            body=b"SAMLResponse=broken&RelayState=x",
        )
        self.assertEqual(bad.status, 400)
        self.assertEqual(bad.header("Content-Type"), "application/json")
        self.assertEqual(bad.json()["error"], "invalid_request")

    def test_saml_metadata_server_error_returns_500(self):
        server = MockServer()
        try:
            server.route("GET", "/metadata", lambda _req: (500, {}, {"error": "down"}))
            config = make_saml_config(
                auth_internal_base_url=server.base_url,
                saml_idp_certificate="",
                saml_idp_metadata_url=server.base_url + "/metadata",
            )
            auth = BrainIDAuth(
                config,
                pending_login_store=self.pending_store,
                clock=support.FakeClock(SAML_FIXED_NOW),
            )
            middleware = BrainIDWSGIMiddleware(dummy_wsgi_app, auth)
            saml_seed_pending(
                auth,
                state="relay-meta500",
                request_id="_req-1",
                now=SAML_FIXED_NOW,
            )
            _xml, encoded = build_test_saml_response(
                sign_response=True,
                response_id="_meta500-wsgi-r",
                assertion_id="_meta500-wsgi-a",
            )
            body = urllib.parse.urlencode(
                {"SAMLResponse": encoded, "RelayState": "relay-meta500"}
            ).encode()
            response = call_wsgi(
                middleware,
                method="POST",
                path="/auth/callback",
                headers={
                    "Content-Type": "application/x-www-form-urlencoded",
                    "Cookie": "brainid_login_state=relay-meta500",
                },
                body=body,
            )
            self.assertEqual(response.status, 500)
            self.assertEqual(response.header("Content-Type"), "application/json")
            self.assertEqual(response.json()["error"], "server_error")
        finally:
            server.close()

    def test_callback_method_disallowed_and_unknown_passthrough(self):
        middleware = BrainIDWSGIMiddleware(dummy_wsgi_app, self.form_auth())
        for method in ("PUT", "DELETE"):
            response = call_wsgi(middleware, method=method, path="/auth/callback")
            self.assertEqual(response.status, 405)
            self.assertEqual(response.header("Allow"), "GET, POST")
        passthrough = call_wsgi(middleware, path="/other/path")
        self.assertEqual(passthrough.status, 200)
        self.assertEqual(passthrough.json(), {"app": True})


class AsgiProtocolAdapterTests(AdapterProtocolTestBase):
    def test_form_post_callback(self):
        auth = self.form_auth()
        middleware = BrainIDASGIMiddleware(dummy_asgi_app, auth)
        body = urllib.parse.urlencode(
            {"user": "alice", "pass": "secret-asgi", "uid": "uid-asgi"}
        ).encode()
        state, _pending = self.begin_login(auth)
        _scope, response = asgi_request(
            middleware,
            method="POST",
            path="/auth/callback",
            headers={
                "Content-Type": "application/x-www-form-urlencoded",
                "Cookie": f"brainid_login_state={state}",
            },
            body=body,
        )
        self.assertEqual(response.status, 302)
        self.assertEqual(response.header("Location"), "/")
        cookie = response.header("Set-Cookie")
        session_id = cookie.split(";", 1)[0].split("=", 1)[1]
        session = auth.session_store.get(session_id, now=BASE_NOW)
        self.assertEqual(session.subject, "uid-asgi")
        self.assertNotIn(
            "secret-asgi", json.dumps(session.to_dict(), ensure_ascii=False)
        )

        state2, _pending2 = self.begin_login(auth)
        _scope2, missing = asgi_request(
            middleware,
            method="POST",
            path="/auth/callback",
            headers={
                "Content-Type": "application/x-www-form-urlencoded",
                "Cookie": f"brainid_login_state={state2}",
            },
            body=b"pass=no-username",
        )
        self.assertEqual(missing.status, 400)
        self.assertEqual(missing.json()["error"], "invalid_request")

        _scope3, logout = asgi_request(
            middleware,
            method="POST",
            path="/logout",
            headers={"Cookie": f"brainid_session={session_id}"},
        )
        self.assertEqual(logout.status, 302)
        self.assertEqual(logout.header("Location"), f"{FORM_BASE}/connect/logout")

    def test_jwt_post_callback(self):
        auth = self.jwt_auth()
        middleware = BrainIDASGIMiddleware(dummy_asgi_app, auth)
        state, pending = self.begin_login(auth)
        token = make_jwt_token(
            sub="asgi-jwt-user", nonce=pending.nonce, jti="jti-asgi-1"
        )
        body = urllib.parse.urlencode(
            {"id_token": token, "target_url": "/asgi-jwt-target"}
        ).encode()
        _scope, response = asgi_request(
            middleware,
            method="POST",
            path="/auth/callback",
            headers={
                "Content-Type": "application/x-www-form-urlencoded",
                "Cookie": f"brainid_login_state={state}",
            },
            body=body,
        )
        self.assertEqual(response.status, 302)
        self.assertEqual(response.header("Location"), "/asgi-jwt-target")
        cookie = response.header("Set-Cookie")
        session_id = cookie.split(";", 1)[0].split("=", 1)[1]
        self.assertEqual(
            auth.session_store.get(session_id, now=BASE_NOW).subject, "asgi-jwt-user"
        )

    def test_saml_post_callback(self):
        auth = self.saml_auth()
        middleware = BrainIDASGIMiddleware(dummy_asgi_app, auth)
        saml_seed_pending(
            auth,
            state="relay-asgi",
            request_id="_req-1",
            redirect_after="/saml-asgi",
            now=SAML_FIXED_NOW,
        )
        _xml, encoded = build_test_saml_response(
            sign_response=True,
            response_id="_asgi-saml-r",
            assertion_id="_asgi-saml-a",
        )
        body = urllib.parse.urlencode(
            {"SAMLResponse": encoded, "RelayState": "relay-asgi"}
        ).encode()
        _scope, response = asgi_request(
            middleware,
            method="POST",
            path="/auth/callback",
            headers={
                "Content-Type": "application/x-www-form-urlencoded",
                "Cookie": "brainid_login_state=relay-asgi",
            },
            body=body,
        )
        self.assertEqual(response.status, 302)
        self.assertEqual(response.header("Location"), "/saml-asgi")
        self.assertIn("brainid_session=", response.header("Set-Cookie"))

        _scope2, bad = asgi_request(
            middleware,
            method="POST",
            path="/auth/callback",
            headers={
                "Content-Type": "application/x-www-form-urlencoded",
                "Cookie": "brainid_login_state=x",
            },
            body=b"SAMLResponse=invalid&RelayState=x",
        )
        self.assertEqual(bad.status, 400)

    def test_callback_method_disallowed(self):
        middleware = BrainIDASGIMiddleware(dummy_asgi_app, self.form_auth())
        _scope, response = asgi_request(
            middleware, method="PUT", path="/auth/callback"
        )
        self.assertEqual(response.status, 405)
        self.assertEqual(response.header("Allow"), "GET, POST")


class HttpServerProtocolAdapterTests(AdapterProtocolTestBase):
    def test_form_post_callback_and_http_handler(self):
        auth = self.form_auth()
        base = self.start_http_server(make_http_handler(auth))
        body = urllib.parse.urlencode(
            {"user": "alice", "pass": "secret-http", "uid": "uid-http"}
        ).encode()
        state, _pending = self.begin_login(auth)
        response = http_request_without_redirects(
            base + "/auth/callback",
            method="POST",
            headers={
                "Content-Type": "application/x-www-form-urlencoded",
                "Cookie": f"brainid_login_state={state}",
            },
            body=body,
        )
        self.assertEqual(response.status, 302)
        self.assertEqual(response.header("Location"), "/")
        cookie = response.header("Set-Cookie")
        session_id = cookie.split(";", 1)[0].split("=", 1)[1]
        session = auth.session_store.get(session_id, now=BASE_NOW)
        self.assertEqual(session.subject, "uid-http")
        self.assertNotIn(
            "secret-http", json.dumps(session.to_dict(), ensure_ascii=False)
        )

        check = http_request_without_redirects(
            base + "/auth/session-check",
            headers={"Cookie": f"brainid_session={session_id}"},
        )
        self.assertEqual(check.status, 200)
        self.assertEqual(check.json()["subject"], "uid-http")

        state2, _pending2 = self.begin_login(auth)
        missing = http_request_without_redirects(
            base + "/auth/callback",
            method="POST",
            headers={
                "Content-Type": "application/x-www-form-urlencoded",
                "Cookie": f"brainid_login_state={state2}",
            },
            body=b"pass=http-secret",
        )
        self.assertEqual(missing.status, 400)
        self.assertEqual(missing.json()["error"], "invalid_request")
        self.assertNotIn("http-secret", missing.text)

    def test_jwt_post_callback_http_handler(self):
        auth = self.jwt_auth()
        base = self.start_http_server(make_http_handler(auth))
        state, pending = self.begin_login(auth)
        token = make_jwt_token(
            sub="http-jwt-user", nonce=pending.nonce, jti="jti-http-1"
        )
        body = urllib.parse.urlencode(
            {"id_token": token, "target_url": "/http-jwt"}
        ).encode()
        response = http_request_without_redirects(
            base + "/auth/callback",
            method="POST",
            headers={
                "Content-Type": "application/x-www-form-urlencoded",
                "Cookie": f"brainid_login_state={state}",
            },
            body=body,
        )
        self.assertEqual(response.status, 302)
        self.assertEqual(response.header("Location"), "/http-jwt")
        self.assertIn("brainid_session=", response.header("Set-Cookie"))

    def test_saml_post_callback_http_handler(self):
        auth = self.saml_auth()
        base = self.start_http_server(make_http_handler(auth))
        saml_seed_pending(
            auth,
            state="relay-http",
            request_id="_req-1",
            redirect_after="/saml-http",
            now=SAML_FIXED_NOW,
        )
        _xml, encoded = build_test_saml_response(
            sign_response=True,
            response_id="_http-saml-r",
            assertion_id="_http-saml-a",
        )
        body = urllib.parse.urlencode(
            {"SAMLResponse": encoded, "RelayState": "relay-http"}
        ).encode()
        response = http_request_without_redirects(
            base + "/auth/callback",
            method="POST",
            headers={
                "Content-Type": "application/x-www-form-urlencoded",
                "Cookie": "brainid_login_state=relay-http",
            },
            body=body,
        )
        self.assertEqual(response.status, 302)
        self.assertEqual(response.header("Location"), "/saml-http")
        self.assertIn("brainid_session=", response.header("Set-Cookie"))

        logout = http_request_without_redirects(
            base + "/logout",
            headers={
                "Cookie": response.header("Set-Cookie").split(";", 1)[0]
            },
        )
        self.assertEqual(logout.status, 302)
        self.assertEqual(logout.header("Location"), f"{FORM_BASE}/connect/logout")


if __name__ == "__main__":
    unittest.main()
