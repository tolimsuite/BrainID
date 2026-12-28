import base64
import os
import sys
import unittest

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
    make_access_token,
    make_config,
)

from oapi_sdk import BrainIDAuth


class BearerJwtTests(unittest.TestCase):
    def setUp(self):
        self.server = MockServer()
        install_jwks_routes(self.server, app_code=APP_CODE)
        self.config = make_config(self.server, clock_skew_seconds=60)
        self.clock = support.FakeClock(BASE_NOW)
        self.auth = BrainIDAuth(self.config, clock=self.clock)

    def tearDown(self):
        self.server.close()

    def test_valid_bearer_jwt_returns_claims(self):
        token = make_access_token(now=BASE_NOW)
        claims = self.auth.verify_bearer_token(token, now=BASE_NOW)
        self.assertIsInstance(claims, dict)
        self.assertEqual(claims["sub"], "user-1")
        self.assertEqual(claims["sid"], "sid-1")
        self.assertEqual(claims["aud"], CLIENT_ID)
        self.assertEqual(claims["iss"], self.config.issuer)
        # Also via injected clock.
        self.assertIsNotNone(self.auth.verify_bearer_token(token))

    def test_audience_list_contains_client_id(self):
        token = make_access_token(now=BASE_NOW, aud=["other", CLIENT_ID])
        self.assertIsNotNone(self.auth.verify_bearer_token(token, now=BASE_NOW))

    def test_issuer_trailing_slash_accepted(self):
        token = make_access_token(now=BASE_NOW, iss=self.config.issuer + "/")
        self.assertIsNotNone(self.auth.verify_bearer_token(token, now=BASE_NOW))

    def test_invalid_jwt_claims_and_signatures_return_none(self):
        cases = {
            "wrong_iss": make_access_token(now=BASE_NOW, iss="http://other/connect/app"),
            "wrong_aud": make_access_token(now=BASE_NOW, aud="other"),
            "aud_list_wrong": make_access_token(now=BASE_NOW, aud=["other"]),
            "aud_int": make_access_token(now=BASE_NOW, aud=123),
            "missing_exp": make_access_token(now=BASE_NOW, exp=DROP),
            "expired": make_access_token(now=BASE_NOW, exp=BASE_NOW - 300),
            "exp_boundary": make_access_token(now=BASE_NOW, exp=BASE_NOW - 60),
            "exp_string": make_access_token(now=BASE_NOW, exp="soon"),
            "nbf_future": make_access_token(now=BASE_NOW, nbf=BASE_NOW + 61),
            "nbf_non_number": make_access_token(now=BASE_NOW, nbf="now"),
            "bad_signature": make_access_token(key=KEY2, kid="key1", now=BASE_NOW),
            "alg_none": make_access_token(now=BASE_NOW, alg="none"),
            "alg_hs256": make_access_token(now=BASE_NOW, alg="HS256"),
            "malformed": "abc.def",
            "malformed_three": "abc.def.ghi",
            "empty": "",
        }
        for name, token in cases.items():
            with self.subTest(name=name):
                self.assertIsNone(self.auth.verify_bearer_token(token, now=BASE_NOW))

    def test_clock_skew_boundaries(self):
        token = make_access_token(now=BASE_NOW, exp=BASE_NOW + 1, nbf=BASE_NOW + 60)
        # exp = now - skew + 1 is still valid; exactly now - skew is expired.
        self.assertIsNotNone(
            self.auth.verify_bearer_token(token, now=BASE_NOW + 60 - 1 + 1)
        )
        token2 = make_access_token(now=BASE_NOW, exp=BASE_NOW + 100, nbf=BASE_NOW + 60)
        self.assertIsNotNone(self.auth.verify_bearer_token(token2, now=BASE_NOW))
        token3 = make_access_token(now=BASE_NOW, exp=BASE_NOW + 100, nbf=BASE_NOW + 61)
        self.assertIsNone(self.auth.verify_bearer_token(token3, now=BASE_NOW))

    def test_exp_is_strict_with_skew(self):
        token = make_access_token(now=BASE_NOW, exp=BASE_NOW + 300)
        self.assertIsNotNone(self.auth.verify_bearer_token(token, now=BASE_NOW + 359))
        # now - 60 < exp -> false when now = exp + 60
        self.assertIsNone(self.auth.verify_bearer_token(token, now=BASE_NOW + 360))

    def test_future_iat_not_checked_for_bearer(self):
        token = make_access_token(now=BASE_NOW, iat=BASE_NOW + 1000)
        self.assertIsNotNone(self.auth.verify_bearer_token(token, now=BASE_NOW))

    def test_revocation_checks_sid_sub_jti(self):
        token = make_access_token(
            now=BASE_NOW, exp=BASE_NOW + 10000, sid="sid-r", sub="user-r", jti="jti-r"
        )
        self.assertIsNotNone(self.auth.verify_bearer_token(token, now=BASE_NOW))

        self.auth.revocation_store.mark_revoked_jti("jti-r", 3600, now=BASE_NOW)
        self.assertIsNone(self.auth.verify_bearer_token(token, now=BASE_NOW))
        # Expired revocation entry no longer blocks.
        self.assertIsNotNone(
            self.auth.verify_bearer_token(token, now=BASE_NOW + 3600)
        )

        token2 = make_access_token(now=BASE_NOW, sid="sid-r2", sub="user-r2", jti="jti-r2")
        self.auth.revocation_store.mark_revoked_sid("sid-r2", 3600, now=BASE_NOW)
        self.assertIsNone(self.auth.verify_bearer_token(token2, now=BASE_NOW))

        token3 = make_access_token(now=BASE_NOW, sid="sid-r3", sub="user-r3", jti="jti-r3")
        self.auth.revocation_store.mark_revoked_subject("user-r3", 3600, now=BASE_NOW)
        self.assertIsNone(self.auth.verify_bearer_token(token3, now=BASE_NOW))

    def test_opaque_token_without_introspection_is_invalid(self):
        self.assertIsNone(self.auth.verify_bearer_token("opaque-token", now=BASE_NOW))
        self.assertIsNone(self.auth.verify_bearer_token("a.b", now=BASE_NOW))


class BearerIntrospectionTests(unittest.TestCase):
    def setUp(self):
        self.server = MockServer()
        install_jwks_routes(self.server, app_code=APP_CODE)
        self.config = make_config(self.server, introspection_enabled=True, clock_skew_seconds=60)
        self.clock = support.FakeClock(BASE_NOW)
        self.auth = BrainIDAuth(self.config, clock=self.clock)
        self.mode = "active"
        self.server.route("POST", f"/connect/{APP_CODE}/introspect", self._introspect)

    def tearDown(self):
        self.server.close()

    def _introspect(self, req):
        token = req.form().get("token")
        if self.mode == "active":
            return 200, {}, {"active": True, "sub": "intro-sub", "client_id": CLIENT_ID, "token": token}
        if self.mode == "inactive":
            return 200, {}, {"active": False}
        if self.mode == "http_error":
            return 503, {}, {"error": "down"}
        if self.mode == "invalid_json":
            return 200, {}, b"nope"
        if self.mode == "not_dict":
            return 200, {}, [1, 2, 3]
        return 200, {}, {"active": False}

    def test_jwt_requires_active_introspection(self):
        token = make_access_token(now=BASE_NOW)
        claims = self.auth.verify_bearer_token(token, now=BASE_NOW)
        self.assertIsNotNone(claims)
        self.assertEqual(claims["sub"], "user-1")
        self.assertEqual(claims["sid"], "sid-1")

        requests = self.server.requests_for(f"/connect/{APP_CODE}/introspect")
        self.assertEqual(len(requests), 1)
        req = requests[0]
        expected_basic = base64.b64encode(
            f"{CLIENT_ID}:{CLIENT_SECRET}".encode()
        ).decode()
        self.assertEqual(req.headers.get("authorization"), f"Basic {expected_basic}")
        self.assertEqual(req.headers.get("content-type"), "application/x-www-form-urlencoded")
        self.assertEqual(req.form()["token"], token)
        self.assertEqual(req.form()["token_type_hint"], "access_token")

    def test_jwt_inactive_or_failed_introspection_is_invalid(self):
        token = make_access_token(now=BASE_NOW)
        for mode in ("inactive", "http_error", "invalid_json", "not_dict"):
            with self.subTest(mode=mode):
                self.mode = mode
                self.assertIsNone(self.auth.verify_bearer_token(token, now=BASE_NOW))

    def test_opaque_token_introspection(self):
        result = self.auth.verify_bearer_token("opaque-token", now=BASE_NOW)
        self.assertIsInstance(result, dict)
        self.assertTrue(result["active"])
        self.assertEqual(result["sub"], "intro-sub")
        self.assertEqual(result["token"], "opaque-token")

        for mode in ("inactive", "http_error", "invalid_json", "not_dict"):
            with self.subTest(mode=mode):
                self.mode = mode
                self.assertIsNone(self.auth.verify_bearer_token("opaque-token", now=BASE_NOW))

    def test_malformed_jwt_does_not_fall_back_to_opaque_introspection(self):
        self.assertIsNone(self.auth.verify_bearer_token("a.b.c", now=BASE_NOW))
        # No introspection request was made for malformed three-part token.
        self.assertEqual(self.server.requests_for(f"/connect/{APP_CODE}/introspect"), [])


if __name__ == "__main__":
    unittest.main()
