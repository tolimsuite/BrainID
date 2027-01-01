import base64
import json
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import support
from support import (
    APP_CODE,
    APP_ISSUER,
    BASE_NOW,
    CLIENT_ID,
    CLIENT_SECRET,
    DROP,
    MockServer,
    build_saml_response_xml,
    build_test_saml_response,
    encrypt_saml_assertion,
    install_jwks_routes,
    make_config,
    make_logout_token,
    make_saml_config,
    make_session,
    saml_seed_pending,
)

from oapi_sdk import (
    AccessToken,
    BrainIDAuth,
    BrainIDConfig,
    PendingLogin,
    Session,
)
from oapi_sdk.core.crypto import b64url_encode
from oapi_sdk.core.rsa import parse_rsa_private_key, rsa_sign_pkcs1v15  # gitleaks:allow
from oapi_sdk.core.xml_security import MAX_XML_DEPTH, XmlSignatureError, parse_xml
from oapi_sdk.errors import InvalidMessage, InvalidRequest, InvalidToken


def deep_xml(depth: int) -> str:
    return "<r>" + "<a>" * depth + "</a>" * depth + "</r>"


def wide_xml(count: int) -> str:
    return "<r>" + "<a/>" * count + "</r>"


class RedactionTests(unittest.TestCase):
    def test_models_redact_tokens_in_repr(self):
        session = Session(
            session_id="s-model",
            subject="user-1",
            id_token="secret-id-token",
            access_token="secret-access-token",
            refresh_token="secret-refresh-token",
            sid="sid-1",
            claims={"sub": "user-1"},
        )
        text = repr(session)
        self.assertIn("<redacted>", text)
        for secret in ("secret-id-token", "secret-access-token", "secret-refresh-token"):
            self.assertNotIn(secret, text)

        pending = PendingLogin(
            state="state-visible",
            nonce="nonce-visible",
            code_verifier="secret-code-verifier",
            redirect_after="/",
            created_at=BASE_NOW,
            state_cookie_hash="secret-state-hash",
        )
        text = repr(pending)
        self.assertIn("<redacted>", text)
        self.assertNotIn("secret-code-verifier", text)
        self.assertNotIn("secret-state-hash", text)
        self.assertIn("state-visible", text)

        token = AccessToken(
            access_token="secret-openapi-token", expires_in=7200, expires_at_unix=1
        )
        text = repr(token)
        self.assertIn("<redacted>", text)
        self.assertNotIn("secret-openapi-token", text)


class LogoutFallbackTests(unittest.TestCase):
    def setUp(self):
        self.server = MockServer()
        install_jwks_routes(self.server)
        self.auth = BrainIDAuth(
            make_config(self.server), clock=support.FakeClock(BASE_NOW)
        )

    def tearDown(self):
        self.server.close()

    def test_sid_without_match_falls_back_to_subject(self):
        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-local-1"), now=BASE_NOW
        )
        self.auth.session_store.save(
            make_session("s2", subject="user-2", sid="sid-local-2"), now=BASE_NOW
        )
        token = make_logout_token(
            now=BASE_NOW,
            jti="fallback-jti-1",
            sub="user-1",
            sid="sid-central-unmatched",
        )
        outcome = self.auth.process_logout_token(token, now=BASE_NOW)
        self.assertTrue(outcome.is_ok)
        self.assertEqual(outcome.deleted_sessions, 1)
        self.assertIsNone(self.auth.session_store.get("s1", now=BASE_NOW))
        self.assertIsNotNone(self.auth.session_store.get("s2", now=BASE_NOW))
        self.assertTrue(self.auth.revocation_store.is_revoked_sid("sid-central-unmatched", now=BASE_NOW))
        self.assertTrue(self.auth.revocation_store.is_revoked_subject("user-1", now=BASE_NOW))

    def test_sid_match_does_not_revoke_subject(self):
        self.auth.session_store.save(
            make_session("s1", subject="user-1", sid="sid-1"), now=BASE_NOW
        )
        token = make_logout_token(
            now=BASE_NOW, jti="fallback-jti-2", sub="user-1", sid="sid-1"
        )
        outcome = self.auth.process_logout_token(token, now=BASE_NOW)
        self.assertEqual(outcome.deleted_sessions, 1)
        self.assertTrue(self.auth.revocation_store.is_revoked_sid("sid-1", now=BASE_NOW))
        self.assertFalse(self.auth.revocation_store.is_revoked_subject("user-1", now=BASE_NOW))

    def test_subject_matches_identity_claim_aliases(self):
        claims = {"sub": "alice", "userId": "u-123", "username": "alice"}
        self.auth.session_store.save(
            make_session("alias-1", subject="alice", sid=None, claims=claims),
            now=BASE_NOW,
        )
        token = make_logout_token(
            now=BASE_NOW, jti="alias-jti", sub="u-123", sid=DROP
        )
        outcome = self.auth.process_logout_token(token, now=BASE_NOW)
        self.assertEqual(outcome.deleted_sessions, 1)
        self.assertIsNone(self.auth.session_store.get("alias-1", now=BASE_NOW))
        self.assertTrue(self.auth.revocation_store.is_revoked_subject("u-123", now=BASE_NOW))

        # A newly saved session carrying the revoked alias is rejected on authentication.
        self.auth.session_store.save(
            make_session("alias-2", subject="bob", sid=None, claims={"userId": "u-123"}),
            now=BASE_NOW,
        )
        self.assertIsNone(self.auth.authenticate_session("alias-2", now=BASE_NOW))


class JwksOverrideValidationTests(unittest.TestCase):
    def setUp(self):
        self.server = MockServer()
        install_jwks_routes(self.server)
        self.auth = BrainIDAuth(
            make_config(self.server), clock=support.FakeClock(BASE_NOW)
        )

    def tearDown(self):
        self.server.close()

    def test_forged_message_jwks_uri_is_rejected_before_fetch(self):
        self.auth.session_store.save(
            make_session("keep-1", subject="user-1", sid="sid-keep-1"), now=BASE_NOW
        )
        token = make_logout_token(
            now=BASE_NOW, jti="forged-jti", sub="user-1", sid="sid-keep-1"
        )
        for forged in (
            "data:application/json;base64,e30=",
            "file:///etc/passwd",
            "/connect/jwks",
            "http://evil.example/jwks",
            "ftp://127.0.0.1/jwks",
            "http://user:pass@127.0.0.1/jwks",
        ):
            with self.subTest(forged=forged):
                payload = json.dumps(
                    {"clientId": CLIENT_ID, "token": token, "jwksUri": forged}
                )
                with self.assertRaises(InvalidMessage):
                    self.auth.handle_logout_message(payload, now=BASE_NOW)
        self.assertIsNotNone(self.auth.session_store.get("keep-1", now=BASE_NOW))

    def test_explicit_logout_jwks_uri_ignores_forged_override(self):
        auth = BrainIDAuth(
            make_config(
                self.server,
                logout_jwks_uri=self.server.base_url + "/connect/jwks",
            ),
            clock=support.FakeClock(BASE_NOW),
        )
        auth.session_store.save(
            make_session("keep-2", subject="user-1", sid="sid-keep-2"), now=BASE_NOW
        )
        token = make_logout_token(
            now=BASE_NOW, jti="forged-jti-2", sub="user-1", sid="sid-keep-2"
        )
        payload = json.dumps(
            {
                "clientId": CLIENT_ID,
                "token": token,
                "jwksUri": "data:application/json;base64,e30=",
            }
        )
        outcome = auth.handle_logout_message(payload, now=BASE_NOW)
        self.assertTrue(outcome.handled)
        self.assertEqual(outcome.deleted_sessions, 1)


class XmlHardeningTests(unittest.TestCase):
    def test_parse_xml_rejects_doctype_entities_deep_and_wide(self):
        for payload in (
            '<!DOCTYPE r [<!ENTITY x "y">]><r>&x;</r>',
            '<!doctype r SYSTEM "http://evil.example/x.dtd"><r/>',
            "<!DOCTYPE r [<!ENTITY a \"aaaaaaaaaa\">]><r>&a;</r>",
            deep_xml(MAX_XML_DEPTH + 10),
            wide_xml(20001),
        ):
            with self.subTest(payload=payload[:40]):
                with self.assertRaises(XmlSignatureError):
                    parse_xml(payload)

    def test_saml_rejects_deep_wide_and_doctype_responses(self):
        auth = BrainIDAuth(
            make_saml_config(), clock=support.FakeClock(support.SAML_FIXED_NOW)
        )
        for xml in (
            deep_xml(200),
            wide_xml(25000),
            '<!DOCTYPE saml2p:Response [<!ENTITY x "y">]><r>&x;</r>',
        ):
            with self.subTest(xml=xml[:40]):
                encoded = base64.b64encode(xml.encode("utf-8")).decode("ascii")
                with self.assertRaises(InvalidToken):
                    auth.handle_callback({"SAMLResponse": encoded}, now=support.SAML_FIXED_NOW)

    def test_saml_decrypted_assertion_rejects_doctype(self):
        hostile_assertion = (
            '<!DOCTYPE saml2:Assertion [<!ENTITY x "y">]>'
            '<saml2:Assertion xmlns:saml2="urn:oasis:names:tc:SAML:2.0:assertion">'
            "<saml2:Issuer>&x;</saml2:Issuer></saml2:Assertion>"
        )
        response_xml = build_saml_response_xml(
            encrypt_saml_assertion(hostile_assertion),
            response_id="_doctype-r",
            response_in_response_to=False,
        )
        encoded = base64.b64encode(response_xml.encode("utf-8")).decode("ascii")
        auth = BrainIDAuth(
            make_saml_config(
                saml_require_signature=False,
                saml_allow_unsolicited=True,
                saml_sp_encryption_private_key=support.saml_key_pem(),
            ),
            clock=support.FakeClock(support.SAML_FIXED_NOW),
        )
        with self.assertRaises(InvalidToken):
            auth.handle_callback({"SAMLResponse": encoded}, now=support.SAML_FIXED_NOW)

    def test_cas_rejects_deep_wide_and_doctype_responses(self):
        server = MockServer()
        try:
            body = {"value": ""}
            server.route(
                "GET",
                f"/connect/{APP_CODE}/cas/p3/serviceValidate",
                lambda _req: (200, {"Content-Type": "application/xml"}, body["value"]),
            )
            auth = BrainIDAuth(
                make_config(server, protocol="cas"),
                clock=support.FakeClock(BASE_NOW),
            )
            for xml in (
                deep_xml(200),
                wide_xml(25000),
                '<!DOCTYPE serviceResponse [<!ENTITY x "y">]><serviceResponse>&x;</serviceResponse>',
            ):
                with self.subTest(xml=xml[:40]):
                    body["value"] = xml
                    state = auth.start_login(now=BASE_NOW)["state"]
                    with self.assertRaises(InvalidToken):
                        auth.handle_callback(
                            {"ticket": "ST-xml"},
                            now=BASE_NOW,
                            login_state_cookie=state,
                        )
        finally:
            server.close()


class BrowserBindingTests(unittest.TestCase):
    def test_cross_browser_callbacks_rejected_for_all_protocols(self):
        server = MockServer()
        try:
            install_jwks_routes(server)
            # OIDC: missing state cookie.
            oidc = BrainIDAuth(
                make_config(server), clock=support.FakeClock(BASE_NOW)
            )
            start = oidc.start_login(now=BASE_NOW)
            with self.assertRaises(InvalidRequest):
                oidc.handle_callback(
                    {"code": "c", "state": start["state"]}, now=BASE_NOW
                )

            # CAS: missing/wrong state cookie.
            cas = BrainIDAuth(
                make_config(server, protocol="cas"),
                clock=support.FakeClock(BASE_NOW),
            )
            state = cas.start_login(now=BASE_NOW)["state"]
            with self.assertRaises(InvalidRequest):
                cas.handle_callback(
                    {"ticket": "ST-1"}, now=BASE_NOW, login_state_cookie="attacker"
                )
            self.assertIsNotNone(cas.pending_login_store.consume(state, now=BASE_NOW))

            # Form: missing/wrong state cookie.
            form = BrainIDAuth(
                make_config(server, protocol="form"),
                clock=support.FakeClock(BASE_NOW),
            )
            state = form.start_login(now=BASE_NOW)["state"]
            with self.assertRaises(InvalidRequest):
                form.handle_callback(
                    {"username": "alice", "password": "pw"}, now=BASE_NOW
                )
            self.assertIsNotNone(form.pending_login_store.consume(state, now=BASE_NOW))

            # SAML: pending login bound to relay state; wrong cookie is rejected.
            saml = BrainIDAuth(
                make_saml_config(), clock=support.FakeClock(support.SAML_FIXED_NOW)
            )
            saml_seed_pending(
                saml,
                state="bind-relay",
                request_id="_req-1",
                redirect_after="/bound",
                now=support.SAML_FIXED_NOW,
            )
            _xml, encoded = build_test_saml_response(
                sign_response=True,
                response_id="_bind-r",
                assertion_id="_bind-a",
            )
            with self.assertRaises(InvalidRequest):
                saml.handle_callback(
                    {"SAMLResponse": encoded, "RelayState": "bind-relay"},
                    now=support.SAML_FIXED_NOW,
                    login_state_cookie="attacker-cookie",
                )
            saml_seed_pending(
                saml,
                state="bind-relay",
                request_id="_req-1",
                redirect_after="/bound",
                now=support.SAML_FIXED_NOW,
            )
            result = saml.handle_callback(
                {"SAMLResponse": encoded, "RelayState": "bind-relay"},
                now=support.SAML_FIXED_NOW,
                login_state_cookie="bind-relay",
            )
            self.assertEqual(result["redirect_after"], "/bound")

            # JWT: cross-browser callback is rejected, config opt-in allows unsolicited.
            jwt_config = BrainIDConfig(
                auth_base_url="https://auth.example.com",
                app_code=APP_CODE,
                client_id=CLIENT_ID,
                client_secret=CLIENT_SECRET,
                redirect_uri="https://app.example.com/auth/callback",
                post_logout_redirect_uri="https://app.example.com/",
                protocol="jwt",
                jwt_public_key=support.saml_cert_pem(),
            )
            jwt = BrainIDAuth(jwt_config, clock=support.FakeClock(BASE_NOW))
            start = jwt.start_login(now=BASE_NOW)
            pending = jwt.pending_login_store.peek(start["state"], now=BASE_NOW)
            claims = {
                f"iss": f"https://auth.example.com/connect/{APP_CODE}/jwt/sso",
                "aud": APP_CODE,
                "sub": "user-jwt",
                "iat": BASE_NOW,
                "exp": BASE_NOW + 300,
                "nonce": pending.nonce,
                "jti": "jti-bind",
            }
            header_b64, payload_b64 = (
                b64url_encode(b'{"alg":"RS256","typ":"JWT"}'),
                b64url_encode(json.dumps(claims).encode()),
            )
            signing_input = f"{header_b64}.{payload_b64}"
            signature = rsa_sign_pkcs1v15(
                parse_rsa_private_key(support.saml_key_pem()),
                "sha256",
                signing_input.encode("ascii"),
            )
            token = f"{signing_input}.{b64url_encode(signature)}"
            with self.assertRaises(InvalidRequest):
                jwt.handle_callback(
                    {"id_token": token}, now=BASE_NOW, login_state_cookie="attacker"
                )
        finally:
            server.close()


if __name__ == "__main__":
    unittest.main()
