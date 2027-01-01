import base64
import os
import re
import sys
import unittest
import urllib.parse
import xml.dom.minidom as minidom
import zlib

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import support
from support import (
    BASE_NOW,
    CLIENT_ID,
    MockServer,
    make_config,
    make_saml_config,
    make_session,
)

from oapi_sdk import (
    BrainIDAuth,
    BrainIDConfig,
    ProtocolType,
)
from oapi_sdk.core.rsa import (
    parse_certificate_der_from_text,
    parse_rsa_public_key,
    rsa_verify_pkcs1v15,
)
from oapi_sdk.errors import ConfigError

SAML_SP_ENTITY = support.SAML_FIXTURE_SP_ENTITY
SAML_ACS = support.SAML_FIXTURE_ACS


class ProtocolConfigTests(unittest.TestCase):
    def base_kwargs(self, **overrides):
        values = {
            "auth_base_url": "https://auth.example.com",
            "auth_internal_base_url": "http://auth-internal:1990",
            "app_code": "demo-app",
            "client_id": CLIENT_ID,
            "client_secret": "secret-1",
            "redirect_uri": "https://app.example.com/auth/callback",
            "post_logout_redirect_uri": "https://app.example.com/",
        }
        values.update(overrides)
        return values

    def test_protocol_defaults_and_case_insensitive_values(self):
        config = BrainIDConfig(**self.base_kwargs())
        self.assertEqual(config.protocol, ProtocolType.OIDC)
        self.assertEqual(config.protocol, "oidc")
        self.assertEqual(ProtocolType.OIDC.value, "oidc")
        for raw, expected in (
            ("oidc", ProtocolType.OIDC),
            ("SAML", ProtocolType.SAML),
            ("Cas", ProtocolType.CAS),
            (" jwt ", ProtocolType.JWT),
            ("FORM", ProtocolType.FORM),
            (ProtocolType.SAML, ProtocolType.SAML),
        ):
            with self.subTest(raw=raw):
                if expected == ProtocolType.JWT:
                    kwargs = self.base_kwargs(protocol=raw, jwt_public_key=support.saml_cert_pem())
                else:
                    kwargs = self.base_kwargs(protocol=raw)
                self.assertEqual(BrainIDConfig(**kwargs).protocol, expected)
        for bad in ("oauth2", "", "unknown", 123):
            with self.subTest(bad=bad):
                with self.assertRaises(ConfigError):
                    BrainIDConfig(**self.base_kwargs(protocol=bad))

    def test_protocol_specific_defaults(self):
        config = BrainIDConfig(**self.base_kwargs(protocol="saml"))
        self.assertEqual(config.cas_service_url, config.redirect_uri)
        self.assertEqual(config.saml_sp_entity_id, config.redirect_uri)
        self.assertEqual(config.saml_acs_url, config.redirect_uri)
        self.assertEqual(config.saml_idp_entity_id, "https://auth.example.com/connect/demo-app/saml")
        self.assertEqual(
            config.saml_idp_sso_url,
            "https://auth.example.com/connect/demo-app/saml/sso",
        )
        self.assertEqual(
            config.saml_idp_metadata_url,
            "http://auth-internal:1990/connect/demo-app/saml/metadata",
        )
        self.assertEqual(config.saml_idp_certificate, "")
        self.assertEqual(config.saml_sp_private_key, "")
        self.assertEqual(config.saml_sp_encryption_private_key, "")
        self.assertEqual(
            config.saml_name_id_format,
            "urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified",
        )
        self.assertTrue(config.saml_require_signature)
        self.assertEqual(config.jwt_public_key, "")
        self.assertEqual(config.form_username_field, "username")
        self.assertEqual(config.form_password_field, "password")
        self.assertEqual(config.form_subject_field, "")
        self.assertEqual(config.cas_validate_endpoint, "http://auth-internal:1990/connect/demo-app/cas/p3/serviceValidate")
        self.assertEqual(config.jwt_issuer, "https://auth.example.com/connect/demo-app/jwt/sso")
        self.assertEqual(config.unified_login_endpoint, "https://auth.example.com/connect/demo-app/login")

    def test_protocol_specific_overrides_and_validation(self):
        config = BrainIDConfig(
            **self.base_kwargs(
                protocol="cas",
                cas_service_url="https://service.example.com/cas",
                saml_sp_entity_id="https://sp.example.com/entity",
                saml_acs_url="https://sp.example.com/acs",
                saml_idp_entity_id="https://idp.example.com",
                saml_idp_sso_url="https://idp.example.com/sso/",
                saml_idp_metadata_url="https://idp.example.com/metadata/",
                saml_idp_certificate=support.saml_cert_pem(),
                saml_sp_private_key="fake-key-text",
                saml_sp_encryption_private_key="fake-enc-key",
                saml_name_id_format="urn:oasis:names:tc:SAML:2.0:nameid-format:persistent",
                saml_require_signature=False,
                form_username_field="user",
                form_password_field="pass",
                form_subject_field="uid",
            )
        )
        self.assertEqual(config.cas_service_url, "https://service.example.com/cas")
        self.assertEqual(config.saml_sp_entity_id, "https://sp.example.com/entity")
        self.assertEqual(config.saml_acs_url, "https://sp.example.com/acs")
        self.assertEqual(config.saml_idp_entity_id, "https://idp.example.com")
        self.assertEqual(config.saml_idp_sso_url, "https://idp.example.com/sso")
        self.assertEqual(config.saml_idp_metadata_url, "https://idp.example.com/metadata")
        self.assertFalse(config.saml_require_signature)
        self.assertEqual(config.form_username_field, "user")
        self.assertEqual(config.form_password_field, "pass")
        self.assertEqual(config.form_subject_field, "uid")

        for field, value in (
            ("cas_service_url", "not-a-url"),
            ("saml_acs_url", "relative"),
            ("saml_idp_sso_url", "ftp://idp.example.com/sso"),
            ("saml_idp_metadata_url", "not-a-url"),
            ("saml_require_signature", "yes"),
            ("form_username_field", ""),
            ("form_password_field", ""),
        ):
            kwargs = self.base_kwargs(protocol="saml", **{field: value})
            with self.subTest(field=field, value=value):
                with self.assertRaises(ConfigError):
                    BrainIDConfig(**kwargs)

    def test_jwt_public_key_validation(self):
        with self.assertRaises(ConfigError):
            BrainIDConfig(**self.base_kwargs(protocol="jwt"))
        with self.assertRaises(ConfigError):
            BrainIDConfig(**self.base_kwargs(protocol="jwt", jwt_public_key=""))
        with self.assertRaises(ConfigError):
            BrainIDConfig(**self.base_kwargs(protocol="jwt", jwt_public_key="not-a-key"))
        # Valid PEM certificate, PEM public key and JWK JSON/dict accepted.
        for key in (
            support.saml_cert_pem(),
            support.KEY1.jwk(kid="test"),
            __import__("json").dumps(support.KEY1.jwk(kid="test")),
        ):
            with self.subTest(key=str(key)[:30]):
                config = BrainIDConfig(**self.base_kwargs(protocol="jwt", jwt_public_key=key))
                self.assertEqual(config.protocol, ProtocolType.JWT)
                self.assertIsNotNone(parse_rsa_public_key(config.jwt_public_key))


class ProtocolStartLoginTests(unittest.TestCase):
    def test_cas_start_login_url(self):
        config = BrainIDConfig(
            auth_base_url="https://auth.example.com",
            app_code="demo-app",
            client_id=CLIENT_ID,
            client_secret="secret-1",
            redirect_uri=SAML_ACS,
            post_logout_redirect_uri="https://app.example.com/",
            protocol="cas",
        )
        auth = BrainIDAuth(config)
        result = auth.start_login("/ignored")
        parsed = urllib.parse.urlsplit(result["url"])
        self.assertEqual(parsed.scheme + "://" + parsed.netloc + parsed.path, config.cas_login_endpoint)
        params = urllib.parse.parse_qs(parsed.query)
        self.assertEqual(params["service"], [config.redirect_uri])
        self.assertRegex(result["state"], r"^[A-Za-z0-9_-]{20,}$")
        self.assertNotIn("redirect_after", params)

        config2 = BrainIDConfig(
            auth_base_url="https://auth.example.com",
            app_code="demo-app",
            client_id=CLIENT_ID,
            client_secret="secret-1",
            redirect_uri=SAML_ACS,
            post_logout_redirect_uri="https://app.example.com/",
            protocol="cas",
            cas_service_url="https://service.example.com/cas/callback?a=1",
        )
        result2 = BrainIDAuth(config2).start_login()
        params2 = urllib.parse.parse_qs(urllib.parse.urlsplit(result2["url"]).query)
        self.assertEqual(params2["service"], ["https://service.example.com/cas/callback?a=1"])

    def test_jwt_start_login_target_url(self):
        config = BrainIDConfig(
            auth_base_url="https://auth.example.com",
            app_code="demo-app",
            client_id=CLIENT_ID,
            client_secret="secret-1",
            redirect_uri=SAML_ACS,
            post_logout_redirect_uri="https://app.example.com/",
            protocol="jwt",
            jwt_public_key=support.saml_cert_pem(),
        )
        auth = BrainIDAuth(config)
        result = auth.start_login("/dash?x=1")
        parsed = urllib.parse.urlsplit(result["url"])
        self.assertEqual(
            parsed.scheme + "://" + parsed.netloc + parsed.path,
            "https://auth.example.com/connect/demo-app/login",
        )
        params = urllib.parse.parse_qs(parsed.query)
        self.assertEqual(params["target_url"], ["/dash?x=1"])
        self.assertTrue(params["nonce"][0])
        self.assertRegex(result["state"], r"^[A-Za-z0-9_-]{20,}$")

        for raw in (None, "", "https://evil.example.com", "//evil.example.com", "relative"):
            with self.subTest(raw=raw):
                plain = auth.start_login(raw)
                parsed2 = urllib.parse.urlsplit(plain["url"])
                self.assertEqual(parsed2.path, "/connect/demo-app/login")
                query2 = urllib.parse.parse_qs(parsed2.query)
                self.assertNotIn("target_url", query2)
                self.assertTrue(query2["nonce"][0])

    def test_form_start_login_url(self):
        config = BrainIDConfig(
            auth_base_url="https://auth.example.com",
            app_code="demo-app",
            client_id=CLIENT_ID,
            client_secret="secret-1",
            redirect_uri=SAML_ACS,
            post_logout_redirect_uri="https://app.example.com/",
            protocol="form",
        )
        auth = BrainIDAuth(config)
        for redirect in (None, "/dash", "https://evil.example.com"):
            with self.subTest(redirect=redirect):
                result = auth.start_login(redirect)
                self.assertEqual(
                    result["url"], "https://auth.example.com/connect/demo-app/login"
                )
                self.assertRegex(result["state"], r"^[A-Za-z0-9_-]{20,}$")

    def test_saml_start_login_authn_request_xml_deflate_and_signature(self):
        config = make_saml_config(
            saml_sp_private_key=support.saml_key_pem(),
            saml_idp_sso_url="https://auth.example.com/connect/demo-app/saml/sso",
            auth_internal_base_url="https://auth.example.com",
        )
        clock = support.FakeClock(BASE_NOW)
        auth = BrainIDAuth(config, clock=clock)
        result = auth.start_login("/dash?x=1", now=BASE_NOW)
        parsed = urllib.parse.urlsplit(result["url"])
        self.assertEqual(
            parsed.scheme + "://" + parsed.netloc + parsed.path,
            "https://auth.example.com/connect/demo-app/login",
        )
        raw_query = parsed.query
        params = urllib.parse.parse_qs(raw_query)
        self.assertEqual(params["RelayState"], [result["state"]])
        self.assertIn("SAMLRequest", params)
        self.assertIn("SigAlg", params)
        self.assertIn("Signature", params)
        self.assertEqual(
            params["SigAlg"], ["http://www.w3.org/2001/04/xmldsig-more#rsa-sha256"]
        )

        # SAMLRequest is raw DEFLATE -> standard base64 -> URL encoded.
        compressed = base64.b64decode(params["SAMLRequest"][0])
        xml_bytes = zlib.decompress(compressed, -15)
        request_xml = xml_bytes.decode("utf-8")
        document = minidom.parseString(request_xml.encode("utf-8"))
        root = document.documentElement
        self.assertEqual(root.localName, "AuthnRequest")
        self.assertEqual(root.namespaceURI, "urn:oasis:names:tc:SAML:2.0:protocol")
        self.assertTrue(root.getAttribute("ID").startswith("_"))
        self.assertEqual(root.getAttribute("Version"), "2.0")
        self.assertRegex(
            root.getAttribute("IssueInstant"), r"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?Z$"
        )
        self.assertEqual(
            root.getAttribute("Destination"),
            "https://auth.example.com/connect/demo-app/saml/sso",
        )
        self.assertEqual(
            root.getAttribute("ProtocolBinding"),
            "urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect",
        )
        self.assertEqual(root.getAttribute("AssertionConsumerServiceURL"), SAML_ACS)
        issuer_nodes = root.getElementsByTagNameNS(
            "urn:oasis:names:tc:SAML:2.0:assertion", "Issuer"
        )
        self.assertEqual(len(issuer_nodes), 1)
        self.assertEqual(issuer_nodes[0].firstChild.data, SAML_SP_ENTITY)
        policy_nodes = root.getElementsByTagNameNS(
            "urn:oasis:names:tc:SAML:2.0:protocol", "NameIDPolicy"
        )
        self.assertEqual(len(policy_nodes), 1)
        self.assertEqual(
            policy_nodes[0].getAttribute("Format"),
            "urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified",
        )
        self.assertEqual(policy_nodes[0].getAttribute("AllowCreate"), "true")

        # Pending login stored request id and redirect_after.
        pending = auth.pending_login_store.consume(result["state"], now=BASE_NOW)
        self.assertIsNotNone(pending)
        self.assertEqual(pending.request_id, root.getAttribute("ID"))
        self.assertEqual(pending.redirect_after, "/dash?x=1")

        # Verify Redirect binding signature over exact ASCII query excluding Signature.
        signed_content = raw_query.rsplit("&Signature=", 1)[0]
        signature = base64.b64decode(params["Signature"][0])
        cert_der, public_key = parse_certificate_der_from_text(support.saml_cert_pem())
        self.assertTrue(
            rsa_verify_pkcs1v15(
                public_key, "sha256", signed_content.encode("ascii"), signature
            )
        )
        tampered = signed_content.replace("RelayState=" + result["state"], "RelayState=evil")
        self.assertFalse(
            rsa_verify_pkcs1v15(
                public_key, "sha256", tampered.encode("ascii"), signature
            )
        )

    def test_saml_start_login_without_sp_key_has_no_signature(self):
        config = make_saml_config()
        auth = BrainIDAuth(config, clock=support.FakeClock(BASE_NOW))
        result = auth.start_login(None, now=BASE_NOW)
        params = urllib.parse.parse_qs(urllib.parse.urlsplit(result["url"]).query)
        self.assertNotIn("SigAlg", params)
        self.assertNotIn("Signature", params)
        self.assertEqual(params["RelayState"], [result["state"]])
        pending = auth.pending_login_store.consume(result["state"], now=BASE_NOW)
        self.assertIsNotNone(pending)
        self.assertEqual(pending.redirect_after, "/")

    def test_saml_start_login_invalid_sp_key_raises_config_error(self):
        config = make_saml_config(saml_sp_private_key="not-a-private-key")
        auth = BrainIDAuth(config, clock=support.FakeClock(BASE_NOW))
        with self.assertRaises(ConfigError):
            auth.start_login(now=BASE_NOW)


class NonOidcLocalLogoutTests(unittest.TestCase):
    def test_non_oidc_local_logout_redirects_to_plain_unified_logout(self):
        for protocol in ("cas", "saml", "jwt", "form"):
            with self.subTest(protocol=protocol):
                if protocol == "saml":
                    config = make_saml_config()
                elif protocol == "jwt":
                    config = BrainIDConfig(
                        auth_base_url="https://auth.example.com",
                        app_code="demo-app",
                        client_id=CLIENT_ID,
                        client_secret="secret-1",
                        redirect_uri=SAML_ACS,
                        post_logout_redirect_uri="https://app.example.com/",
                        protocol="jwt",
                        jwt_public_key=support.saml_cert_pem(),
                    )
                else:
                    config = BrainIDConfig(
                        auth_base_url="https://auth.example.com",
                        app_code="demo-app",
                        client_id=CLIENT_ID,
                        client_secret="secret-1",
                        redirect_uri=SAML_ACS,
                        post_logout_redirect_uri="https://app.example.com/",
                        protocol=protocol,
                    )
                auth = BrainIDAuth(config, clock=support.FakeClock(BASE_NOW))
                auth.session_store.save(
                    make_session(
                        "s1",
                        subject="user-1",
                        sid="sid-1",
                        id_token="non-empty-id-token",
                        expires_at=BASE_NOW + 1000,
                    ),
                    now=BASE_NOW,
                )
                self.assertEqual(
                    auth.logout_redirect_url("non-empty-id-token"),
                    "https://auth.example.com/connect/logout",
                )
                response = auth.handle_local_logout(
                    headers={"Cookie": "brainid_session=s1"}, now=BASE_NOW
                )
                self.assertEqual(response.status, 302)
                self.assertEqual(
                    response.header("Location"),
                    "https://auth.example.com/connect/logout",
                )
                self.assertIsNone(auth.session_store.get("s1", now=BASE_NOW))
                self.assertTrue(
                    auth.revocation_store.is_revoked_sid("sid-1", now=BASE_NOW)
                )
                self.assertTrue(
                    auth.revocation_store.is_revoked_subject("user-1", now=BASE_NOW)
                )


if __name__ == "__main__":
    unittest.main()
