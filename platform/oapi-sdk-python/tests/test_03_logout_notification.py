import json
import os
import sys
import unittest
import urllib.parse

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import support
from support import (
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
    InvalidToken,
    LogoutKind,
    ServerError,
    compute_test_proof,
    verify_test_proof,
)
from oapi_sdk.core.crypto import pkce_challenge


class LogoutNotificationTests(unittest.TestCase):
    def setUp(self):
        self.server = MockServer()
        self.config = make_config(
            self.server,
            clock_skew_seconds=60,
            revocation_ttl_seconds=3600,
            jwks_cache_ttl_seconds=300,
        )
        install_jwks_routes(self.server, app_code=self.config.app_code)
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

    def post(
        self,
        body=b"",
        *,
        content_type="application/jwt",
        query=None,
        method="POST",
        headers=None,
        now=None,
    ):
        return self.auth.handle_logout_notification(
            method=method,
            content_type=content_type,
            query=query,
            body=body,
            headers=headers,
            now=now,
        )

    def assert_json_headers(self, response, status):
        self.assertEqual(response.status, status)
        self.assertEqual(response.header("Content-Type"), "application/json")
        self.assertEqual(response.header("Cache-Control"), "no-store")

    def test_application_jwt_valid_deletes_only_matching_sid(self):
        token = make_logout_token()
        response = self.post(token.encode("utf-8"))
        self.assert_json_headers(response, 200)
        self.assertEqual(response.json(), {"ok": True})
        self.assertIsNone(self.auth.session_store.get("s1", now=BASE_NOW))
        self.assertIsNotNone(self.auth.session_store.get("s2", now=BASE_NOW))
        self.assertIsNotNone(self.auth.session_store.get("s3", now=BASE_NOW))
        self.assertTrue(self.auth.revocation_store.is_revoked_sid("sid-1", now=BASE_NOW))
        # sid-based logout must not revoke the subject, so new logins work.
        self.assertFalse(self.auth.revocation_store.is_revoked_subject("user-1", now=BASE_NOW))
        self.assertTrue(self.auth.revocation_store.is_revoked_jti("logout-jti-1", now=BASE_NOW))

    def test_application_jwt_trims_body_whitespace(self):
        token = make_logout_token()
        response = self.post(("\n  " + token + "  \n").encode("utf-8"))
        self.assert_json_headers(response, 200)
        self.assertEqual(response.json(), {"ok": True})

    def test_form_urlencoded_and_query_fallback(self):
        token = make_logout_token()
        body = urllib.parse.urlencode({"logout_token": token}).encode("utf-8")
        response = self.post(
            body, content_type="application/x-www-form-urlencoded; charset=UTF-8"
        )
        self.assert_json_headers(response, 200)
        self.assertEqual(response.json(), {"ok": True})
        self.assertIsNone(self.auth.session_store.get("s1", now=BASE_NOW))

        token2 = make_logout_token(jti="logout-jti-query", sid="sid-2")
        query = "foo=1&" + urllib.parse.urlencode({"logout_token": token2})
        response2 = self.post(
            b"", content_type="application/x-www-form-urlencoded", query=query
        )
        self.assert_json_headers(response2, 200)
        self.assertIsNone(self.auth.session_store.get("s2", now=BASE_NOW))

        token3 = make_logout_token(jti="logout-jti-query-map", sid="sid-3")
        response3 = self.post(
            b"",
            content_type="application/x-www-form-urlencoded",
            query={"logout_token": [token3]},
        )
        self.assertEqual(response3.status, 200)
        self.assertIsNone(self.auth.session_store.get("s3", now=BASE_NOW))

    def test_other_or_missing_content_type_falls_back_to_form_and_query(self):
        token = make_logout_token(jti="jti-other")
        body = urllib.parse.urlencode({"logout_token": token}).encode("utf-8")
        response = self.post(body, content_type="text/plain")
        self.assertEqual(response.status, 200)
        self.assertIsNone(self.auth.session_store.get("s1", now=BASE_NOW))

        token2 = make_logout_token(jti="jti-other-query", sid="sid-2")
        response2 = self.post(
            b"", content_type="", query="?" + urllib.parse.urlencode({"logout_token": token2})
        )
        self.assertEqual(response2.status, 200)
        self.assertIsNone(self.auth.session_store.get("s2", now=BASE_NOW))

    def test_json_body(self):
        token = make_logout_token()
        response = self.post(
            json.dumps({"logout_token": token}).encode("utf-8"),
            content_type="application/json",
        )
        self.assert_json_headers(response, 200)
        self.assertEqual(response.json(), {"ok": True})
        self.assertIsNone(self.auth.session_store.get("s1", now=BASE_NOW))

        for body in (b"{bad", b"[]", b"{}", b'{"logout_token": ""}', b'{"logout_token": 5}'):
            with self.subTest(body=body):
                response = self.post(body, content_type="application/json")
                self.assert_json_headers(response, 400)
                self.assertEqual(response.json()["error"], "invalid_request")

    def test_sub_only_deletes_all_subject_sessions(self):
        token = make_logout_token(sid=DROP, sub="user-1", jti="sub-jti")
        response = self.post(token.encode("utf-8"))
        self.assert_json_headers(response, 200)
        self.assertEqual(response.json(), {"ok": True})
        self.assertIsNone(self.auth.session_store.get("s1", now=BASE_NOW))
        self.assertIsNone(self.auth.session_store.get("s2", now=BASE_NOW))
        self.assertIsNotNone(self.auth.session_store.get("s3", now=BASE_NOW))
        self.assertTrue(
            self.auth.revocation_store.is_revoked_subject("user-1", now=BASE_NOW)
        )
        self.assertFalse(
            self.auth.revocation_store.is_revoked_sid("sid-1", now=BASE_NOW)
        )

    def test_unknown_sid_and_deleted_session_are_idempotent(self):
        token = make_logout_token(sid="unknown-sid", jti="jti-unknown")
        response = self.post(token.encode("utf-8"))
        self.assertEqual(response.status, 200)
        self.assertEqual(response.json(), {"ok": True})

        # A second valid token with a new jti for an already deleted session still returns 200.
        first = make_logout_token(jti="jti-first")
        self.assertEqual(self.post(first.encode()).status, 200)
        second = make_logout_token(jti="jti-second")
        response2 = self.post(second.encode())
        self.assertEqual(response2.status, 200)
        self.assertEqual(response2.json(), {"ok": True})

    def test_duplicate_jti_returns_200_duplicate_and_skips_deletion(self):
        token = make_logout_token(jti="dup-jti")
        first = self.post(token.encode())
        self.assertEqual(first.status, 200)
        self.assertIsNone(self.auth.session_store.get("s1", now=BASE_NOW))

        # A new session with the same sid must survive the duplicate notification.
        self.auth.session_store.save(
            make_session("s1-new", subject="user-1", sid="sid-1"), now=BASE_NOW
        )
        duplicate = self.post(token.encode())
        self.assert_json_headers(duplicate, 200)
        self.assertEqual(duplicate.json(), {"ok": True, "duplicate": True})
        self.assertIsNotNone(self.auth.session_store.get("s1-new", now=BASE_NOW))

    def test_exp_optional_positive(self):
        token = make_logout_token(exp=DROP)
        response = self.post(token.encode())
        self.assertEqual(response.status, 200)

    def test_invalid_tokens_return_400(self):
        invalid_cases = {
            "bad_signature": make_logout_token(key=KEY2, kid="key1"),
            "wrong_iss": make_logout_token(issuer="http://other.example.com/connect/app"),
            "wrong_aud": make_logout_token(aud="other-client"),
            "missing_jti": make_logout_token(jti=DROP),
            "empty_jti": make_logout_token(jti=""),
            "non_string_jti": make_logout_token(jti=123),
            "nonce_present": make_logout_token(nonce="n"),
            "nonce_none": make_logout_token(nonce=None),
            "missing_events": make_logout_token(events=DROP),
            "events_not_object": make_logout_token(events="x"),
            "events_key_not_object": make_logout_token(
                events={"http://schemas.openid.net/event/backchannel-logout": True}
            ),
            "wrong_typ": make_logout_token(typ="JWT"),
            "missing_typ": make_logout_token(typ=None),
            "alg_none": make_logout_token(alg="none"),
            "alg_hs256": make_logout_token(alg="HS256"),
            "future_iat": make_logout_token(iat=BASE_NOW + 61),
            "expired_exp": make_logout_token(exp=BASE_NOW - 61),
            "expired_boundary": make_logout_token(exp=BASE_NOW - 60, iat=BASE_NOW),
            "exp_string": make_logout_token(exp="soon"),
            "missing_iat": make_logout_token(iat=DROP),
            "iat_string": make_logout_token(iat="now"),
            "missing_sub_sid": make_logout_token(sub=DROP, sid=DROP),
            "empty_sub_sid": make_logout_token(sub="", sid=""),
            "non_string_sub": make_logout_token(sub=123),
            "non_string_sid": make_logout_token(sid=123),
            "malformed": "not-a-jwt",
            "two_parts": "a.b",
            "bad_base64": "!!!.@@@.###",
        }
        for name, token in invalid_cases.items():
            with self.subTest(name=name):
                response = self.post(token.encode("utf-8"))
                self.assert_json_headers(response, 400)
                payload = response.json()
                self.assertEqual(payload["error"], "invalid_request")
                self.assertIn("error_description", payload)
                self.assertIsInstance(payload["error_description"], str)
                self.assertNotIn(CLIENT_SECRET, json.dumps(payload))
        # No session was deleted by invalid tokens.
        self.assertIsNotNone(self.auth.session_store.get("s1", now=BASE_NOW))

    def test_http_method_body_size_and_missing_token_errors(self):
        token = make_logout_token()
        for method in ("GET", "PUT", "DELETE", "PATCH"):
            with self.subTest(method=method):
                response = self.post(token.encode(), method=method)
                self.assert_json_headers(response, 405)
                self.assertEqual(response.header("Allow"), "POST")
                self.assertEqual(response.json(), {"error": "method_not_allowed"})

        too_large = b"a" * (128 * 1024 + 1)
        response = self.post(too_large)
        self.assert_json_headers(response, 400)
        self.assertEqual(
            response.json(),
            {"error": "invalid_request", "error_description": "body too large"},
        )

        # Exactly at the limit is not "too large" (it fails token validation instead).
        at_limit = b"a" * (128 * 1024)
        response = self.post(at_limit)
        self.assertEqual(response.status, 400)
        self.assertNotEqual(response.json().get("error_description"), "body too large")

        response = self.post(b"", content_type="application/jwt")
        self.assert_json_headers(response, 400)
        self.assertEqual(response.json()["error"], "invalid_request")

        response = self.post(b"\xff\xfe", content_type="application/jwt")
        self.assert_json_headers(response, 400)

        response = self.post(b"", content_type="application/x-www-form-urlencoded")
        self.assert_json_headers(response, 400)

        response = self.post(b"", content_type="text/plain")
        self.assert_json_headers(response, 400)

        # Query fallback works even when Content-Type is missing.
        response = self.auth.handle_logout_notification(
            {
                "method": "POST",
                "content_type": "",
                "query": {"logout_token": token},
                "body": b"",
                "headers": {},
            }
        )
        self.assertEqual(response.status, 200)

    def test_explicit_headers_content_type_used_when_content_type_empty(self):
        token = make_logout_token()
        response = self.post(
            token.encode(),
            content_type="",
            headers={"content-type": "application/jwt"},
        )
        self.assertEqual(response.status, 200)

    def test_kid_rotation_triggers_jwks_refresh(self):
        self.server.clear_requests()
        self.server.route_sequence(
            "GET",
            "/connect/jwks",
            [
                lambda _req: (200, {}, jwks_document((KEY1, "key1"))),
                lambda _req: (200, {}, jwks_document((KEY1, "key1"), (KEY2, "key2"))),
            ],
        )
        token = make_logout_token(key=KEY2, kid="key2", jti="rotated-jti")
        response = self.post(token.encode())
        self.assertEqual(response.status, 200)
        self.assertEqual(
            len(self.server.requests_for("/connect/jwks")), 2
        )
        self.assertIsNone(self.auth.session_store.get("s1", now=BASE_NOW))

    def test_unknown_kid_refreshes_once_then_fails(self):
        self.server.clear_requests()
        self.server.route_sequence(
            "GET",
            "/connect/jwks",
            [
                lambda _req: (200, {}, jwks_document((KEY1, "key1"))),
                lambda _req: (200, {}, jwks_document((KEY1, "key1"))),
            ],
        )
        token = make_logout_token(key=KEY2, kid="unknown-kid")
        response = self.post(token.encode())
        self.assertEqual(response.status, 400)
        self.assertEqual(len(self.server.requests_for("/connect/jwks")), 2)

    def test_no_kid_tries_all_keys_and_refreshes_on_mismatch(self):
        self.server.clear_requests()
        self.server.route_sequence(
            "GET",
            "/connect/jwks",
            [
                lambda _req: (200, {}, jwks_document((KEY1, "key1"))),
                lambda _req: (200, {}, jwks_document((KEY2, "key2"))),
            ],
        )
        token = make_logout_token(key=KEY2, kid=DROP, jti="no-kid-jti")
        response = self.post(token.encode())
        self.assertEqual(response.status, 200)
        self.assertEqual(len(self.server.requests_for("/connect/jwks")), 2)

    def test_no_kid_valid_first_try(self):
        token = make_logout_token(key=KEY1, kid=DROP, jti="no-kid-ok")
        response = self.post(token.encode())
        self.assertEqual(response.status, 200)

    def test_empty_null_or_non_string_kid_rejected_before_jwks_fetch(self):
        for header_extra in ({"kid": ""}, {"kid": None}, {"kid": 123}):
            with self.subTest(header_extra=header_extra):
                self.server.clear_requests()
                token = make_logout_token(header_extra=header_extra)
                response = self.post(token.encode())
                self.assertEqual(response.status, 400)
                self.assertEqual(self.server.requests_for("/connect/jwks"), [])

    def test_single_jwk_document_supported(self):
        self.server.route(
            "GET",
            "/connect/jwks",
            lambda _req: (200, {}, KEY1.jwk(kid="key1")),
        )
        token = make_logout_token(jti="single-jwk-jti")
        response = self.post(token.encode())
        self.assertEqual(response.status, 200)

    def test_non_rsa_keys_ignored(self):
        doc = {
            "keys": [
                {"kty": "EC", "kid": "key1", "crv": "P-256", "x": "a", "y": "b"},
                KEY1.jwk(kid="key1"),
            ]
        }
        self.server.route("GET", "/connect/jwks", lambda _req: (200, {}, doc))
        token = make_logout_token(jti="non-rsa-jti")
        response = self.post(token.encode())
        self.assertEqual(response.status, 200)

    def test_test_challenge_does_not_delete_or_dedupe(self):
        jti = "challenge-jti"
        token = make_logout_token(
            jti=jti, brainid_test=True, sid="sid-1", sub="user-1"
        )
        expected = compute_test_proof(jti, CLIENT_SECRET)
        self.assertEqual(len(expected), 64)
        self.assertRegex(expected, r"^[0-9a-f]{64}$")
        for _ in range(2):
            response = self.post(token.encode())
            self.assert_json_headers(response, 200)
            self.assertEqual(response.json(), {"proof": expected, "test": True})
        self.assertIsNotNone(self.auth.session_store.get("s1", now=BASE_NOW))
        self.assertIsNotNone(self.auth.session_store.get("s2", now=BASE_NOW))
        self.assertFalse(self.auth.revocation_store.is_revoked_sid("sid-1", now=BASE_NOW))
        self.assertFalse(self.auth.revocation_store.is_revoked_jti(jti, now=BASE_NOW))

    def test_test_challenge_by_special_subject(self):
        jti = "special-sub-jti"
        token = make_logout_token(
            jti=jti, sub="brainid:slo-verification", sid="sid-1", brainid_test=DROP
        )
        response = self.post(token.encode())
        self.assertEqual(response.status, 200)
        self.assertEqual(
            response.json(),
            {"proof": compute_test_proof(jti, CLIENT_SECRET), "test": True},
        )
        self.assertIsNotNone(self.auth.session_store.get("s1", now=BASE_NOW))
        self.assertFalse(self.auth.revocation_store.is_revoked_jti(jti, now=BASE_NOW))

    def test_proof_helpers(self):
        jti = "the-jti"
        proof = compute_test_proof(jti, "secret")
        self.assertTrue(verify_test_proof(proof, jti, "secret"))
        self.assertFalse(verify_test_proof(proof, "other-jti", "secret"))
        self.assertFalse(verify_test_proof(proof, jti, "other-secret"))
        self.assertFalse(verify_test_proof(proof.upper(), jti, "secret"))
        self.assertFalse(verify_test_proof("", jti, "secret"))
        self.assertFalse(verify_test_proof(None, jti, "secret"))
        self.assertFalse(verify_test_proof(proof, jti, 123))
        self.assertFalse(verify_test_proof("π" * 64, jti, "secret"))

    def test_jwks_server_errors_return_500(self):
        cases = [
            lambda _req: (500, {}, {"error": "boom"}),
            lambda _req: (200, {"Content-Type": "application/json"}, b"not-json"),
            lambda _req: (200, {}, {"unexpected": True}),
        ]
        for handler in cases:
            with self.subTest(handler=handler):
                server = MockServer()
                try:
                    install_jwks_routes(server)
                    server.route("GET", "/connect/jwks", handler)
                    config = make_config(server)
                    auth = BrainIDAuth(config, clock=support.FakeClock(BASE_NOW))
                    token = make_logout_token(now=BASE_NOW)
                    response = auth.handle_logout_notification(
                        method="POST",
                        content_type="application/jwt",
                        body=token.encode(),
                    )
                    self.assertEqual(response.status, 500)
                    self.assertEqual(response.header("Content-Type"), "application/json")
                    self.assertEqual(response.header("Cache-Control"), "no-store")
                    payload = response.json()
                    self.assertEqual(payload["error"], "server_error")
                    self.assertIsInstance(payload["error_description"], str)
                finally:
                    server.close()

    def test_jwks_network_failure_returns_500(self):
        config = make_config(
            self.server, logout_jwks_uri="http://127.0.0.1:1/jwks"
        )
        auth = BrainIDAuth(config, clock=self.clock)
        token = make_logout_token()
        response = auth.handle_logout_notification(
            method="POST", content_type="application/jwt", body=token.encode()
        )
        self.assertEqual(response.status, 500)
        self.assertEqual(response.json()["error"], "server_error")

    def test_explicit_logout_jwks_uri_takes_priority(self):
        self.server.route(
            "GET", "/connect/jwks", lambda _req: (200, {}, jwks_document((KEY2, "key2")))
        )
        self.server.route(
            "GET", "/custom-jwks", lambda _req: (200, {}, jwks_document((KEY1, "key1")))
        )
        self.server.clear_requests()
        config = make_config(
            self.server, logout_jwks_uri=self.server.base_url + "/custom-jwks"
        )
        auth = BrainIDAuth(config, clock=self.clock)
        token = make_logout_token()
        response = auth.handle_logout_notification(
            method="POST", content_type="application/jwt", body=token.encode()
        )
        self.assertEqual(response.status, 200)
        self.assertGreaterEqual(len(self.server.requests_for("/custom-jwks")), 1)
        self.assertEqual(len(self.server.requests_for("/connect/jwks")), 0)

    def test_process_logout_token_direct_result(self):
        token = make_logout_token(jti="direct-jti")
        outcome = self.auth.process_logout_token(token, now=BASE_NOW)
        self.assertEqual(outcome.kind, LogoutKind.OK)
        self.assertEqual(outcome.deleted_sessions, 1)
        self.assertFalse(outcome.duplicate)
        self.assertFalse(outcome.test)
        self.assertTrue(outcome.is_ok)
        duplicate = self.auth.process_logout_token(token, now=BASE_NOW)
        self.assertEqual(duplicate.kind, LogoutKind.DUPLICATE)
        self.assertTrue(duplicate.duplicate)
        self.assertTrue(duplicate.is_duplicate)
        with self.assertRaises(InvalidToken):
            self.auth.process_logout_token("bad", now=BASE_NOW)

    def test_test_challenge_outcome(self):
        token = make_logout_token(jti="outcome-jti", brainid_test=True)
        outcome = self.auth.process_logout_token(token, now=BASE_NOW)
        self.assertEqual(outcome.kind, LogoutKind.TEST_CHALLENGE)
        self.assertTrue(outcome.test)
        self.assertTrue(outcome.is_test)
        self.assertEqual(outcome.proof, compute_test_proof("outcome-jti", CLIENT_SECRET))


if __name__ == "__main__":
    unittest.main()
