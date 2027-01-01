import base64
import hashlib
import json
import os
import sys
import unittest
import urllib.parse
import xml.dom.minidom as minidom

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import support
from support import (
    CLIENT_ID,
    DROP,
    KEY1,
    KEY2,
    MockServer,
    SAML_FIXED_NOW,
    SAML_FIXTURE_ACS,
    SAML_FIXTURE_ISSUER,
    SAML_FIXTURE_RELAY_STATE,
    SAML_FIXTURE_REQUEST_ID,
    SAML_FIXTURE_SP_ENTITY,
    build_saml_metadata_xml,
    build_saml_response_xml,
    build_test_saml_response,
    encrypt_saml_assertion,
    enveloped_sign_xml,
    install_jwks_routes,
    jwks_document,
    make_logout_token,
    make_saml_config,
    parse_query_values,
    read_fixture,
    saml_cert_b64,
    saml_cert_pem,
    saml_key_pem,
    saml_seed_pending,
)

from oapi_sdk import BrainIDAuth, InvalidToken, ServerError
from oapi_sdk.core.rsa import (
    decode_pem,
    parse_certificate_der_from_text,
    parse_rsa_private_key,
    rsa_verify_pkcs1v15,
    rsa_sign_pkcs1v15,
)
from oapi_sdk.core.xml_security import (
    DSIG_NS,
    ENVELOPED_SIGNATURE_URI,
    EXC_C14N_URI,
    RSA_SHA256_URI,
    SHA256_DIGEST_URI,
    exclusive_c14n,
    parse_xml,
)

NOW = SAML_FIXED_NOW


def b64_of(xml: str) -> str:
    return base64.b64encode(xml.encode("utf-8")).decode("ascii")


def decode_b64(b64_text: str) -> str:
    return base64.b64decode(b64_text).decode("utf-8")


def sign_response_uri_empty(response_xml: str) -> str:
    document = parse_xml(response_xml)
    canonical = exclusive_c14n(document.documentElement)
    digest = base64.b64encode(
        hashlib.sha256(canonical.encode("utf-8")).digest()
    ).decode("ascii")
    signed_info = (
        f'<ds:SignedInfo xmlns:ds="{DSIG_NS}">'
        f'<ds:CanonicalizationMethod Algorithm="{EXC_C14N_URI}"></ds:CanonicalizationMethod>'
        f'<ds:SignatureMethod Algorithm="{RSA_SHA256_URI}"></ds:SignatureMethod>'
        '<ds:Reference URI=""><ds:Transforms>'
        f'<ds:Transform Algorithm="{ENVELOPED_SIGNATURE_URI}"></ds:Transform>'
        f'<ds:Transform Algorithm="{EXC_C14N_URI}"></ds:Transform>'
        f"</ds:Transforms>"
        f'<ds:DigestMethod Algorithm="{SHA256_DIGEST_URI}"></ds:DigestMethod>'
        f"<ds:DigestValue>{digest}</ds:DigestValue>"
        "</ds:Reference></ds:SignedInfo>"
    )
    key = parse_rsa_private_key(saml_key_pem())
    signature = base64.b64encode(
        rsa_sign_pkcs1v15(key, "sha256", signed_info.encode("utf-8"))
    ).decode("ascii")
    cert_der, _public_key = parse_certificate_der_from_text(saml_cert_pem())
    signature_xml = (
        f'<ds:Signature xmlns:ds="{DSIG_NS}">{signed_info}'
        f"<ds:SignatureValue>{signature}</ds:SignatureValue>"
        f"<ds:KeyInfo><ds:X509Data><ds:X509Certificate>"
        f"{base64.b64encode(cert_der).decode('ascii')}"
        "</ds:X509Certificate></ds:X509Data></ds:KeyInfo></ds:Signature>"
    )
    start = response_xml.find("<saml2p:Response")
    opening_end = response_xml.find(">", start) + 1
    return (
        response_xml[:opening_end]
        + signature_xml
        + response_xml[opening_end:]
    )


def call_saml(auth, params, now=NOW, state=None):
    """Invoke the SAML callback with the browser-bound login state cookie."""
    if state is None and isinstance(params, dict):
        state = params.get("RelayState")
    return auth.handle_callback(params, now=now, login_state_cookie=state)


class SamlFixtureTests(unittest.TestCase):
    def make_auth(self, **overrides):
        return BrainIDAuth(
            make_saml_config(**overrides), clock=support.FakeClock(NOW)
        )

    def test_all_brainid_fixtures_succeed_at_fixed_clock(self):
        cases = [
            ("saml-response-signed", False),
            ("saml-response-assertion-signed", False),
            ("saml-response-encrypted", True),
        ]
        for name, encrypted in cases:
            with self.subTest(fixture=name):
                overrides = (
                    {"saml_sp_encryption_private_key": saml_key_pem()}
                    if encrypted
                    else {}
                )
                auth = self.make_auth(**overrides)
                saml_seed_pending(auth, redirect_after="/welcome", now=NOW)
                fixture_b64 = read_fixture(name + ".b64")
                result = call_saml(auth, 
                    {"SAMLResponse": fixture_b64, "RelayState": SAML_FIXTURE_RELAY_STATE},
                    now=NOW,
                )
                session = result["session"]
                self.assertEqual(result["redirect_after"], "/welcome")
                self.assertEqual(session.subject, "user-1")
                self.assertEqual(session.sid, "sid-fixture-hash-1")
                self.assertEqual(session.id_token, "")
                self.assertEqual(session.access_token, "")
                self.assertIsNone(session.refresh_token)
                claims = session.claims
                self.assertEqual(claims["sub"], "user-1")
                self.assertEqual(claims["userId"], "user-1")
                self.assertEqual(claims["username"], "alice")
                self.assertEqual(claims["preferred_username"], "alice")
                self.assertEqual(claims["email"], "alice@example.com")
                self.assertEqual(claims["phone"], "13800000000")
                self.assertEqual(claims["displayName"], "Alice Example")
                self.assertEqual(claims["name"], "Alice Example")
                self.assertEqual(claims["nickName"], "alice")
                self.assertEqual(claims["name_id"], "user-1")
                self.assertEqual(claims["sid"], "sid-fixture-hash-1")
                self.assertIsNotNone(
                    auth.session_store.get(session.session_id, now=NOW)
                )
                self.assertIsNone(
                    auth.pending_login_store.consume(
                        SAML_FIXTURE_RELAY_STATE, now=NOW
                    )
                )
                check = auth.handle_session_check(
                    {"Cookie": f"brainid_session={session.session_id}"}, now=NOW
                )
                self.assertEqual(check.status, 200)
                self.assertEqual(check.json()["sid"], "sid-fixture-hash-1")

                # Replaying the same response must fail.
                with self.assertRaises(InvalidToken):
                    call_saml(auth, 
                        {
                            "SAMLResponse": fixture_b64,
                            "RelayState": SAML_FIXTURE_RELAY_STATE,
                        },
                        now=NOW,
                    )

    def test_encrypted_fixture_requires_sp_encryption_key(self):
        auth = self.make_auth()
        saml_seed_pending(auth)
        b64 = read_fixture("saml-response-encrypted.b64")
        with self.assertRaises(InvalidToken):
            call_saml(auth, 
                {"SAMLResponse": b64, "RelayState": SAML_FIXTURE_RELAY_STATE},
                now=NOW,
            )

    def test_encrypted_fixture_invalid_key_and_tampered_ciphertext_fail(self):
        b64 = read_fixture("saml-response-encrypted.b64")
        auth = self.make_auth(saml_sp_encryption_private_key="not-a-private-key")
        saml_seed_pending(auth)
        with self.assertRaises(InvalidToken):
            call_saml(auth, 
                {"SAMLResponse": b64, "RelayState": SAML_FIXTURE_RELAY_STATE},
                now=NOW,
            )

        fixture_xml = read_fixture("saml-response-encrypted.xml")
        parts = fixture_xml.split("<xenc:CipherValue>")
        self.assertEqual(len(parts), 3)
        data_part = parts[2]
        original_char = data_part[0]
        replacement = "A" if original_char != "A" else "B"
        tampered_xml = (
            parts[0]
            + "<xenc:CipherValue>"
            + parts[1]
            + "<xenc:CipherValue>"
            + replacement
            + data_part[1:]
        )
        auth2 = self.make_auth(saml_sp_encryption_private_key=saml_key_pem())
        saml_seed_pending(auth2)
        with self.assertRaises(InvalidToken):
            call_saml(auth2, 
                {
                    "SAMLResponse": b64_of(tampered_xml),
                    "RelayState": SAML_FIXTURE_RELAY_STATE,
                },
                now=NOW,
            )

    def test_plain_and_encrypted_assertion_together_rejected(self):
        fixture_xml = read_fixture("saml-response-encrypted.xml")
        injected = fixture_xml.replace(
            "</saml2p:Status>",
            '</saml2p:Status><saml2:Assertion xmlns:saml2="urn:oasis:names:tc:SAML:2.0:assertion" '
            'ID="_plain-extra" IssueInstant="2026-12-28T07:06:40.000Z" Version="2.0"></saml2:Assertion>',
            1,
        )
        self.assertNotEqual(injected, fixture_xml)
        auth = self.make_auth(saml_sp_encryption_private_key=saml_key_pem())
        saml_seed_pending(auth)
        with self.assertRaises(InvalidToken):
            call_saml(auth, 
                {
                    "SAMLResponse": b64_of(injected),
                    "RelayState": SAML_FIXTURE_RELAY_STATE,
                },
                now=NOW,
            )

    def test_fixture_invalid_certificate_config_and_wrong_idp_entity(self):
        b64 = read_fixture("saml-response-signed.b64")
        auth = self.make_auth(saml_idp_certificate="not-a-certificate")
        saml_seed_pending(auth)
        with self.assertRaises(InvalidToken):
            call_saml(auth, 
                {"SAMLResponse": b64, "RelayState": SAML_FIXTURE_RELAY_STATE},
                now=NOW,
            )

        auth2 = self.make_auth(saml_idp_entity_id="https://wrong-idp.example.com")
        saml_seed_pending(auth2)
        with self.assertRaises(InvalidToken):
            call_saml(auth2, 
                {"SAMLResponse": b64, "RelayState": SAML_FIXTURE_RELAY_STATE},
                now=NOW,
            )

    def test_tampered_fixture_content_and_signature_rejected(self):
        signed_xml = read_fixture("saml-response-signed.xml")
        tampered_content = signed_xml.replace(
            "alice@example.com", "mallory@example.com", 1
        )
        auth = self.make_auth()
        saml_seed_pending(auth)
        with self.assertRaises(InvalidToken):
            call_saml(auth, 
                {
                    "SAMLResponse": b64_of(tampered_content),
                    "RelayState": SAML_FIXTURE_RELAY_STATE,
                },
                now=NOW,
            )

        # Flatten tampered response into original XML.
        tampered_sig = signed_xml.replace(
            "<ds:SignatureValue>", "<ds:SignatureValue>AAAA", 1
        )
        auth2 = self.make_auth()
        saml_seed_pending(auth2)
        with self.assertRaises(InvalidToken):
            call_saml(auth2, 
                {
                    "SAMLResponse": b64_of(tampered_sig),
                    "RelayState": SAML_FIXTURE_RELAY_STATE,
                },
                now=NOW,
            )

        assertion_xml = read_fixture("saml-response-assertion-signed.xml")
        tampered_assertion = assertion_xml.replace(
            "alice@example.com", "mallory@example.com", 1
        )
        auth3 = self.make_auth()
        saml_seed_pending(auth3)
        with self.assertRaises(InvalidToken):
            call_saml(auth3, 
                {
                    "SAMLResponse": b64_of(tampered_assertion),
                    "RelayState": SAML_FIXTURE_RELAY_STATE,
                },
                now=NOW,
            )

    def test_unsupported_signature_algorithm_rejected(self):
        signed_xml = read_fixture("saml-response-signed.xml").replace(
            "http://www.w3.org/2001/04/xmldsig-more#rsa-sha256",
            "http://www.w3.org/2000/09/xmldsig#rsa-sha1",
            1,
        )
        auth = self.make_auth()
        saml_seed_pending(auth)
        with self.assertRaises(InvalidToken):
            call_saml(auth, 
                {
                    "SAMLResponse": b64_of(signed_xml),
                    "RelayState": SAML_FIXTURE_RELAY_STATE,
                },
                now=NOW,
            )

    def test_fixture_duplicate_id_and_wrapping_rejected(self):
        # Duplicate assertion ID outside the signed Assertion but inside Response.
        assertion_response = read_fixture("saml-response-assertion-signed.xml")
        document = minidom.parseString(assertion_response.encode("utf-8"))
        assertion = document.getElementsByTagNameNS(
            "urn:oasis:names:tc:SAML:2.0:assertion", "Assertion"
        )[0]
        assertion_id = assertion.getAttribute("ID")
        duplicated = assertion_response.replace(
            "</saml2p:Response>",
            f'<saml2p:Extensions><saml2:Assertion ID="{assertion_id}" '
            'IssueInstant="2026-12-28T07:06:40.000Z" Version="2.0"></saml2:Assertion>'
            "</saml2p:Extensions></saml2p:Response>",
            1,
        )
        auth = self.make_auth()
        saml_seed_pending(auth)
        with self.assertRaises(InvalidToken):
            call_saml(auth, 
                {
                    "SAMLResponse": b64_of(duplicated),
                    "RelayState": SAML_FIXTURE_RELAY_STATE,
                },
                now=NOW,
            )

        # Signature wrapping: outer unsigned Assertion wrapping the signed Assertion.
        start = assertion_response.find("<saml2:Assertion")
        end = assertion_response.find("</saml2:Assertion>") + len("</saml2:Assertion>")
        signed_assertion = assertion_response[start:end]
        wrapped_assertion = (
            f'<saml2:Assertion ID="_evil" IssueInstant="2026-12-28T07:06:40.000Z" Version="2.0">'
            f"<saml2:Issuer>{SAML_FIXTURE_ISSUER}</saml2:Issuer>{signed_assertion}</saml2:Assertion>"
        )
        wrapped_response = build_saml_response_xml(
            wrapped_assertion,
            response_id="_wrap-response",
            now=NOW,
        )
        auth2 = self.make_auth()
        saml_seed_pending(auth2)
        with self.assertRaises(InvalidToken):
            call_saml(auth2, 
                {
                    "SAMLResponse": b64_of(wrapped_response),
                    "RelayState": SAML_FIXTURE_RELAY_STATE,
                },
                now=NOW,
            )

        # Wrapping a signed Response inside another unsigned Response.
        signed_response = read_fixture("saml-response-signed.xml")
        signed_response_body = (
            signed_response.split("?>", 1)[-1]
            if signed_response.startswith("<?xml")
            else signed_response
        )
        wrapped_outer = build_saml_response_xml(
            signed_response_body,
            response_id="_outer-response",
            issue_instant=None,
        )
        auth3 = self.make_auth()
        saml_seed_pending(auth3)
        with self.assertRaises(InvalidToken):
            call_saml(auth3, 
                {
                    "SAMLResponse": b64_of(wrapped_outer),
                    "RelayState": SAML_FIXTURE_RELAY_STATE,
                },
                now=NOW,
            )

    def test_multiple_direct_signatures_rejected(self):
        signed_xml = read_fixture("saml-response-signed.xml").replace(
            "</saml2p:Response>",
            '<ds:Signature xmlns:ds="http://www.w3.org/2000/09/xmldsig#"></ds:Signature>'
            "</saml2p:Response>",
            1,
        )
        auth = self.make_auth()
        saml_seed_pending(auth)
        with self.assertRaises(InvalidToken):
            call_saml(auth, 
                {
                    "SAMLResponse": b64_of(signed_xml),
                    "RelayState": SAML_FIXTURE_RELAY_STATE,
                },
                now=NOW,
            )

    def test_saml_logout_notification_by_sid_and_subject(self):
        server = MockServer()
        try:
            install_jwks_routes(server)
            config = make_saml_config(
                auth_internal_base_url=server.base_url,
                logout_jwks_uri=server.base_url + "/connect/jwks",
            )
            auth = BrainIDAuth(config, clock=support.FakeClock(NOW))
            saml_seed_pending(auth)
            result = call_saml(auth, 
                {
                    "SAMLResponse": read_fixture("saml-response-signed.b64"),
                    "RelayState": SAML_FIXTURE_RELAY_STATE,
                },
                now=NOW,
            )
            session = result["session"]
            cookie = {"Cookie": f"brainid_session={session.session_id}"}
            self.assertEqual(auth.handle_session_check(cookie, now=NOW).status, 200)

            token = make_logout_token(
                issuer=SAML_FIXTURE_ISSUER,
                aud=CLIENT_ID,
                now=NOW,
                jti="saml-logout-sid",
                sub=DROP,
                sid="sid-fixture-hash-1",
            )
            response = auth.handle_logout_notification(
                method="POST",
                content_type="application/jwt",
                body=token.encode("utf-8"),
                now=NOW,
            )
            self.assertEqual(response.status, 200)
            self.assertEqual(response.json(), {"ok": True})
            self.assertIsNone(auth.session_store.get(session.session_id, now=NOW))
            self.assertEqual(auth.handle_session_check(cookie, now=NOW).status, 401)
            self.assertTrue(
                auth.revocation_store.is_revoked_sid("sid-fixture-hash-1", now=NOW)
            )
        finally:
            server.close()


class SamlGeneratedAndValidationTests(unittest.TestCase):
    def make_auth(self, **overrides):
        return BrainIDAuth(
            make_saml_config(**overrides), clock=support.FakeClock(NOW)
        )

    def run_generated(self, *, auth=None, now=NOW, state="relay-1", request_id="_req-1",
                      relay_after="/after-saml", relay_state="__default__", **build_kwargs):
        auth = auth or self.make_auth()
        saml_seed_pending(
            auth, state=state, request_id=request_id, redirect_after=relay_after, now=now
        )
        _xml, encoded = build_test_saml_response(
            response_id=build_kwargs.pop("response_id", "_resp-" + state),
            assertion_id=build_kwargs.pop("assertion_id", "_assert-" + state),
            **build_kwargs,
        )
        params = {"SAMLResponse": encoded}
        if relay_state == "__default__":
            params["RelayState"] = state
        elif relay_state is not None:
            params["RelayState"] = relay_state
        return auth, build_kwargs, call_saml(auth, params, now=now, state=state)

    def test_generated_signed_response_assertion_and_encrypted(self):
        cases = [
            {"sign_response": True, "sign_assertion": False, "encrypt_assertion": False},
            {"sign_response": False, "sign_assertion": True, "encrypt_assertion": False},
            {"sign_response": False, "sign_assertion": True, "encrypt_assertion": True},
        ]
        for index, options in enumerate(cases):
            with self.subTest(options=options):
                overrides = (
                    {"saml_sp_encryption_private_key": saml_key_pem()}
                    if options["encrypt_assertion"]
                    else {}
                )
                auth = self.make_auth(**overrides)
                state = f"gen-relay-{index}"
                auth, _, result = self.run_generated(
                    auth=auth, state=state, **options
                )
                self.assertEqual(result["redirect_after"], "/after-saml")
                self.assertEqual(result["session"].subject, "user-1")
                self.assertEqual(result["session"].sid, "sid-test-1")

    def test_generated_sha384_and_sha512_signatures_accepted(self):
        auth = self.make_auth()
        auth, _, result = self.run_generated(
            auth=auth,
            state="sha384-relay",
            sign_response=True,
            sign_response_algorithm="sha384",
        )
        self.assertEqual(result["session"].subject, "user-1")

        auth2 = self.make_auth()
        auth2, _, result2 = self.run_generated(
            auth=auth2,
            state="sha512-relay",
            sign_assertion=True,
            sign_assertion_algorithm="sha512",
        )
        self.assertEqual(result2["session"].subject, "user-1")

    def test_unsigned_response_requires_signature_by_default_and_can_be_allowed(self):
        auth = self.make_auth()
        with self.assertRaises(InvalidToken):
            self.run_generated(
                auth=auth, state="unsigned-relay", sign_response=False, sign_assertion=False
            )

        auth2 = self.make_auth(saml_require_signature=False)
        auth2, _, result = self.run_generated(
            auth=auth2, state="unsigned-ok", sign_response=False, sign_assertion=False
        )
        self.assertEqual(result["session"].subject, "user-1")

    def test_wrong_key_signature_rejected(self):
        auth = self.make_auth()
        saml_seed_pending(auth, state="wrong-key", request_id="_req-1", now=NOW)
        assertion_xml = support.build_saml_assertion_xml(assertion_id="_wrong-a")
        response_xml = build_saml_response_xml(
            assertion_xml, response_id="_wrong-r", now=NOW
        )
        # Sign with KEY2 while embedding the fixture (KEY1) certificate.
        signed_wrong = enveloped_sign_xml(
            response_xml, "_wrong-r", private_key=KEY2
        )
        with self.assertRaises(InvalidToken):
            call_saml(auth, 
                {"SAMLResponse": b64_of(signed_wrong), "RelayState": "wrong-key"},
                now=NOW,
            )

    def test_signed_claim_and_condition_failures(self):
        cases = {
            "wrong_audience": {
                "assertion_kwargs": {"audience": "https://other-sp.example.com"}
            },
            "expired_conditions": {
                "assertion_kwargs": {
                    "not_on_or_after": NOW - 61,
                    "subject_confirmation_not_on_or_after": NOW - 61,
                }
            },
            "expired_boundary": {
                "assertion_kwargs": {
                    "not_on_or_after": NOW - 60,
                    "subject_confirmation_not_on_or_after": NOW - 60,
                }
            },
            "not_yet_valid": {
                "assertion_kwargs": {"not_before": NOW + 61}
            },
            "wrong_issuer": {
                "assertion_kwargs": {"issuer": "https://wrong.example.com"},
                "response_kwargs": {"issuer": "https://wrong.example.com"},
            },
            "wrong_response_issuer": {
                "response_kwargs": {"issuer": "https://wrong.example.com"}
            },
            "wrong_assertion_issuer": {
                "assertion_kwargs": {"issuer": "https://wrong.example.com"}
            },
            "wrong_destination": {
                "response_kwargs": {"destination": "https://evil.example.com"}
            },
            "status_failure": {
                "response_kwargs": {"status": "urn:oasis:names:tc:SAML:2.0:status:Requester"}
            },
            "empty_name_id": {"assertion_kwargs": {"name_id": ""}},
            "wrong_recipient": {
                "assertion_kwargs": {
                    "subject_confirmation_recipient": "https://evil.example.com"
                }
            },
            "expired_subject_confirmation": {
                "assertion_kwargs": {"subject_confirmation_not_on_or_after": NOW - 61}
            },
            "missing_conditions": {
                "assertion_kwargs": {"include_conditions": False}
            },
            "missing_audience_restriction": {
                "assertion_kwargs": {"include_audience_restriction": False}
            },
            "bad_assertion_version": {
                "assertion_kwargs": {"status_version": "1.1"}
            },
            "bad_response_version": {
                "response_kwargs": {"version": "1.1"}
            },
        }
        for index, (name, kwargs) in enumerate(cases.items()):
            with self.subTest(name=name):
                auth = self.make_auth()
                with self.assertRaises(InvalidToken):
                    self.run_generated(
                        auth=auth,
                        state=f"bad-{index}",
                        sign_response=True,
                        **kwargs,
                    )

    def test_in_response_to_and_relay_state_validation(self):
        # Mismatch between Response and SubjectConfirmationData InResponseTo.
        auth = self.make_auth()
        with self.assertRaises(InvalidToken):
            self.run_generated(
                auth=auth,
                state="mismatch-irt",
                sign_response=True,
                assertion_kwargs={"in_response_to": "_req-1"},
                response_kwargs={"in_response_to": "_req-2"},
            )

        # Unknown InResponseTo (no pending).
        auth2 = self.make_auth()
        _xml, encoded = build_test_saml_response(
            sign_response=True,
            response_id="_unknown-irt-r",
            assertion_id="_unknown-irt-a",
        )
        with self.assertRaises(InvalidToken):
            call_saml(auth2, 
                {"SAMLResponse": encoded, "RelayState": "relay-x"}, now=NOW
            )

        # RelayState mismatch.
        auth3 = self.make_auth()
        saml_seed_pending(
            auth3, state="expected-state", request_id="_req-1", now=NOW
        )
        _xml2, encoded2 = build_test_saml_response(
            sign_response=True, response_id="_relay-r", assertion_id="_relay-a"
        )
        with self.assertRaises(InvalidToken):
            call_saml(auth3, 
                {"SAMLResponse": encoded2, "RelayState": "wrong-state"}, now=NOW
            )

        # Matching InResponseTo without RelayState is accepted and consumes pending.
        auth4 = self.make_auth()
        saml_seed_pending(
            auth4,
            state="no-relay-state",
            request_id="_req-1",
            redirect_after="/no-relay-dest",
            now=NOW,
        )
        _xml3, encoded3 = build_test_saml_response(
            sign_response=True, response_id="_norelay-r", assertion_id="_norelay-a"
        )
        result = call_saml(auth4, {"SAMLResponse": encoded3}, now=NOW, state="no-relay-state")
        self.assertEqual(result["redirect_after"], "/no-relay-dest")
        self.assertIsNone(
            auth4.pending_login_store.consume("no-relay-state", now=NOW)
        )

    def test_pending_login_one_time_and_relay_after(self):
        auth = self.make_auth()
        saml_seed_pending(
            auth,
            state="relay-once",
            request_id="_req-1",
            redirect_after="/dash",
            now=NOW,
        )
        _xml, encoded = build_test_saml_response(
            sign_response=True, response_id="_once-r", assertion_id="_once-a"
        )
        result = call_saml(auth, 
            {"SAMLResponse": encoded, "RelayState": "relay-once"}, now=NOW
        )
        self.assertEqual(result["redirect_after"], "/dash")
        self.assertIsNone(auth.pending_login_store.consume("relay-once", now=NOW))
        with self.assertRaises(InvalidToken):
            call_saml(auth, 
                {"SAMLResponse": encoded, "RelayState": "relay-once"}, now=NOW
            )

    def test_idp_initiated_responses(self):
        idp_kwargs = {
            "assertion_kwargs": {
                "in_response_to": None,
                "in_response_to_on_confirmation": False,
            },
            "response_kwargs": {"response_in_response_to": False},
        }
        # No RelayState / no pending -> rejected unless explicitly opted in.
        strict = self.make_auth()
        _strict_xml, strict_encoded = build_test_saml_response(
            sign_response=True,
            response_id="_idp-strict-r1",
            assertion_id="_idp-strict-a1",
            **idp_kwargs,
        )
        with self.assertRaises(InvalidToken):
            call_saml(strict, {"SAMLResponse": strict_encoded}, now=NOW)

        # No RelayState / no pending -> allowed with redirect_after "/" once opted in.
        auth = self.make_auth(saml_allow_unsolicited=True)
        _xml, encoded = build_test_saml_response(
            sign_response=True,
            response_id="_idp-r1",
            assertion_id="_idp-a1",
            **idp_kwargs,
        )
        result = call_saml(auth, {"SAMLResponse": encoded}, now=NOW)
        self.assertEqual(result["redirect_after"], "/")
        self.assertEqual(result["session"].subject, "user-1")
        # Same IdP-initiated response replayed -> rejected.
        with self.assertRaises(InvalidToken):
            call_saml(auth, {"SAMLResponse": encoded}, now=NOW)

        # RelayState matching pending state consumes it and uses redirect_after.
        auth2 = self.make_auth(saml_allow_unsolicited=True)
        saml_seed_pending(
            auth2,
            state="idp-state",
            request_id="_old-request",
            redirect_after="/idp-destination",
            now=NOW,
        )
        _xml2, encoded2 = build_test_saml_response(
            sign_response=True,
            response_id="_idp-r2",
            assertion_id="_idp-a2",
            **idp_kwargs,
        )
        result2 = call_saml(auth2, 
            {"SAMLResponse": encoded2, "RelayState": "idp-state"}, now=NOW
        )
        self.assertEqual(result2["redirect_after"], "/idp-destination")
        self.assertIsNone(auth2.pending_login_store.consume("idp-state", now=NOW))

        # Unknown RelayState still allowed as IdP-initiated with "/".
        auth3 = self.make_auth(saml_allow_unsolicited=True)
        _xml3, encoded3 = build_test_saml_response(
            sign_response=True,
            response_id="_idp-r3",
            assertion_id="_idp-a3",
            **idp_kwargs,
        )
        result3 = call_saml(auth3, 
            {"SAMLResponse": encoded3, "RelayState": "unknown-relay"}, now=NOW
        )
        self.assertEqual(result3["redirect_after"], "/")

    def test_pending_ttl_expiry_for_in_response_to(self):
        auth = self.make_auth()
        saml_seed_pending(auth, state="expired-pending", request_id="_req-1", now=NOW)
        _xml, encoded = build_test_saml_response(
            sign_response=True, response_id="_ttl-r", assertion_id="_ttl-a"
        )
        with self.assertRaises(InvalidToken):
            call_saml(auth, 
                {"SAMLResponse": encoded, "RelayState": "expired-pending"},
                now=NOW + 700,
            )

    def test_invalid_xml_or_missing_response_params(self):
        auth = self.make_auth()
        from oapi_sdk.errors import InvalidRequest

        for params in ({}, {"SAMLResponse": ""}, {"SAMLResponse": "   "}):
            with self.subTest(params=params):
                with self.assertRaises(InvalidRequest):
                    call_saml(auth, params, now=NOW)
        for body in ("not-base64!!!", b64_of("not xml"), b64_of("<a></a>")):
            with self.subTest(body=body[:20]):
                saml_seed_pending(auth)
                with self.assertRaises(InvalidToken):
                    call_saml(auth, 
                        {"SAMLResponse": body, "RelayState": SAML_FIXTURE_RELAY_STATE},
                        now=NOW,
                    )


    def test_pkcs1_private_key_pem_supported_for_sp_signing(self):
        from oapi_sdk.core.rsa import _parse_der_root, _parse_sequence

        label, der = decode_pem(saml_key_pem())
        self.assertEqual(label, "PRIVATE KEY")
        _tag, value = _parse_der_root(der)
        items = _parse_sequence(value)
        pkcs1_der = items[2][1]
        pkcs1_b64 = base64.b64encode(pkcs1_der).decode("ascii")
        pkcs1_pem = (
            "-----BEGIN RSA PRIVATE KEY-----\n"
            + "\n".join(
                pkcs1_b64[i : i + 64] for i in range(0, len(pkcs1_b64), 64)
            )
            + "\n-----END RSA PRIVATE KEY-----"
        )
        parsed8 = parse_rsa_private_key(saml_key_pem())
        parsed1 = parse_rsa_private_key(pkcs1_pem)
        self.assertEqual(
            (parsed8.n, parsed8.e, parsed8.d), (parsed1.n, parsed1.e, parsed1.d)
        )
        auth = BrainIDAuth(
            make_saml_config(saml_sp_private_key=pkcs1_pem),
            clock=support.FakeClock(NOW),
        )
        result = auth.start_login(now=NOW)
        raw_query = urllib.parse.urlsplit(result["url"]).query
        params = urllib.parse.parse_qs(raw_query)
        signed_content = raw_query.rsplit("&Signature=", 1)[0]
        signature = base64.b64decode(params["Signature"][0])
        _cert_der, public_key = parse_certificate_der_from_text(saml_cert_pem())
        self.assertTrue(
            rsa_verify_pkcs1v15(
                public_key, "sha256", signed_content.encode("ascii"), signature
            )
        )

    def test_reference_empty_uri_signature_supported(self):
        assertion_xml = support.build_saml_assertion_xml(
            assertion_id="_uri-a", in_response_to="_req-1"
        )
        response_xml = build_saml_response_xml(
            assertion_xml, response_id="_uri-r", in_response_to="_req-1"
        )
        document = parse_xml(response_xml)
        canonical = exclusive_c14n(document.documentElement)
        digest = base64.b64encode(
            hashlib.sha256(canonical.encode("utf-8")).digest()
        ).decode("ascii")
        signed_info = (
            f'<ds:SignedInfo xmlns:ds="{DSIG_NS}">'
            f'<ds:CanonicalizationMethod Algorithm="{EXC_C14N_URI}"></ds:CanonicalizationMethod>'
            f'<ds:SignatureMethod Algorithm="{RSA_SHA256_URI}"></ds:SignatureMethod>'
            '<ds:Reference URI=""><ds:Transforms>'
            f'<ds:Transform Algorithm="{ENVELOPED_SIGNATURE_URI}"></ds:Transform>'
            f'<ds:Transform Algorithm="{EXC_C14N_URI}"></ds:Transform>'
            f"</ds:Transforms>"
            f'<ds:DigestMethod Algorithm="{SHA256_DIGEST_URI}"></ds:DigestMethod>'
            f"<ds:DigestValue>{digest}</ds:DigestValue>"
            "</ds:Reference></ds:SignedInfo>"
        )
        key = parse_rsa_private_key(saml_key_pem())
        signature = base64.b64encode(
            rsa_sign_pkcs1v15(key, "sha256", signed_info.encode("utf-8"))
        ).decode("ascii")
        cert_der, _public_key = parse_certificate_der_from_text(saml_cert_pem())
        signature_xml = (
            f'<ds:Signature xmlns:ds="{DSIG_NS}">{signed_info}'
            f"<ds:SignatureValue>{signature}</ds:SignatureValue>"
            f"<ds:KeyInfo><ds:X509Data><ds:X509Certificate>"
            f"{base64.b64encode(cert_der).decode('ascii')}"
            "</ds:X509Certificate></ds:X509Data></ds:KeyInfo></ds:Signature>"
        )
        start = response_xml.find("<saml2p:Response")
        opening_end = response_xml.find(">", start) + 1
        signed_response = (
            response_xml[:opening_end] + signature_xml + response_xml[opening_end:]
        )
        auth = self.make_auth()
        saml_seed_pending(
            auth,
            state="uri-state",
            request_id="_req-1",
            redirect_after="/uri-ok",
            now=NOW,
        )
        result = call_saml(auth, 
            {"SAMLResponse": b64_of(signed_response), "RelayState": "uri-state"},
            now=NOW,
        )
        self.assertEqual(result["redirect_after"], "/uri-ok")

    def test_idless_idp_initiated_response_rejects_replay_by_digest(self):
        assertion_xml = support.build_saml_assertion_xml(
            assertion_id="_idless-a",
            in_response_to=None,
            in_response_to_on_confirmation=False,
        ).replace(' ID="_idless-a"', "", 1)
        response_xml = build_saml_response_xml(
            assertion_xml,
            response_id="_idless-r",
            response_in_response_to=False,
        ).replace(' ID="_idless-r"', "", 1)
        self.assertNotIn(' ID="', response_xml)
        encoded = b64_of(sign_response_uri_empty(response_xml))

        auth = self.make_auth(saml_allow_unsolicited=True)
        result = call_saml(auth, {"SAMLResponse": encoded}, now=NOW)
        self.assertEqual(result["session"].subject, "user-1")
        self.assertEqual(result["redirect_after"], "/")
        with self.assertRaises(InvalidToken):
            call_saml(auth, {"SAMLResponse": encoded}, now=NOW)

        other_assertion = support.build_saml_assertion_xml(
            assertion_id="_idless-a2",
            in_response_to=None,
            in_response_to_on_confirmation=False,
            session_index="sid-test-2",
        ).replace(' ID="_idless-a2"', "", 1)
        other_response = build_saml_response_xml(
            other_assertion,
            response_id="_idless-r2",
            response_in_response_to=False,
        ).replace(' ID="_idless-r2"', "", 1)
        other_encoded = b64_of(sign_response_uri_empty(other_response))
        other_result = call_saml(auth, {"SAMLResponse": other_encoded}, now=NOW)
        self.assertEqual(other_result["session"].sid, "sid-test-2")


class SamlMetadataTests(unittest.TestCase):
    def setUp(self):
        self.server = MockServer()
        self.metadata_xml = build_saml_metadata_xml(
            SAML_FIXTURE_ISSUER, saml_cert_b64()
        )
        self.metadata_status = 200
        self.server.route("GET", "/metadata", self._metadata_handler)

    def tearDown(self):
        self.server.close()

    def _metadata_handler(self, req):
        body = self.metadata_xml
        if isinstance(body, str):
            body = body.encode("utf-8")
        return self.metadata_status, {"Content-Type": "application/xml"}, body

    def make_metadata_auth(self, clock=None, **overrides):
        config = make_saml_config(
            auth_internal_base_url=self.server.base_url,
            saml_idp_certificate="",
            saml_idp_metadata_url=self.server.base_url + "/metadata",
            jwks_cache_ttl_seconds=10,
            **overrides,
        )
        return BrainIDAuth(config, clock=clock or support.FakeClock(NOW))

    def test_metadata_fetch_and_cache(self):
        clock = support.FakeClock(NOW)
        auth = self.make_metadata_auth(clock=clock)
        for index in (1, 2):
            state = f"meta-relay-{index}"
            req = f"_req-meta-{index}"
            saml_seed_pending(auth, state=state, request_id=req, redirect_after=f"/m{index}", now=NOW)
            _xml, encoded = build_test_saml_response(
                sign_response=True,
                response_id=f"_meta-r{index}",
                assertion_id=f"_meta-a{index}",
                response_kwargs={"in_response_to": req},
                assertion_kwargs={"in_response_to": req},
            )
            result = call_saml(auth, 
                {"SAMLResponse": encoded, "RelayState": state}, now=NOW
            )
            self.assertEqual(result["redirect_after"], f"/m{index}")
        requests = self.server.requests_for("/metadata")
        self.assertEqual(len(requests), 1)
        self.assertEqual(requests[0].headers.get("accept"), "application/xml")

        # After TTL expires metadata is fetched again.
        new_now = NOW + 11
        clock.current = new_now
        state = "meta-relay-3"
        req = "_req-meta-3"
        saml_seed_pending(auth, state=state, request_id=req, redirect_after="/m3", now=new_now)
        _xml, encoded = build_test_saml_response(
            sign_response=True,
            response_id="_meta-r3",
            assertion_id="_meta-a3",
            response_kwargs={"in_response_to": req, "now": new_now},
            assertion_kwargs={"in_response_to": req, "now": new_now},
        )
        result3 = call_saml(auth, 
            {"SAMLResponse": encoded, "RelayState": state}, now=new_now
        )
        self.assertEqual(result3["redirect_after"], "/m3")
        self.assertEqual(len(self.server.requests_for("/metadata")), 2)

    def test_metadata_entity_id_mismatch_missing_cert_invalid_cert(self):
        cases = [
            (
                build_saml_metadata_xml("https://wrong-idp.example.com", saml_cert_b64()),
                InvalidToken,
            ),
            (
                build_saml_metadata_xml(SAML_FIXTURE_ISSUER, "not-base64!!!"),
                InvalidToken,
            ),
            (
                '<?xml version="1.0"?><md:EntityDescriptor '
                'xmlns:md="urn:oasis:names:tc:SAML:2.0:metadata" '
                f'entityID="{SAML_FIXTURE_ISSUER}"><md:IDPSSODescriptor/></md:EntityDescriptor>',
                InvalidToken,
            ),
            ("not-xml-at-all", ServerError),
        ]
        for index, (metadata, expected_error) in enumerate(cases):
            with self.subTest(index=index):
                self.metadata_xml = metadata
                self.metadata_status = 200
                auth = self.make_metadata_auth()
                state = f"meta-bad-{index}"
                saml_seed_pending(auth, state=state, request_id="_req-1", now=NOW)
                _xml, encoded = build_test_saml_response(
                    sign_response=True,
                    response_id=f"_meta-bad-r{index}",
                    assertion_id=f"_meta-bad-a{index}",
                )
                with self.assertRaises(expected_error):
                    call_saml(auth, 
                        {"SAMLResponse": encoded, "RelayState": state}, now=NOW
                    )

    def test_metadata_http_and_network_failures_return_server_error(self):
        self.metadata_status = 500
        self.metadata_xml = "error"
        auth = self.make_metadata_auth()
        saml_seed_pending(auth, state="meta-500", request_id="_req-1", now=NOW)
        _xml, encoded = build_test_saml_response(
            sign_response=True, response_id="_meta-500-r", assertion_id="_meta-500-a"
        )
        with self.assertRaises(ServerError):
            call_saml(auth, 
                {"SAMLResponse": encoded, "RelayState": "meta-500"}, now=NOW
            )

        config = make_saml_config(
            saml_idp_certificate="",
            saml_idp_metadata_url="http://127.0.0.1:1/metadata",
        )
        auth2 = BrainIDAuth(config, clock=support.FakeClock(NOW))
        saml_seed_pending(auth2, state="meta-net", request_id="_req-1", now=NOW)
        _xml2, encoded2 = build_test_saml_response(
            sign_response=True, response_id="_meta-net-r", assertion_id="_meta-net-a"
        )
        with self.assertRaises(ServerError):
            call_saml(auth2, 
                {"SAMLResponse": encoded2, "RelayState": "meta-net"}, now=NOW
            )


if __name__ == "__main__":
    unittest.main()
