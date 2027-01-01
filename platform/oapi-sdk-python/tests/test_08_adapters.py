import json
import os
import sys
import threading
import unittest
import urllib.parse
from http.server import ThreadingHTTPServer
from urllib.parse import urlsplit

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import support
from support import (
    APP_CODE,
    BASE_NOW,
    CLIENT_ID,
    KEY1,
    MockServer,
    PeekPendingStore,
    asgi_request,
    call_wsgi,
    http_request_without_redirects,
    install_jwks_routes,
    make_config,
    make_id_token,
    make_logout_token,
    make_session,
    token_response,
)

from oapi_sdk import (
    BrainIDASGIMiddleware,
    BrainIDAuth,
    BrainIDRouter,
    BrainIDWSGIMiddleware,
    HttpRequest,
    HttpResponse,
    make_http_handler,
    resolve_authenticated_session,
    route_request,
)


class AdapterTestBase(unittest.TestCase):
    def setUp(self):
        self.server = MockServer()
        install_jwks_routes(self.server, app_code=APP_CODE)
        self.config = make_config(self.server)
        self.clock = support.FakeClock(BASE_NOW)
        self.pending_store = PeekPendingStore()
        self.auth = BrainIDAuth(
            self.config, pending_login_store=self.pending_store, clock=self.clock
        )
        self.token_error = None
        self.server.route("POST", f"/connect/{APP_CODE}/token", self._token_handler)
        self.http_server = None
        self.http_thread = None

    def tearDown(self):
        if self.http_server is not None:
            self.http_server.shutdown()
            self.http_server.server_close()
        if self.http_thread is not None:
            self.http_thread.join(timeout=5)
        self.server.close()

    def _token_handler(self, req):
        if self.token_error is not None:
            status, payload = self.token_error
            return status, {"Content-Type": "application/json"}, payload
        pending = list(self.pending_store.saved.values())[-1]
        id_token = make_id_token(now=BASE_NOW, nonce=pending.nonce, kid="key1")
        return 200, {"Content-Type": "application/json"}, token_response(id_token)

    def make_auth(self, config):
        return BrainIDAuth(config, pending_login_store=self.pending_store, clock=self.clock)

    def start_http_server(self, handler_cls):
        self.http_server = ThreadingHTTPServer(("127.0.0.1", 0), handler_cls)
        self.http_server.daemon_threads = True
        self.http_thread = threading.Thread(
            target=self.http_server.serve_forever, daemon=True
        )
        self.http_thread.start()
        host, port = self.http_server.server_address
        return f"http://{host}:{port}"

    def login_and_callback_wsgi(self, middleware, redirect_after_query=""):
        login = call_wsgi(
            middleware,
            path="/auth/login",
            query=("redirect_after=" + redirect_after_query) if redirect_after_query else "",
        )
        self.assertEqual(login.status, 302)
        state = support.parse_query_values(login.header("Location"))["state"]
        state_cookie = login.header("Set-Cookie").split(";", 1)[0]
        self.assertTrue(state_cookie.startswith("brainid_login_state="))
        callback = call_wsgi(
            middleware,
            path="/auth/callback",
            query=f"code=code-1&state={state}",
            headers={"Cookie": state_cookie},
        )
        self.assertEqual(callback.status, 302)
        return callback


class _DummyWsgiApp:
    def __init__(self):
        self.called = 0
        self.last_environ = None

    def __call__(self, environ, start_response):
        self.called += 1
        self.last_environ = environ
        session = environ.get("brainid.session")
        auth_result = environ.get("brainid.auth_result")
        payload = json.dumps(
            {
                "session": None if session is None else session.session_id,
                "subject": None if session is None else session.subject,
                "authenticated": bool(auth_result and auth_result.authenticated),
                "path": environ.get("PATH_INFO"),
            }
        ).encode("utf-8")
        start_response(
            "200 OK",
            [("Content-Type", "application/json"), ("Content-Length", str(len(payload)))],
        )
        return [payload]


class _DummyAsgiApp:
    def __init__(self):
        self.called = 0
        self.last_scope = None

    async def __call__(self, scope, receive, send):
        self.called += 1
        self.last_scope = scope
        if scope.get("type") != "http":
            await send({"type": "websocket.accept"})
            return
        session = scope.get("brainid.session")
        auth_result = scope.get("brainid.auth_result")
        payload = json.dumps(
            {
                "session": None if session is None else session.session_id,
                "subject": None if session is None else session.subject,
                "authenticated": bool(auth_result and auth_result.authenticated),
                "path": scope.get("path"),
            }
        ).encode("utf-8")
        await send(
            {
                "type": "http.response.start",
                "status": 200,
                "headers": [
                    (b"content-type", b"application/json"),
                    (b"content-length", str(len(payload)).encode()),
                ],
            }
        )
        await send({"type": "http.response.body", "body": payload})


class WsgiAdapterTests(AdapterTestBase):
    def setUp(self):
        super().setUp()
        self.app = _DummyWsgiApp()
        self.middleware = BrainIDWSGIMiddleware(self.app, self.auth)

    def test_login_redirect_and_query_decoding(self):
        response = call_wsgi(
            self.middleware,
            path="/auth/login",
            query="redirect_after=%2Fdashboard%3Fa%3D1%26b%3D2",
        )
        self.assertEqual(response.status, 302)
        self.assertEqual(response.header("Cache-Control"), "no-store")
        self.assertEqual(response.body, b"")
        location = response.header("Location")
        parsed = urlsplit(location)
        self.assertEqual(
            f"{parsed.scheme}://{parsed.netloc}{parsed.path}",
            self.config.authorization_endpoint,
        )
        params = support.parse_query_values(location)
        self.assertEqual(params["response_type"], "code")
        self.assertEqual(params["client_id"], CLIENT_ID)
        self.assertEqual(params["code_challenge_method"], "S256")
        self.assertEqual(
            self.pending_store.saved[params["state"]].redirect_after,
            "/dashboard?a=1&b=2",
        )
        self.assertEqual(self.app.called, 0)

    def test_callback_sets_cookie_and_creates_session(self):
        login = call_wsgi(
            self.middleware,
            path="/auth/login",
            query="redirect_after=%2Fdashboard%3Fx%3D1",
        )
        params = support.parse_query_values(login.header("Location"))
        state = params["state"]
        state_cookie = login.header("Set-Cookie").split(";", 1)[0]
        self.assertTrue(state_cookie.startswith("brainid_login_state="))
        response = call_wsgi(
            self.middleware,
            path="/auth/callback",
            query=f"code=code-1&state={state}",
            headers={"Cookie": state_cookie},
        )
        self.assertEqual(response.status, 302)
        self.assertEqual(response.header("Location"), "/dashboard?x=1")
        self.assertEqual(response.header("Cache-Control"), "no-store")
        cookie = response.header("Set-Cookie")
        self.assertRegex(
            cookie,
            r"^brainid_session=[0-9a-f-]{36}; Path=/; Max-Age=1800; HttpOnly; SameSite=Lax$",
        )
        session_id = cookie.split(";", 1)[0].split("=", 1)[1]
        stored = self.auth.session_store.get(session_id, now=BASE_NOW)
        self.assertIsNotNone(stored)
        self.assertEqual(stored.subject, "user-1")
        self.assertEqual(stored.sid, "sid-1")

    def test_callback_secure_cookie_flag(self):
        config = make_config(self.server, cookie_secure=True)
        auth = self.make_auth(config)
        middleware = BrainIDWSGIMiddleware(self.app, auth)
        response = self.login_and_callback_wsgi(middleware)
        self.assertTrue(response.header("Set-Cookie").endswith("; Secure"))

    def test_callback_errors_return_400_json(self):
        response = call_wsgi(
            self.middleware,
            path="/auth/callback",
            query="code=c&state=bad-state",
        )
        self.assertEqual(response.status, 400)
        self.assertEqual(response.header("Content-Type"), "application/json")
        self.assertEqual(response.header("Cache-Control"), "no-store")
        body = response.json()
        self.assertEqual(body["error"], "invalid_request")
        self.assertIn("state", body["error_description"])

        error_response = call_wsgi(
            self.middleware,
            path="/auth/callback",
            query="error=access_denied&error_description=user%20denied",
        )
        self.assertEqual(error_response.status, 400)
        self.assertIn("access_denied", error_response.json()["error_description"])

    def test_callback_method_not_allowed(self):
        for method in ("PUT", "DELETE"):
            with self.subTest(method=method):
                response = call_wsgi(self.middleware, method=method, path="/auth/callback")
                self.assertEqual(response.status, 405)
                self.assertEqual(response.header("Allow"), "GET, POST")

    def test_logout_notification_400_and_200(self):
        response = call_wsgi(
            self.middleware,
            method="GET",
            path=f"/logout/connect/back-channel/{APP_CODE}",
        )
        self.assertEqual(response.status, 405)
        self.assertEqual(response.header("Allow"), "POST")

        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1"), now=BASE_NOW
        )
        bad = call_wsgi(
            self.middleware,
            method="POST",
            path=f"/logout/connect/back-channel/{APP_CODE}",
            headers={"Content-Type": "application/jwt"},
            body=b"bad-token",
        )
        self.assertEqual(bad.status, 400)
        self.assertEqual(bad.header("Content-Type"), "application/json")
        self.assertEqual(bad.header("Cache-Control"), "no-store")
        self.assertEqual(bad.json()["error"], "invalid_request")

        token = make_logout_token(jti="wsgi-logout-jti", sid="sid-1")
        good = call_wsgi(
            self.middleware,
            method="POST",
            path=f"/logout/connect/back-channel/{APP_CODE}",
            headers={"Content-Type": "application/jwt"},
            body=token.encode(),
        )
        self.assertEqual(good.status, 200)
        self.assertEqual(good.json(), {"ok": True})
        self.assertIsNone(self.auth.session_store.get("s1", now=BASE_NOW))

    def test_logout_notification_form_and_body_too_large(self):
        token = make_logout_token(jti="wsgi-form-jti", sid="sid-1")
        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1"), now=BASE_NOW
        )
        form = urllib.parse.urlencode({"logout_token": token}).encode()
        response = call_wsgi(
            self.middleware,
            method="POST",
            path=f"/logout/connect/back-channel/{APP_CODE}",
            headers={"Content-Type": "application/x-www-form-urlencoded"},
            body=form,
        )
        self.assertEqual(response.status, 200)
        self.assertEqual(response.json(), {"ok": True})

        large = call_wsgi(
            self.middleware,
            method="POST",
            path=f"/logout/connect/back-channel/{APP_CODE}",
            headers={"Content-Type": "application/jwt"},
            body=b"a" * (128 * 1024 + 1),
        )
        self.assertEqual(large.status, 400)
        self.assertEqual(large.json()["error_description"], "body too large")

    def test_logout_route_clears_cookie_and_redirects(self):
        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1", id_token="id-token-1"),
            now=BASE_NOW,
        )
        response = call_wsgi(
            self.middleware,
            path="/logout",
            headers={"Cookie": "brainid_session=s1"},
        )
        self.assertEqual(response.status, 302)
        self.assertEqual(response.header("Cache-Control"), "no-store")
        self.assertEqual(
            response.header("Set-Cookie"),
            "brainid_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax",
        )
        location = response.header("Location")
        self.assertTrue(location.startswith("http://auth.test/connect/logout?"))
        params = support.parse_query_values(location)
        self.assertEqual(params["id_token_hint"], "id-token-1")
        self.assertEqual(params["client_id"], CLIENT_ID)
        self.assertEqual(params["post_logout_redirect_uri"], self.config.post_logout_redirect_uri)
        self.assertRegex(params["state"], r"^[A-Za-z0-9_-]{32}$")
        self.assertIsNone(self.auth.session_store.get("s1", now=BASE_NOW))

        response_post = call_wsgi(
            self.middleware, method="POST", path="/logout", headers={}
        )
        self.assertEqual(response_post.status, 302)
        self.assertEqual(response_post.header("Location"), "http://auth.test/connect/logout")

        response_del = call_wsgi(self.middleware, method="DELETE", path="/logout")
        self.assertEqual(response_del.status, 405)
        self.assertEqual(response_del.header("Allow"), "GET, POST")

    def test_session_check_route(self):
        response = call_wsgi(self.middleware, path="/auth/session-check")
        self.assertEqual(response.status, 401)
        self.assertEqual(response.header("Cache-Control"), "no-store")
        self.assertEqual(response.json(), {"authenticated": False})

        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1"), now=BASE_NOW
        )
        ok = call_wsgi(
            self.middleware,
            path="/auth/session-check",
            headers={"Cookie": "brainid_session=s1"},
        )
        self.assertEqual(ok.status, 200)
        self.assertEqual(
            ok.json(),
            {
                "authenticated": True,
                "subject": "user-1",
                "sid": "sid-1",
                "session_id": "s1",
            },
        )
        bearer = make_token_for_bearer()
        ok_bearer = call_wsgi(
            self.middleware,
            method="POST",
            path="/auth/session-check",
            headers={"Authorization": f"Bearer {bearer}"},
        )
        self.assertEqual(ok_bearer.status, 200)
        self.assertIsNone(ok_bearer.json()["session_id"])

        not_allowed = call_wsgi(self.middleware, method="PUT", path="/auth/session-check")
        self.assertEqual(not_allowed.status, 405)
        self.assertEqual(not_allowed.header("Allow"), "GET, POST")

    def test_unknown_path_passthrough_and_session_injection(self):
        response = call_wsgi(self.middleware, path="/app/page")
        self.assertEqual(response.status, 200)
        self.assertEqual(response.json()["session"], None)
        self.assertEqual(response.json()["authenticated"], False)
        self.assertIn("brainid.session", self.app.last_environ)
        self.assertIsNone(self.app.last_environ["brainid.session"])

        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1"), now=BASE_NOW
        )
        response2 = call_wsgi(
            self.middleware,
            path="/app/page",
            headers={"Cookie": "brainid_session=s1"},
        )
        self.assertEqual(response2.status, 200)
        self.assertEqual(response2.json()["session"], "s1")
        self.assertIsNotNone(self.app.last_environ["brainid.session"])
        self.assertEqual(self.app.last_environ["brainid.session"].subject, "user-1")

    def test_protected_prefixes_401_and_redirect(self):
        middleware = BrainIDWSGIMiddleware(
            self.app, self.auth, protected_prefixes=["/app"]
        )
        response = call_wsgi(middleware, path="/app/page")
        self.assertEqual(response.status, 401)
        self.assertEqual(response.header("Content-Type"), "application/json")
        self.assertEqual(response.header("Cache-Control"), "no-store")
        self.assertEqual(response.json(), {"error": "unauthorized"})
        self.assertEqual(self.app.called, 0)

        # Boundary: /application is not under /app.
        boundary = call_wsgi(middleware, path="/application")
        self.assertEqual(boundary.status, 200)

        redirect_mw = BrainIDWSGIMiddleware(
            self.app,
            self.auth,
            protected_prefixes=["/app"],
            redirect_to_login=True,
        )
        redirect = call_wsgi(redirect_mw, path="/app/page", query="x=1&y=a%20b")
        self.assertEqual(redirect.status, 302)
        self.assertEqual(redirect.header("Cache-Control"), "no-store")
        location = redirect.header("Location")
        self.assertTrue(location.startswith("/auth/login?redirect_after="))
        self.assertEqual(
            support.parse_query_values(location)["redirect_after"],
            "/app/page?x=1&y=a%20b",
        )

        # Protected with valid cookie passes.
        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1"), now=BASE_NOW
        )
        allowed = call_wsgi(
            middleware,
            path="/app/page",
            headers={"Cookie": "brainid_session=s1"},
        )
        self.assertEqual(allowed.status, 200)
        self.assertEqual(allowed.json()["session"], "s1")

        # Bearer authentication also satisfies protection.
        bearer = make_token_for_bearer()
        allowed_bearer = call_wsgi(
            middleware,
            path="/app/page",
            headers={"Authorization": f"Bearer {bearer}"},
        )
        self.assertEqual(allowed_bearer.status, 200)
        self.assertEqual(allowed_bearer.json()["authenticated"], True)

        # SDK routes remain reachable even when "/" is protected.
        all_protected = BrainIDWSGIMiddleware(
            self.app, self.auth, protected_prefixes=["/"]
        )
        login_response = call_wsgi(all_protected, path="/auth/login")
        self.assertEqual(login_response.status, 302)


class AsgiAdapterTests(AdapterTestBase):
    def setUp(self):
        super().setUp()
        self.app = _DummyAsgiApp()
        self.middleware = BrainIDASGIMiddleware(self.app, self.auth)

    def test_login_redirect_and_query_decoding(self):
        _scope, response = asgi_request(
            self.middleware,
            path="/auth/login",
            query="redirect_after=%2Fasgi%2Fdash%3Fx%3D1",
        )
        self.assertEqual(response.status, 302)
        self.assertEqual(response.header("Cache-Control"), "no-store")
        parsed = urlsplit(response.header("Location"))
        self.assertEqual(
            f"{parsed.scheme}://{parsed.netloc}{parsed.path}",
            self.config.authorization_endpoint,
        )
        params = support.parse_query_values(response.header("Location"))
        self.assertEqual(params["response_type"], "code")
        self.assertEqual(params["code_challenge_method"], "S256")
        self.assertEqual(
            self.pending_store.saved[params["state"]].redirect_after,
            "/asgi/dash?x=1",
        )
        self.assertEqual(self.app.called, 0)

    def test_callback_sets_cookie_and_creates_session(self):
        _scope, login = asgi_request(
            self.middleware,
            path="/auth/login",
            query="redirect_after=%2Fasgi%2Fhome",
        )
        state = support.parse_query_values(login.header("Location"))["state"]
        state_cookie = login.header("Set-Cookie").split(";", 1)[0]
        self.assertTrue(state_cookie.startswith("brainid_login_state="))
        _scope2, callback = asgi_request(
            self.middleware,
            path="/auth/callback",
            query=f"code=code-1&state={state}",
            headers={"Cookie": state_cookie},
        )
        self.assertEqual(callback.status, 302)
        self.assertEqual(callback.header("Location"), "/asgi/home")
        self.assertEqual(callback.header("Cache-Control"), "no-store")
        cookie = callback.header("Set-Cookie")
        self.assertRegex(
            cookie,
            r"^brainid_session=[0-9a-f-]{36}; Path=/; Max-Age=1800; HttpOnly; SameSite=Lax$",
        )
        session_id = cookie.split(";", 1)[0].split("=", 1)[1]
        self.assertIsNotNone(self.auth.session_store.get(session_id, now=BASE_NOW))

    def test_callback_failure_returns_400(self):
        _scope, response = asgi_request(
            self.middleware,
            path="/auth/callback",
            query="code=c&state=invalid",
        )
        self.assertEqual(response.status, 400)
        self.assertEqual(response.header("Content-Type"), "application/json")
        self.assertEqual(response.json()["error"], "invalid_request")

    def test_logout_notification_400_and_200(self):
        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1"), now=BASE_NOW
        )
        _scope, bad = asgi_request(
            self.middleware,
            method="POST",
            path=f"/logout/connect/back-channel/{APP_CODE}",
            headers={"Content-Type": "application/jwt"},
            body=b"invalid",
        )
        self.assertEqual(bad.status, 400)
        self.assertEqual(bad.header("Content-Type"), "application/json")
        self.assertEqual(bad.header("Cache-Control"), "no-store")

        token = make_logout_token(jti="asgi-logout-jti", sid="sid-1")
        _scope2, good = asgi_request(
            self.middleware,
            method="POST",
            path=f"/logout/connect/back-channel/{APP_CODE}",
            headers={"Content-Type": "application/jwt"},
            body=token.encode(),
        )
        self.assertEqual(good.status, 200)
        self.assertEqual(good.json(), {"ok": True})
        self.assertIsNone(self.auth.session_store.get("s1", now=BASE_NOW))

    def test_logout_notification_body_too_large(self):
        _scope, response = asgi_request(
            self.middleware,
            method="POST",
            path=f"/logout/connect/back-channel/{APP_CODE}",
            headers={"Content-Type": "application/jwt"},
            body=b"a" * (128 * 1024 + 10),
        )
        self.assertEqual(response.status, 400)
        self.assertEqual(response.json()["error_description"], "body too large")

    def test_logout_route(self):
        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1", id_token="id-token-1"),
            now=BASE_NOW,
        )
        _scope, response = asgi_request(
            self.middleware,
            method="POST",
            path="/logout",
            headers={"Cookie": "brainid_session=s1"},
        )
        self.assertEqual(response.status, 302)
        self.assertEqual(response.header("Cache-Control"), "no-store")
        self.assertEqual(
            response.header("Set-Cookie"),
            "brainid_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax",
        )
        self.assertTrue(response.header("Location").startswith("http://auth.test/connect/logout?"))
        self.assertIsNone(self.auth.session_store.get("s1", now=BASE_NOW))
        _scope2, not_allowed = asgi_request(
            self.middleware, method="DELETE", path="/logout"
        )
        self.assertEqual(not_allowed.status, 405)
        self.assertEqual(not_allowed.header("Allow"), "GET, POST")

    def test_session_check_route(self):
        _scope, response = asgi_request(self.middleware, path="/auth/session-check")
        self.assertEqual(response.status, 401)
        self.assertEqual(response.header("Cache-Control"), "no-store")
        self.assertEqual(response.json(), {"authenticated": False})

        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1"), now=BASE_NOW
        )
        _scope2, ok = asgi_request(
            self.middleware,
            path="/auth/session-check",
            headers={"Cookie": "brainid_session=s1"},
        )
        self.assertEqual(ok.status, 200)
        self.assertEqual(ok.json()["session_id"], "s1")

        _scope3, not_allowed = asgi_request(
            self.middleware, method="PUT", path="/auth/session-check"
        )
        self.assertEqual(not_allowed.status, 405)
        self.assertEqual(not_allowed.header("Allow"), "GET, POST")

    def test_session_injection_and_protected_prefixes(self):
        _scope, response = asgi_request(self.middleware, path="/app/page")
        self.assertEqual(response.status, 200)
        self.assertIn("brainid.session", _scope)
        self.assertIsNone(_scope["brainid.session"])

        middleware = BrainIDASGIMiddleware(
            self.app, self.auth, protected_prefixes=["/app"]
        )
        _scope2, unauth = asgi_request(middleware, path="/app/page")
        self.assertEqual(unauth.status, 401)
        self.assertEqual(unauth.json(), {"error": "unauthorized"})
        self.assertEqual(self.app.called, 1)  # only the first middleware call reached the app

        redirect_mw = BrainIDASGIMiddleware(
            self.app,
            self.auth,
            protected_prefixes=["/app"],
            unauthorized_mode="redirect",
        )
        _scope3, redirect = asgi_request(redirect_mw, path="/app/page", query="x=1")
        self.assertEqual(redirect.status, 302)
        self.assertEqual(
            support.parse_query_values(redirect.header("Location"))["redirect_after"],
            "/app/page?x=1",
        )

        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1"), now=BASE_NOW
        )
        _scope4, allowed = asgi_request(
            middleware,
            path="/app/page",
            headers={"Cookie": "brainid_session=s1"},
        )
        self.assertEqual(allowed.status, 200)
        self.assertEqual(_scope4["brainid.session"].session_id, "s1")

    def test_non_http_scope_passthrough(self):
        scope, response = asgi_request(
            self.middleware,
            path="/ignored",
            scope_extra={"type": "websocket"},
        )
        self.assertIsNone(response)
        self.assertEqual(scope["type"], "websocket")
        self.assertEqual(self.app.called, 1)
        self.assertIsNone(self.app.last_scope.get("brainid.session"))


class HttpServerAdapterTests(AdapterTestBase):
    def test_full_http_server_flow(self):
        handler = make_http_handler(self.auth)
        base = self.start_http_server(handler)

        login = http_request_without_redirects(base + "/auth/login?redirect_after=%2Fdash")
        self.assertEqual(login.status, 302)
        self.assertEqual(login.header("Cache-Control"), "no-store")
        state = support.parse_query_values(login.header("Location"))["state"]
        state_cookie = login.header("Set-Cookie").split(";", 1)[0]
        self.assertTrue(state_cookie.startswith("brainid_login_state="))

        callback = http_request_without_redirects(
            base + f"/auth/callback?code=c1&state={state}",
            headers={"Cookie": state_cookie},
        )
        self.assertEqual(callback.status, 302)
        self.assertEqual(callback.header("Location"), "/dash")
        cookie = callback.header("Set-Cookie")
        self.assertRegex(
            cookie,
            r"^brainid_session=[0-9a-f-]{36}; Path=/; Max-Age=1800; HttpOnly; SameSite=Lax$",
        )
        session_id = cookie.split(";", 1)[0].split("=", 1)[1]

        check_unauth = http_request_without_redirects(base + "/auth/session-check")
        self.assertEqual(check_unauth.status, 401)
        self.assertEqual(check_unauth.json(), {"authenticated": False})

        check = http_request_without_redirects(
            base + "/auth/session-check",
            headers={"Cookie": f"brainid_session={session_id}"},
        )
        self.assertEqual(check.status, 200)
        self.assertEqual(check.json()["session_id"], session_id)

        bad_notify = http_request_without_redirects(
            base + f"/logout/connect/back-channel/{APP_CODE}",
            method="POST",
            headers={"Content-Type": "application/jwt"},
            body=b"bad",
        )
        self.assertEqual(bad_notify.status, 400)

        token = make_logout_token(jti="http-logout-jti", sid="sid-1")
        good_notify = http_request_without_redirects(
            base + f"/logout/connect/back-channel/{APP_CODE}",
            method="POST",
            headers={"Content-Type": "application/jwt"},
            body=token.encode(),
        )
        self.assertEqual(good_notify.status, 200)
        self.assertEqual(good_notify.json(), {"ok": True})

        # Session was deleted by logout notification.
        check_after = http_request_without_redirects(
            base + "/auth/session-check",
            headers={"Cookie": f"brainid_session={session_id}"},
        )
        self.assertEqual(check_after.status, 401)

        logout = http_request_without_redirects(
            base + "/logout", headers={"Cookie": f"brainid_session={session_id}"}
        )
        self.assertEqual(logout.status, 302)
        self.assertEqual(logout.header("Location"), "http://auth.test/connect/logout")
        self.assertEqual(
            logout.header("Set-Cookie"),
            "brainid_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax",
        )

        not_found = http_request_without_redirects(base + "/unknown")
        self.assertEqual(not_found.status, 404)
        self.assertEqual(not_found.header("Content-Type"), "application/json")
        self.assertEqual(not_found.json(), {"error": "not_found"})

    def test_http_handler_protected_prefix_and_delegate(self):
        delegate = lambda req: HttpResponse(
            200,
            {"Content-Type": "application/json", "Cache-Control": "no-store"},
            json.dumps({"delegated": req.path}).encode(),
        )
        handler = make_http_handler(
            self.auth, delegate=delegate, protected_prefixes=["/app"]
        )
        base = self.start_http_server(handler)
        unauthorized = http_request_without_redirects(base + "/app/page")
        self.assertEqual(unauthorized.status, 401)
        self.assertEqual(unauthorized.json(), {"error": "unauthorized"})

        public = http_request_without_redirects(base + "/public/page")
        self.assertEqual(public.status, 200)
        self.assertEqual(public.json(), {"delegated": "/public/page"})

        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1"), now=BASE_NOW
        )
        authorized = http_request_without_redirects(
            base + "/app/page", headers={"Cookie": "brainid_session=s1"}
        )
        self.assertEqual(authorized.status, 200)
        self.assertEqual(authorized.json(), {"delegated": "/app/page"})

    def test_http_handler_redirect_mode(self):
        handler = make_http_handler(
            self.auth,
            protected_prefixes=["/app"],
            unauthorized_mode="redirect",
        )
        base = self.start_http_server(handler)
        response = http_request_without_redirects(base + "/app/page?x=1")
        self.assertEqual(response.status, 302)
        self.assertEqual(
            support.parse_query_values(response.header("Location"))["redirect_after"],
            "/app/page?x=1",
        )


class RouterTests(AdapterTestBase):
    def test_route_request_and_inline_query(self):
        response = route_request(
            self.auth, HttpRequest(method="GET", path="/auth/login?redirect_after=/inline")
        )
        self.assertEqual(response.status, 302)
        state = support.parse_query_values(response.header("Location"))["state"]
        self.assertEqual(self.pending_store.saved[state].redirect_after, "/inline")
        self.assertIsNone(
            route_request(self.auth, HttpRequest(method="GET", path="/not-a-route"))
        )

    def test_router_matches_paths(self):
        router = BrainIDRouter(self.auth)
        for path in (
            "/auth/login",
            "/auth/callback",
            "/logout",
            "/auth/session-check",
            f"/logout/connect/back-channel/{APP_CODE}",
        ):
            self.assertTrue(router.matches_path(path))
        self.assertFalse(router.matches_path("/other"))

    def test_module_level_resolve_authenticated_session(self):
        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1"), now=BASE_NOW
        )
        result = resolve_authenticated_session(self.auth, {"Cookie": "brainid_session=s1"})
        self.assertTrue(result.authenticated)
        self.assertEqual(result.session_id, "s1")
        unauth = resolve_authenticated_session(self.auth, {})
        self.assertFalse(unauth.authenticated)


def make_token_for_bearer():
    from support import make_access_token

    return make_access_token(now=BASE_NOW)


if __name__ == "__main__":
    unittest.main()
