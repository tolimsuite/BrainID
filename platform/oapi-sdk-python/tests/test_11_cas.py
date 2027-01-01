import json
import os
import sys
import unittest
import urllib.parse

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import support
from support import (
    APP_CODE,
    BASE_NOW,
    DROP,
    MockServer,
    install_jwks_routes,
    make_config,
    make_logout_token,
)

from oapi_sdk import BrainIDAuth
from oapi_sdk.errors import InvalidRequest, InvalidToken, ServerError


def cas_success_xml(user="alice", attributes=None, include_attributes=True):
    attrs_xml = ""
    if include_attributes and attributes is not None:
        attrs_xml = "<cas:attributes>" + "".join(
            f"<cas:{name}>{value}</cas:{name}>" for name, value in attributes.items()
        ) + "</cas:attributes>"
    return (
        '<cas:serviceResponse xmlns:cas="http://www.yale.edu/tp/cas">'
        f"<cas:authenticationSuccess><cas:user>{user}</cas:user>{attrs_xml}"
        "</cas:authenticationSuccess></cas:serviceResponse>"
    )


def cas_failure_xml(code="INVALID_TICKET", message="ticket invalid"):
    return (
        '<cas:serviceResponse xmlns:cas="http://www.yale.edu/tp/cas">'
        f'<cas:authenticationFailure code="{code}">{message}</cas:authenticationFailure>'
        "</cas:serviceResponse>"
    )


class CasProtocolTests(unittest.TestCase):
    def setUp(self):
        self.server = MockServer()
        install_jwks_routes(self.server)
        self.config = make_config(self.server, protocol="cas")
        self.clock = support.FakeClock(BASE_NOW)
        self.auth = BrainIDAuth(self.config, clock=self.clock)
        self.xml_response = cas_success_xml(
            "alice",
            {
                "userId": "user-1",
                "username": "alice_u",
                "email": "alice@example.com",
                "phone": "13800000000",
                "displayName": "Alice Example",
                "nickName": "alice",
                "department": "Engineering",
            },
        )
        self.status = 200
        self.server.route(
            "GET",
            f"/connect/{APP_CODE}/cas/p3/serviceValidate",
            self._validate_handler,
        )

    def tearDown(self):
        self.server.close()

    def _callback(self, params, state=None, **kwargs):
        if state is None:
            state = self.auth.start_login(now=BASE_NOW)["state"]
        kwargs.setdefault("now", BASE_NOW)
        return self.auth.handle_callback(params, login_state_cookie=state, **kwargs)

    def _validate_handler(self, req):
        body = self.xml_response
        if isinstance(body, str):
            body = body.encode("utf-8")
        return self.status, {"Content-Type": "application/xml"}, body

    def test_callback_success_with_attributes_and_session(self):
        result = self._callback({"ticket": "ST-123"}, now=BASE_NOW)
        session = result["session"]
        self.assertEqual(result["redirect_after"], "/")
        self.assertEqual(session.subject, "user-1")
        self.assertIsNone(session.sid)
        self.assertEqual(session.id_token, "")
        self.assertEqual(session.access_token, "")
        self.assertIsNone(session.refresh_token)
        self.assertEqual(session.created_at, BASE_NOW)
        self.assertEqual(session.expires_at, BASE_NOW + self.config.session_ttl_seconds)
        claims = session.claims
        self.assertEqual(claims["sub"], "user-1")
        self.assertEqual(claims["username"], "alice_u")
        self.assertEqual(claims["preferred_username"], "alice_u")
        self.assertEqual(claims["name"], "Alice Example")
        self.assertEqual(claims["email"], "alice@example.com")
        self.assertEqual(claims["phone"], "13800000000")
        self.assertEqual(claims["cas_user"], "alice")
        self.assertEqual(claims["nickName"], "alice")
        self.assertEqual(claims["department"], "Engineering")
        self.assertEqual(claims["userId"], "user-1")
        self.assertNotIn("sid", claims)

        stored = self.auth.session_store.get(session.session_id, now=BASE_NOW)
        self.assertIsNotNone(stored)
        requests = self.server.requests_for(
            f"/connect/{APP_CODE}/cas/p3/serviceValidate"
        )
        self.assertEqual(len(requests), 1)
        req = requests[0]
        self.assertEqual(req.method, "GET")
        self.assertEqual(req.headers.get("accept"), "application/xml")
        self.assertEqual(req.query_params["service"], [self.config.cas_service_url])
        self.assertEqual(req.query_params["ticket"], ["ST-123"])

        check = self.auth.handle_session_check(
            {"Cookie": f"brainid_session={session.session_id}"}, now=BASE_NOW
        )
        self.assertEqual(check.status, 200)
        self.assertEqual(check.json()["subject"], "user-1")
        self.assertIsNone(check.json()["sid"])
        self.assertEqual(check.json()["session_id"], session.session_id)

    def test_callback_without_user_id_falls_back_to_cas_user_and_username(self):
        self.xml_response = cas_success_xml(
            "cas-alice", {"username": "attr-alice", "email": "a@example.com"}
        )
        result = self._callback({"ticket": "ST-1"}, now=BASE_NOW)
        claims = result["session"].claims
        self.assertEqual(result["session"].subject, "cas-alice")
        self.assertEqual(claims["sub"], "cas-alice")
        self.assertEqual(claims["username"], "attr-alice")
        self.assertEqual(claims["preferred_username"], "attr-alice")

        self.xml_response = cas_success_xml("cas-bob", None, include_attributes=False)
        result2 = self._callback({"ticket": "ST-2"}, now=BASE_NOW)
        self.assertEqual(result2["session"].subject, "cas-bob")
        self.assertEqual(result2["session"].claims["username"], "cas-bob")

        self.xml_response = cas_success_xml(
            "cas-carol", {"userId": "   ", "username": "   "}
        )
        result3 = self._callback({"ticket": "ST-3"}, now=BASE_NOW)
        self.assertEqual(result3["session"].subject, "cas-carol")
        self.assertEqual(result3["session"].claims["username"], "cas-carol")

    def test_callback_missing_ticket_raises_invalid_request(self):
        for params in ({}, {"ticket": ""}, {"ticket": "   "}, {"ticket": None}):
            with self.subTest(params=params):
                with self.assertRaises(InvalidRequest):
                    self._callback(params, now=BASE_NOW)
        self.assertEqual(
            self.server.requests_for(
                f"/connect/{APP_CODE}/cas/p3/serviceValidate"
            ),
            [],
        )

    def test_callback_failure_and_bad_xml_raise_invalid_token(self):
        cases = [
            cas_failure_xml(),
            "<cas:serviceResponse",
            "<html>not xml</html>",
            '<cas:serviceResponse xmlns:cas="http://www.yale.edu/tp/cas"></cas:serviceResponse>',
            cas_success_xml("", None, include_attributes=False),
        ]
        for body in cases:
            with self.subTest(body=body[:40]):
                self.status = 200
                self.xml_response = body
                with self.assertRaises(InvalidToken):
                    self._callback({"ticket": "ST-bad"}, now=BASE_NOW)

    def test_callback_http_and_network_failure_raise_server_error(self):
        self.status = 500
        self.xml_response = cas_failure_xml("SERVER_ERROR", "oops")
        with self.assertRaises(ServerError):
            self._callback({"ticket": "ST-1"}, now=BASE_NOW)

        self.status = 200
        self.xml_response = b"\xff\xfe"
        with self.assertRaises(InvalidToken):
            self._callback({"ticket": "ST-1"}, now=BASE_NOW)

        config = make_config(
            self.server, protocol="cas", auth_internal_base_url="http://127.0.0.1:1"
        )
        auth = BrainIDAuth(config, clock=self.clock)
        state = auth.start_login(now=BASE_NOW)["state"]
        with self.assertRaises(ServerError):
            auth.handle_callback(
                {"ticket": "ST-1"}, now=BASE_NOW, login_state_cookie=state
            )

    def test_logout_notification_by_subject_deletes_cas_session_and_session_check_401(self):
        result = self._callback({"ticket": "ST-1"}, now=BASE_NOW)
        session = result["session"]
        cookie = f"brainid_session={session.session_id}"
        self.assertEqual(
            self.auth.handle_session_check({"Cookie": cookie}, now=BASE_NOW).status,
            200,
        )
        token = make_logout_token(now=BASE_NOW, jti="cas-logout-jti", sid=DROP, sub="user-1")
        response = self.auth.handle_logout_notification(
            method="POST",
            content_type="application/jwt",
            body=token.encode("utf-8"),
            now=BASE_NOW,
        )
        self.assertEqual(response.status, 200)
        self.assertEqual(response.json(), {"ok": True})
        self.assertIsNone(self.auth.session_store.get(session.session_id, now=BASE_NOW))
        self.assertEqual(
            self.auth.handle_session_check({"Cookie": cookie}, now=BASE_NOW).status,
            401,
        )
        self.assertTrue(
            self.auth.revocation_store.is_revoked_subject("user-1", now=BASE_NOW)
        )


if __name__ == "__main__":
    unittest.main()
