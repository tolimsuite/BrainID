import base64
import json
import os
import sys
import unittest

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
    make_logout_token,
)

from oapi_sdk import BrainIDAuth, BrainIDConfig
from oapi_sdk.core.crypto import b64url_encode
from oapi_sdk.core.jwt import encode_jwt_unsigned_parts
from oapi_sdk.core.rsa import parse_rsa_private_key, rsa_sign_pkcs1v15
from oapi_sdk.errors import InvalidRequest, InvalidToken

JWT_BASE_URL = "https://auth.example.com"
JWT_APP_CODE = "demo-app"
JWT_ISSUER = f"{JWT_BASE_URL}/connect/{JWT_APP_CODE}/jwt/sso"


def _apply_overrides(claims: dict, overrides: dict) -> dict:
    for key, value in overrides.items():
        if value is DROP:
            claims.pop(key, None)
        else:
            claims[key] = value
    return claims


def make_jwt_claims(now: float = BASE_NOW, nonce=None, jti="jwt-jti-default", **overrides) -> dict:
    claims = {
        "iss": JWT_ISSUER,
        "aud": JWT_APP_CODE,
        "sub": "user-jwt",
        "iat": now,
        "exp": now + 300,
        "sid": "jwt-sid-1",
    }
    if jti is not DROP:
        claims["jti"] = jti
    if nonce is not None and nonce is not DROP:
        claims["nonce"] = nonce
    return _apply_overrides(claims, overrides)


def begin_jwt_login(auth, redirect_after=None, now: float = BASE_NOW):
    start = auth.start_login(redirect_after, now=now)
    pending = auth.pending_login_store.peek(start["state"], now=now)
    assert pending is not None
    return start["state"], pending


def sign_jwt(header: dict, claims: dict, key) -> str:
    header_b64, payload_b64, signing_input = encode_jwt_unsigned_parts(header, claims)
    signature = rsa_sign_pkcs1v15(key, "sha256", signing_input)
    return f"{header_b64}.{payload_b64}.{b64url_encode(signature)}"


def make_jwt_token(claims: dict = None, header: dict = None, key=None) -> str:
    if claims is None:
        claims = make_jwt_claims()
    if header is None:
        header = {"alg": "RS256", "typ": "JWT"}
    if key is None:
        key = parse_rsa_private_key(support.saml_key_pem())
    return sign_jwt(header, claims, key)


def make_jwt_config(**overrides) -> BrainIDConfig:
    values = {
        "auth_base_url": JWT_BASE_URL,
        "app_code": JWT_APP_CODE,
        "client_id": CLIENT_ID,
        "client_secret": CLIENT_SECRET,
        "redirect_uri": "https://app.example.com/auth/callback",
        "post_logout_redirect_uri": "https://app.example.com/",
        "protocol": "jwt",
        "jwt_public_key": support.saml_cert_pem(),
    }
    values.update(overrides)
    return BrainIDConfig(**values)


def make_form_config(**overrides) -> BrainIDConfig:
    values = {
        "auth_base_url": JWT_BASE_URL,
        "app_code": JWT_APP_CODE,
        "client_id": CLIENT_ID,
        "client_secret": CLIENT_SECRET,
        "redirect_uri": "https://app.example.com/auth/callback",
        "post_logout_redirect_uri": "https://app.example.com/",
        "protocol": "form",
    }
    values.update(overrides)
    return BrainIDConfig(**values)


def _der_length(length: int) -> bytes:
    if length < 0x80:
        return bytes([length])
    encoded = length.to_bytes((length.bit_length() + 7) // 8, "big")
    return bytes([0x80 | len(encoded)]) + encoded


def _der_tlv(tag: int, content: bytes) -> bytes:
    return bytes([tag]) + _der_length(len(content)) + content


def _der_integer(value: bytes) -> bytes:
    stripped = value.lstrip(b"\x00") or b"\x00"
    if stripped[0] & 0x80:
        stripped = b"\x00" + stripped
    return _der_tlv(0x02, stripped)


def public_key_pem_from_jwk(jwk: dict) -> str:
    n = base64.urlsafe_b64decode(jwk["n"] + "=" * (-len(jwk["n"]) % 4))
    e = base64.urlsafe_b64decode(jwk["e"] + "=" * (-len(jwk["e"]) % 4))
    rsa_public = _der_tlv(0x30, _der_integer(n) + _der_integer(e))
    bit_string = _der_tlv(0x03, b"\x00" + rsa_public)
    algorithm = _der_tlv(
        0x30,
        _der_tlv(0x06, bytes.fromhex("2a864886f70d010101"))
        + _der_tlv(0x05, b""),
    )
    spki = _der_tlv(0x30, algorithm + bit_string)
    body = base64.b64encode(spki).decode("ascii")
    lines = [body[i : i + 64] for i in range(0, len(body), 64)]
    return "-----BEGIN PUBLIC KEY-----\n" + "\n".join(lines) + "\n-----END PUBLIC KEY-----"


class JwtProtocolTests(unittest.TestCase):
    def make_auth(self, **overrides):
        return BrainIDAuth(
            make_jwt_config(**overrides), clock=support.FakeClock(BASE_NOW)
        )

    def _token_for(self, auth, *, jti="jti-jwt", redirect_after=None, **overrides):
        state, pending = begin_jwt_login(auth, redirect_after=redirect_after)
        token = make_jwt_token(make_jwt_claims(nonce=pending.nonce, jti=jti, **overrides))
        return state, token

    def test_jwt_callback_success_sid_and_redirect(self):
        auth = self.make_auth()
        state, token = self._token_for(auth, jti="jti-jwt-1")
        result = auth.handle_callback(
            {"id_token": token, "target_url": "/dashboard"},
            now=BASE_NOW,
            login_state_cookie=state,
        )
        session = result["session"]
        self.assertEqual(result["redirect_after"], "/dashboard")
        self.assertEqual(session.subject, "user-jwt")
        self.assertEqual(session.sid, "jwt-sid-1")
        self.assertEqual(session.id_token, token)
        self.assertEqual(session.access_token, "")
        self.assertIsNone(session.refresh_token)
        self.assertEqual(session.claims["sub"], "user-jwt")
        self.assertEqual(session.claims["sid"], "jwt-sid-1")
        self.assertEqual(session.created_at, BASE_NOW)
        self.assertEqual(session.expires_at, BASE_NOW + auth.config.session_ttl_seconds)
        self.assertIsNotNone(auth.session_store.get(session.session_id, now=BASE_NOW))

        check = auth.handle_session_check(
            {"Cookie": f"brainid_session={session.session_id}"}, now=BASE_NOW
        )
        self.assertEqual(check.status, 200)
        self.assertEqual(check.json()["subject"], "user-jwt")
        self.assertEqual(check.json()["sid"], "jwt-sid-1")

    def test_jwt_callback_without_sid_and_invalid_target_url(self):
        auth = self.make_auth()
        state, token = self._token_for(auth, jti="jti-jwt-nosid", sid=DROP)
        result = auth.handle_callback(
            {"id_token": token, "target_url": "https://evil.example.com"},
            now=BASE_NOW,
            login_state_cookie=state,
        )
        self.assertIsNone(result["session"].sid)
        self.assertNotIn("sid", result["session"].claims)
        self.assertEqual(result["redirect_after"], "/")

        state2, token2 = self._token_for(auth, jti="jti-jwt-nosid-2", sid=DROP)
        result2 = auth.handle_callback(
            {"id_token": token2}, now=BASE_NOW, login_state_cookie=state2
        )
        self.assertEqual(result2["redirect_after"], "/")

    def test_jwt_audience_list_and_issuer_trailing_slash(self):
        auth = self.make_auth()
        state, token = self._token_for(
            auth, jti="jti-jwt-aud", aud=["other", JWT_APP_CODE], iss=JWT_ISSUER + "/"
        )
        result = auth.handle_callback(
            {"id_token": token}, now=BASE_NOW, login_state_cookie=state
        )
        self.assertEqual(result["session"].subject, "user-jwt")

    def test_jwt_public_key_formats_pem_public_key_and_jwk(self):
        # PEM PUBLIC KEY derived from KEY1 JWK, signed by KEY1.
        pem = public_key_pem_from_jwk(KEY1.jwk())
        auth = self.make_auth(jwt_public_key=pem)
        state, pending = begin_jwt_login(auth)
        token = make_jwt_token(make_jwt_claims(nonce=pending.nonce, jti="jti-pem"), key=KEY1)
        result = auth.handle_callback(
            {"id_token": token}, now=BASE_NOW, login_state_cookie=state
        )
        self.assertEqual(result["session"].subject, "user-jwt")

        # Certificate PEM already covered; JWK JSON and dict.
        for index, key_value in enumerate((json.dumps(KEY1.jwk()), KEY1.jwk())):
            with self.subTest(key_type=type(key_value).__name__):
                auth2 = self.make_auth(jwt_public_key=key_value)
                state2, pending2 = begin_jwt_login(auth2)
                token2 = make_jwt_token(
                    make_jwt_claims(nonce=pending2.nonce, jti=f"jti-jwk-{index}"),
                    key=KEY1,
                )
                self.assertEqual(
                    auth2.handle_callback(
                        {"id_token": token2},
                        now=BASE_NOW,
                        login_state_cookie=state2,
                    )["session"].subject,
                    "user-jwt",
                )

    def test_jwt_browser_binding_nonce_and_replay(self):
        auth = self.make_auth()
        state, pending = begin_jwt_login(auth)
        token = make_jwt_token(make_jwt_claims(nonce=pending.nonce, jti="jti-bind"))

        # Missing or wrong state cookie is rejected.
        for cookie in (None, "attacker-state"):
            with self.subTest(cookie=cookie):
                fresh_state, fresh_pending = begin_jwt_login(auth)
                fresh_token = make_jwt_token(
                    make_jwt_claims(nonce=fresh_pending.nonce, jti=f"jti-bind-{cookie}")
                )
                with self.assertRaises(InvalidRequest):
                    auth.handle_callback(
                        {"id_token": fresh_token},
                        now=BASE_NOW,
                        login_state_cookie=cookie,
                    )

        # Nonce mismatch is rejected.
        bad_nonce = make_jwt_token(make_jwt_claims(nonce="wrong-nonce", jti="jti-bind-nonce"))
        with self.assertRaises(InvalidToken):
            auth.handle_callback(
                {"id_token": bad_nonce}, now=BASE_NOW, login_state_cookie=state
            )

        # A valid callback consumes the pending state; replay is rejected.
        ok_state, ok_pending = begin_jwt_login(auth)
        ok_token = make_jwt_token(
            make_jwt_claims(nonce=ok_pending.nonce, jti="jti-bind-ok")
        )
        auth.handle_callback(
            {"id_token": ok_token}, now=BASE_NOW, login_state_cookie=ok_state
        )
        with self.assertRaises(InvalidRequest):
            auth.handle_callback(
                {"id_token": ok_token}, now=BASE_NOW, login_state_cookie=ok_state
            )

        # IdP-initiated id_tokens are rejected unless explicitly opted in.
        unsolicited = make_jwt_token(make_jwt_claims(jti="jti-unsolicited"))
        with self.assertRaises(InvalidRequest):
            auth.handle_callback({"id_token": unsolicited}, now=BASE_NOW)

        opt_in = self.make_auth(jwt_allow_unsolicited=True)
        session = opt_in.handle_callback({"id_token": unsolicited}, now=BASE_NOW)["session"]
        self.assertEqual(session.subject, "user-jwt")
        with self.assertRaises(InvalidToken):
            opt_in.handle_callback({"id_token": unsolicited}, now=BASE_NOW)

    def test_jwt_missing_id_token_raises_invalid_request(self):
        auth = self.make_auth()
        for params in ({}, {"id_token": ""}, {"id_token": "   "}, {"id_token": None}):
            with self.subTest(params=params):
                with self.assertRaises(InvalidRequest):
                    auth.handle_callback(params, now=BASE_NOW)

    def test_jwt_invalid_claims_signature_and_algorithm(self):
        auth = self.make_auth()
        invalid_tokens = {
            "wrong_iss": make_jwt_token(make_jwt_claims(iss="https://other/connect/demo-app/jwt/sso")),
            "wrong_aud": make_jwt_token(make_jwt_claims(aud="other")),
            "aud_list_wrong": make_jwt_token(make_jwt_claims(aud=["other"])),
            "missing_sub": make_jwt_token(make_jwt_claims(sub=DROP)),
            "empty_sub": make_jwt_token(make_jwt_claims(sub="  ")),
            "non_string_sub": make_jwt_token(make_jwt_claims(sub=123)),
            "missing_exp": make_jwt_token(make_jwt_claims(exp=DROP)),
            "expired_exp": make_jwt_token(make_jwt_claims(exp=BASE_NOW - 300)),
            "expired_boundary": make_jwt_token(make_jwt_claims(exp=BASE_NOW - 60)),
            "exp_string": make_jwt_token(make_jwt_claims(exp="later")),
            "future_iat": make_jwt_token(make_jwt_claims(iat=BASE_NOW + 61)),
            "iat_string": make_jwt_token(make_jwt_claims(iat="now")),
            "missing_jti": make_jwt_token(make_jwt_claims(jti=DROP)),
            "bad_signature": make_jwt_token(key=KEY2),
            "alg_none": make_jwt_token(header={"alg": "none"}),
            "alg_hs256": make_jwt_token(header={"alg": "HS256"}),
            "alg_rs512": make_jwt_token(header={"alg": "RS512"}),
            "malformed": "not-a-jwt",
            "two_parts": "a.b",
        }
        for name, token in invalid_tokens.items():
            with self.subTest(name=name):
                with self.assertRaises(InvalidToken):
                    auth.handle_callback({"id_token": token}, now=BASE_NOW)

    def test_jwt_iat_within_skew_accepted(self):
        auth = self.make_auth()
        state, token = self._token_for(auth, jti="jti-jwt-skew", iat=BASE_NOW + 60)
        result = auth.handle_callback(
            {"id_token": token}, now=BASE_NOW, login_state_cookie=state
        )
        self.assertEqual(result["session"].subject, "user-jwt")

    def test_jwt_logout_notification_and_non_oidc_local_logout(self):
        server = MockServer()
        try:
            install_jwks_routes(server)
            config = make_jwt_config(
                auth_internal_base_url=server.base_url,
                logout_jwks_uri=server.base_url + "/connect/jwks",
            )
            auth = BrainIDAuth(config, clock=support.FakeClock(BASE_NOW))
            state, token = self._token_for(auth, jti="jti-jwt-logout-1")
            session = auth.handle_callback(
                {"id_token": token}, now=BASE_NOW, login_state_cookie=state
            )["session"]
            cookie = {"Cookie": f"brainid_session={session.session_id}"}
            self.assertEqual(auth.handle_session_check(cookie, now=BASE_NOW).status, 200)

            logout_token = make_logout_token(
                issuer=f"{JWT_BASE_URL}/connect/{JWT_APP_CODE}",
                aud=CLIENT_ID,
                now=BASE_NOW,
                jti="jwt-logout-jti",
                sid=DROP,
                sub="user-jwt",
            )
            response = auth.handle_logout_notification(
                method="POST",
                content_type="application/jwt",
                body=logout_token.encode("utf-8"),
                now=BASE_NOW,
            )
            self.assertEqual(response.status, 200)
            self.assertEqual(response.json(), {"ok": True})
            self.assertEqual(auth.handle_session_check(cookie, now=BASE_NOW).status, 401)
            self.assertTrue(
                auth.revocation_store.is_revoked_subject("user-jwt", now=BASE_NOW)
            )

            # Local logout for a non-OIDC protocol returns plain unified logout URL.
            state2, token2 = self._token_for(auth, jti="jti-jwt-logout-2")
            session2 = auth.handle_callback(
                {"id_token": token2}, now=BASE_NOW, login_state_cookie=state2
            )["session"]
            local = auth.handle_local_logout(
                headers={"Cookie": f"brainid_session={session2.session_id}"},
                now=BASE_NOW,
            )
            self.assertEqual(local.status, 302)
            self.assertEqual(
                local.header("Location"),
                f"{JWT_BASE_URL}/connect/logout",
            )
        finally:
            server.close()


class FormProtocolTests(unittest.TestCase):
    def make_auth(self, **overrides):
        return BrainIDAuth(
            make_form_config(**overrides), clock=support.FakeClock(BASE_NOW)
        )

    def _callback(self, auth, params, **kwargs):
        state = auth.start_login(now=BASE_NOW)["state"]
        kwargs.setdefault("now", BASE_NOW)
        return auth.handle_callback(params, login_state_cookie=state, **kwargs)

    def test_form_callback_success_default_fields_password_excluded(self):
        auth = self.make_auth()
        params = {
            "username": "alice",
            "password": "s3cr3t-password",
            "email": "alice@example.com",
            "extra": "value",
        }
        result = self._callback(auth, params, now=BASE_NOW)
        session = result["session"]
        self.assertEqual(result["redirect_after"], "/")
        self.assertEqual(session.subject, "alice")
        self.assertIsNone(session.sid)
        self.assertEqual(session.id_token, "")
        self.assertEqual(session.access_token, "")
        self.assertIsNone(session.refresh_token)
        self.assertEqual(session.claims["sub"], "alice")
        self.assertEqual(session.claims["username"], "alice")
        self.assertEqual(session.claims["email"], "alice@example.com")
        self.assertEqual(session.claims["extra"], "value")
        self.assertNotIn("password", session.claims)
        serialized = json.dumps(session.to_dict(), ensure_ascii=False)
        self.assertNotIn("s3cr3t-password", serialized)
        self.assertNotIn("password", serialized)

        check = auth.handle_session_check(
            {"Cookie": f"brainid_session={session.session_id}"}, now=BASE_NOW
        )
        self.assertEqual(check.status, 200)
        self.assertEqual(check.json()["subject"], "alice")
        self.assertIsNone(check.json()["sid"])

        local = auth.handle_local_logout(
            headers={"Cookie": f"brainid_session={session.session_id}"}, now=BASE_NOW
        )
        self.assertEqual(local.status, 302)
        self.assertEqual(local.header("Location"), f"{JWT_BASE_URL}/connect/logout")
        self.assertEqual(
            auth.handle_session_check(
                {"Cookie": f"brainid_session={session.session_id}"}, now=BASE_NOW
            ).status,
            401,
        )

    def test_form_custom_fields_and_subject_field(self):
        auth = self.make_auth(
            form_username_field="user_field",
            form_password_field="pass_field",
            form_subject_field="uid_field",
        )
        params = {
            "user_field": "alice",
            "pass_field": "top-secret",
            "uid_field": "user-42",
            "role": "admin",
        }
        result = self._callback(auth, params, now=BASE_NOW)
        session = result["session"]
        self.assertEqual(session.subject, "user-42")
        self.assertEqual(session.claims["sub"], "user-42")
        self.assertEqual(session.claims["username"], "alice")
        self.assertEqual(session.claims["uid_field"], "user-42")
        self.assertEqual(session.claims["role"], "admin")
        self.assertNotIn("pass_field", session.claims)
        self.assertNotIn("top-secret", json.dumps(session.to_dict(), ensure_ascii=False))

        # Empty subject field value falls back to username.
        params2 = {"user_field": "bob", "uid_field": "   ", "pass_field": "pw"}
        result2 = self._callback(auth, params2, now=BASE_NOW)
        self.assertEqual(result2["session"].subject, "bob")
        self.assertEqual(result2["session"].claims["sub"], "bob")

        # Subject field without value falls back to username.
        params3 = {"user_field": "carol"}
        result3 = self._callback(auth, params3, now=BASE_NOW)
        self.assertEqual(result3["session"].subject, "carol")

    def test_form_password_field_cannot_become_subject(self):
        auth = self.make_auth(
            form_username_field="username",
            form_password_field="password",
            form_subject_field="password",
        )
        result = self._callback(auth, 
            {"username": "alice", "password": "hidden-secret"}, now=BASE_NOW
        )
        self.assertEqual(result["session"].subject, "alice")
        self.assertNotIn("password", result["session"].claims)
        self.assertNotIn(
            "hidden-secret",
            json.dumps(result["session"].to_dict(), ensure_ascii=False),
        )

    def test_form_missing_username_raises_invalid_request_without_password(self):
        auth = self.make_auth()
        for params in (
            {},
            {"password": "do-not-leak"},
            {"username": "", "password": "do-not-leak"},
            {"username": "   ", "password": "do-not-leak"},
            {"username": None},
        ):
            with self.subTest(params=params):
                with self.assertRaises(InvalidRequest) as ctx:
                    self._callback(auth, params, now=BASE_NOW)
                self.assertNotIn("do-not-leak", str(ctx.exception))

    def test_form_logout_notification_by_subject(self):
        server = MockServer()
        try:
            install_jwks_routes(server)
            config = make_form_config(
                auth_internal_base_url=server.base_url,
                logout_jwks_uri=server.base_url + "/connect/jwks",
            )
            auth = BrainIDAuth(config, clock=support.FakeClock(BASE_NOW))
            session = self._callback(auth, 
                {"username": "alice", "password": "pw"}, now=BASE_NOW
            )["session"]
            cookie = {"Cookie": f"brainid_session={session.session_id}"}
            self.assertEqual(auth.handle_session_check(cookie, now=BASE_NOW).status, 200)
            logout_token = make_logout_token(
                issuer=f"{JWT_BASE_URL}/connect/{JWT_APP_CODE}",
                aud=CLIENT_ID,
                now=BASE_NOW,
                jti="form-logout-jti",
                sid=DROP,
                sub="alice",
            )
            response = auth.handle_logout_notification(
                method="POST",
                content_type="application/jwt",
                body=logout_token.encode("utf-8"),
                now=BASE_NOW,
            )
            self.assertEqual(response.status, 200)
            self.assertEqual(auth.handle_session_check(cookie, now=BASE_NOW).status, 401)
        finally:
            server.close()


if __name__ == "__main__":
    unittest.main()
