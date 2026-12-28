import base64
import json
import os
import sys
import unittest
from urllib.parse import urlsplit

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import support
from support import (
    APP_CODE,
    BASE_NOW,
    CLIENT_ID,
    CLIENT_SECRET,
    KEY1,
    KEY2,
    MockServer,
    install_jwks_routes,
    make_access_token,
    make_config,
    make_logout_token,
    make_session,
)

from oapi_sdk import BrainIDAuth, HttpRequest, LogoutKind
from oapi_sdk.errors import InvalidToken


class SessionTestCase(unittest.TestCase):
    def setUp(self):
        self.server = MockServer()
        install_jwks_routes(self.server, app_code=APP_CODE)
        self.config = make_config(
            self.server,
            session_ttl_seconds=1800,
            revocation_ttl_seconds=3600,
        )
        self.clock = support.FakeClock(BASE_NOW)
        self.auth = BrainIDAuth(self.config, clock=self.clock)
        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1", id_token="id-token-1"),
            now=BASE_NOW,
        )

    def tearDown(self):
        self.server.close()


class SessionCheckTests(SessionTestCase):
    def test_session_cookie_authenticated(self):
        response = self.auth.handle_session_check(
            {"Cookie": "other=1; brainid_session=s1"}, method="GET"
        )
        self.assertEqual(response.status, 200)
        self.assertEqual(response.header("Content-Type"), "application/json")
        self.assertEqual(response.header("Cache-Control"), "no-store")
        self.assertEqual(
            response.json(),
            {
                "authenticated": True,
                "subject": "user-1",
                "sid": "sid-1",
                "session_id": "s1",
            },
        )
        stored = self.auth.session_store.get("s1", now=BASE_NOW)
        self.assertEqual(stored.last_accessed_at, BASE_NOW)

    def test_post_method_allowed_and_http_request_input(self):
        response = self.auth.handle_session_check(
            {"cookie": "brainid_session=s1"}, method="POST"
        )
        self.assertEqual(response.status, 200)
        request = HttpRequest(
            method="POST", headers={"Cookie": "brainid_session=s1"}
        )
        response2 = self.auth.handle_session_check(request)
        self.assertEqual(response2.status, 200)

    def test_disallowed_method_returns_405(self):
        for method in ("PUT", "DELETE", "PATCH"):
            with self.subTest(method=method):
                response = self.auth.handle_session_check(
                    {"Cookie": "brainid_session=s1"}, method=method
                )
                self.assertEqual(response.status, 405)
                self.assertEqual(response.header("Allow"), "GET, POST")
                self.assertEqual(response.header("Content-Type"), "application/json")
                self.assertEqual(response.header("Cache-Control"), "no-store")
                self.assertEqual(response.json(), {"error": "method_not_allowed"})

    def test_missing_or_invalid_credentials_return_401(self):
        for headers in ({}, {"Cookie": "brainid_session=unknown"}, {"Cookie": "x=1"}, None):
            with self.subTest(headers=headers):
                response = self.auth.handle_session_check(headers)
                self.assertEqual(response.status, 401)
                self.assertEqual(response.header("Content-Type"), "application/json")
                self.assertEqual(response.header("Cache-Control"), "no-store")
                self.assertEqual(response.json(), {"authenticated": False})

    def test_expired_session_returns_401(self):
        self.clock.advance(1800)
        response = self.auth.handle_session_check({"Cookie": "brainid_session=s1"})
        self.assertEqual(response.status, 401)
        self.assertIsNone(self.auth.session_store.get("s1", now=self.clock.current))

    def test_local_logout_invalidates_session_check(self):
        logout = self.auth.handle_local_logout(headers={"Cookie": "brainid_session=s1"})
        self.assertEqual(logout.status, 302)
        response = self.auth.handle_session_check({"Cookie": "brainid_session=s1"})
        self.assertEqual(response.status, 401)

    def test_logout_notification_invalidates_session_check(self):
        token = make_logout_token(jti="notify-jti", sid="sid-1")
        response = self.auth.handle_logout_notification(
            method="POST", content_type="application/jwt", body=token.encode()
        )
        self.assertEqual(response.status, 200)
        self.assertEqual(
            self.auth.handle_session_check({"Cookie": "brainid_session=s1"}).status,
            401,
        )

    def test_revoked_sid_and_subject_invalidate_session_check(self):
        self.auth.revocation_store.mark_revoked_sid("sid-1", 3600, now=BASE_NOW)
        response = self.auth.handle_session_check({"Cookie": "brainid_session=s1"})
        self.assertEqual(response.status, 401)
        self.assertIsNone(self.auth.session_store.get("s1", now=BASE_NOW))

        self.auth.session_store.save(
            make_session("s2", subject="user-2", sid="sid-2"), now=BASE_NOW
        )
        self.auth.revocation_store.mark_revoked_subject("user-2", 3600, now=BASE_NOW)
        response2 = self.auth.handle_session_check({"Cookie": "brainid_session=s2"})
        self.assertEqual(response2.status, 401)

    def test_bearer_valid_and_invalid(self):
        token = make_access_token(now=BASE_NOW)
        response = self.auth.handle_session_check(
            {"Authorization": f"Bearer {token}"}
        )
        self.assertEqual(response.status, 200)
        self.assertEqual(
            response.json(),
            {
                "authenticated": True,
                "subject": "user-1",
                "sid": "sid-1",
                "session_id": None,
            },
        )
        # Scheme is case-insensitive.
        response2 = self.auth.handle_session_check(
            {"authorization": f"bearer {token}"}
        )
        self.assertEqual(response2.status, 200)

        invalid_tokens = [
            "opaque-token",
            make_access_token(now=BASE_NOW, exp=BASE_NOW - 300),
            make_access_token(now=BASE_NOW, aud="other"),
            make_access_token(key=KEY2, kid="key1", now=BASE_NOW),
            "not.a.jwt",
        ]
        for bad in invalid_tokens:
            with self.subTest(token=bad[:20]):
                response = self.auth.handle_session_check(
                    {"Authorization": f"Bearer {bad}"}
                )
                self.assertEqual(response.status, 401)

    def test_bearer_revoked_returns_401(self):
        sid_token = make_access_token(now=BASE_NOW, sid="bearer-sid", jti="jti-sid", sub="user-9")
        self.auth.revocation_store.mark_revoked_sid("bearer-sid", 3600, now=BASE_NOW)
        self.assertEqual(
            self.auth.handle_session_check({"Authorization": f"Bearer {sid_token}"}).status,
            401,
        )
        sub_token = make_access_token(now=BASE_NOW, sub="revoked-user", sid="ok-sid", jti="jti-sub")
        self.auth.revocation_store.mark_revoked_subject("revoked-user", 3600, now=BASE_NOW)
        self.assertEqual(
            self.auth.handle_session_check({"Authorization": f"Bearer {sub_token}"}).status,
            401,
        )
        jti_token = make_access_token(now=BASE_NOW, sid="ok-sid-2", jti="revoked-jti")
        self.auth.revocation_store.mark_jti_seen("revoked-jti", 3600, now=BASE_NOW)
        self.assertEqual(
            self.auth.handle_session_check({"Authorization": f"Bearer {jti_token}"}).status,
            401,
        )

    def test_invalid_cookie_falls_back_to_bearer(self):
        token = make_access_token(now=BASE_NOW)
        response = self.auth.handle_session_check(
            {
                "Cookie": "brainid_session=missing",
                "Authorization": f"Bearer {token}",
            }
        )
        self.assertEqual(response.status, 200)
        self.assertIsNone(response.json()["session_id"])

    def test_valid_cookie_preferred_over_bearer(self):
        token = make_access_token(now=BASE_NOW, sub="other-user", sid="other-sid")
        response = self.auth.handle_session_check(
            {
                "Cookie": "brainid_session=s1",
                "Authorization": f"Bearer {token}",
            }
        )
        self.assertEqual(response.status, 200)
        self.assertEqual(response.json()["subject"], "user-1")
        self.assertEqual(response.json()["session_id"], "s1")


class SessionIntrospectionTests(unittest.TestCase):
    def setUp(self):
        self.server = MockServer()
        install_jwks_routes(self.server, app_code=APP_CODE)
        self.config = make_config(
            self.server, introspection_enabled=True, session_ttl_seconds=1800
        )
        self.clock = support.FakeClock(BASE_NOW)
        self.auth = BrainIDAuth(self.config, clock=self.clock)
        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1", access_token="access-1"),
            now=BASE_NOW,
        )
        self.introspect_mode = "active"
        self.server.route("POST", f"/connect/{APP_CODE}/introspect", self._introspect)

    def tearDown(self):
        self.server.close()

    def _introspect(self, req):
        token = req.form().get("token")
        if self.introspect_mode == "active":
            return 200, {}, {"active": token == "access-1"}
        if self.introspect_mode == "inactive":
            return 200, {}, {"active": False}
        if self.introspect_mode == "http_error":
            return 500, {}, {"error": "boom"}
        if self.introspect_mode == "invalid_json":
            return 200, {}, b"not-json"
        if self.introspect_mode == "active_any":
            return 200, {}, {"active": True, "sub": "intro-user"}
        return 200, {}, {"active": False}

    def test_session_check_introspection_active(self):
        response = self.auth.handle_session_check({"Cookie": "brainid_session=s1"})
        self.assertEqual(response.status, 200)
        requests = self.server.requests_for(f"/connect/{APP_CODE}/introspect")
        self.assertEqual(len(requests), 1)
        req = requests[0]
        expected_basic = base64.b64encode(
            f"{CLIENT_ID}:{CLIENT_SECRET}".encode()
        ).decode()
        self.assertEqual(req.headers.get("authorization"), f"Basic {expected_basic}")
        self.assertEqual(req.headers.get("content-type"), "application/x-www-form-urlencoded")
        self.assertEqual(req.headers.get("accept"), "application/json")
        self.assertEqual(req.form(), {"token": "access-1", "token_type_hint": "access_token"})

    def test_session_check_introspection_inactive_or_failure_deletes_session(self):
        for mode in ("inactive", "http_error", "invalid_json"):
            with self.subTest(mode=mode):
                self.setUp()
                try:
                    self.introspect_mode = mode
                    response = self.auth.handle_session_check({"Cookie": "brainid_session=s1"})
                    self.assertEqual(response.status, 401)
                    self.assertIsNone(self.auth.session_store.get("s1", now=BASE_NOW))
                finally:
                    self.tearDown()

    def test_session_without_access_token_fails_closed(self):
        self.auth.session_store.save(
            make_session("s-empty", subject="user-1", sid="sid-2", access_token=""),
            now=BASE_NOW,
        )
        response = self.auth.handle_session_check({"Cookie": "brainid_session=s-empty"})
        self.assertEqual(response.status, 401)
        self.assertIsNone(self.auth.session_store.get("s-empty", now=BASE_NOW))

    def test_bearer_jwt_and_opaque_require_introspection(self):
        jwt_token = make_access_token(now=BASE_NOW)
        self.introspect_mode = "active_any"
        response = self.auth.handle_session_check(
            {"Authorization": f"Bearer {jwt_token}"}
        )
        self.assertEqual(response.status, 200)
        self.introspect_mode = "inactive"
        response2 = self.auth.handle_session_check(
            {"Authorization": f"Bearer {jwt_token}"}
        )
        self.assertEqual(response2.status, 401)

        self.introspect_mode = "active_any"
        response3 = self.auth.handle_session_check(
            {"Authorization": "Bearer opaque-token"}
        )
        self.assertEqual(response3.status, 200)
        self.assertEqual(response3.json()["subject"], "intro-user")
        self.assertIsNone(response3.json()["session_id"])

        self.introspect_mode = "inactive"
        response4 = self.auth.handle_session_check(
            {"Authorization": "Bearer opaque-token"}
        )
        self.assertEqual(response4.status, 401)


class AuthenticateSessionTests(SessionTestCase):
    def test_authenticate_session_success_updates_last_accessed(self):
        session = self.auth.authenticate_session("s1", now=BASE_NOW + 10)
        self.assertIsNotNone(session)
        self.assertEqual(session.last_accessed_at, BASE_NOW + 10)
        stored = self.auth.session_store.get("s1", now=BASE_NOW + 10)
        self.assertEqual(stored.last_accessed_at, BASE_NOW + 10)

    def test_authenticate_session_unknown_expired_revoked(self):
        self.assertIsNone(self.auth.authenticate_session(None))
        self.assertIsNone(self.auth.authenticate_session("missing"))
        self.clock.current = BASE_NOW + 1800
        self.assertIsNone(self.auth.authenticate_session("s1", now=self.clock.current))
        self.assertIsNone(self.auth.session_store.get("s1", now=self.clock.current))

        self.auth.session_store.save(
            make_session("s-revoked", subject="user-r", sid="sid-r"), now=BASE_NOW
        )
        self.auth.revocation_store.mark_revoked_sid("sid-r", 3600, now=BASE_NOW)
        self.assertIsNone(self.auth.authenticate_session("s-revoked", now=BASE_NOW))
        self.assertIsNone(self.auth.session_store.get("s-revoked", now=BASE_NOW))


class LocalLogoutTests(SessionTestCase):
    def test_local_logout_redirects_with_full_parameters_and_clears_cookie(self):
        response = self.auth.handle_local_logout(
            headers={"Cookie": "foo=bar; brainid_session=s1"}, now=BASE_NOW
        )
        self.assertEqual(response.status, 302)
        self.assertEqual(response.header("Cache-Control"), "no-store")
        self.assertEqual(response.body, b"")
        self.assertEqual(
            response.header("Set-Cookie"),
            "brainid_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax",
        )
        location = response.header("Location")
        parsed = urlsplit(location)
        self.assertEqual(parsed.scheme + "://" + parsed.netloc + parsed.path, self.config.end_session_endpoint)
        params = support.parse_query_values(location)
        self.assertEqual(
            set(params.keys()),
            {"id_token_hint", "client_id", "post_logout_redirect_uri", "state"},
        )
        self.assertEqual(params["id_token_hint"], "id-token-1")
        self.assertEqual(params["client_id"], CLIENT_ID)
        self.assertEqual(params["post_logout_redirect_uri"], self.config.post_logout_redirect_uri)
        self.assertRegex(params["state"], r"^[A-Za-z0-9_-]{32}$")

        self.assertIsNone(self.auth.session_store.get("s1", now=BASE_NOW))
        self.assertTrue(self.auth.revocation_store.is_revoked_sid("sid-1", now=BASE_NOW))
        self.assertTrue(self.auth.revocation_store.is_revoked_subject("user-1", now=BASE_NOW))
        self.assertEqual(
            self.auth.handle_session_check({"Cookie": "brainid_session=s1"}).status, 401
        )

    def test_local_logout_marks_stateless_bearer_invalid(self):
        sid_token = make_access_token(now=BASE_NOW, sid="sid-1", jti="j1", sub="someone-else")
        sub_token = make_access_token(now=BASE_NOW, sid="new-sid", jti="j2", sub="user-1")
        self.assertIsNotNone(self.auth.verify_bearer_token(sid_token, now=BASE_NOW))
        self.assertIsNotNone(self.auth.verify_bearer_token(sub_token, now=BASE_NOW))
        self.auth.handle_local_logout(headers={"Cookie": "brainid_session=s1"}, now=BASE_NOW)
        self.assertIsNone(self.auth.verify_bearer_token(sid_token, now=BASE_NOW))
        self.assertIsNone(self.auth.verify_bearer_token(sub_token, now=BASE_NOW))

    def test_local_logout_by_session_id_and_cookie_header_param(self):
        response = self.auth.handle_local_logout(session_id="s1", now=BASE_NOW)
        self.assertEqual(response.status, 302)
        self.assertEqual(support.parse_query_values(response.header("Location"))["id_token_hint"], "id-token-1")

        self.auth.session_store.save(
            make_session("s2", subject="user-2", sid="sid-2", id_token="id-token-2"),
            now=BASE_NOW,
        )
        response2 = self.auth.handle_local_logout(
            cookie_header="brainid_session=s2", now=BASE_NOW
        )
        self.assertEqual(
            support.parse_query_values(response2.header("Location"))["id_token_hint"],
            "id-token-2",
        )

    def test_local_logout_without_session_redirects_to_plain_end_session_endpoint(self):
        response = self.auth.handle_local_logout(headers={}, now=BASE_NOW)
        self.assertEqual(response.status, 302)
        self.assertEqual(response.header("Location"), self.config.end_session_endpoint)
        self.assertEqual(
            response.header("Set-Cookie"),
            "brainid_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax",
        )
        self.assertEqual(self.auth.logout_redirect_url(None), self.config.end_session_endpoint)
        self.assertEqual(self.auth.logout_redirect_url(""), self.config.end_session_endpoint)

    def test_local_logout_session_without_id_token_redirects_plain(self):
        self.auth.session_store.save(
            make_session("s-empty-token", subject="user-3", sid="sid-3", id_token=""),
            now=BASE_NOW,
        )
        response = self.auth.handle_local_logout(
            headers={"Cookie": "brainid_session=s-empty-token"}, now=BASE_NOW
        )
        self.assertEqual(response.header("Location"), self.config.end_session_endpoint)
        self.assertIsNone(self.auth.session_store.get("s-empty-token", now=BASE_NOW))
        self.assertTrue(self.auth.revocation_store.is_revoked_subject("user-3", now=BASE_NOW))

    def test_secure_cookie_flag(self):
        config = make_config(self.server, cookie_secure=True)
        auth = BrainIDAuth(config, clock=self.clock)
        response = auth.handle_local_logout(headers={}, now=BASE_NOW)
        self.assertEqual(
            response.header("Set-Cookie"),
            "brainid_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax; Secure",
        )

    def test_logout_redirect_url_state_random(self):
        url1 = self.auth.logout_redirect_url("tok")
        url2 = self.auth.logout_redirect_url("tok")
        params1 = support.parse_query_values(url1)
        params2 = support.parse_query_values(url2)
        self.assertEqual(params1["id_token_hint"], "tok")
        self.assertEqual(params1["client_id"], CLIENT_ID)
        self.assertEqual(params1["post_logout_redirect_uri"], self.config.post_logout_redirect_uri)
        self.assertNotEqual(params1["state"], params2["state"])
        self.assertRegex(params1["state"], r"^[A-Za-z0-9_-]{32}$")


if __name__ == "__main__":
    unittest.main()
