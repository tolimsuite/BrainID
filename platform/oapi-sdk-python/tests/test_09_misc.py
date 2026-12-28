import os
import sys
import threading
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import support
from support import (
    BASE_NOW,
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
    AuthResult,
    BrainIDAuth,
    BrainIDError,
    BrainIDOpenApiClient,
    ConfigError,
    HttpRequest,
    HttpResponse,
    InvalidMessage,
    InvalidRequest,
    InvalidToken,
    JwksCache,
    LogoutKind,
    LogoutMessageResult,
    LogoutOutcome,
    MemoryPendingLoginStore,
    MemoryRevocationStore,
    MemorySessionStore,
    OpenApiError,
    PendingLogin,
    ServerError,
    StorageError,
    TokenExchangeError,
    b64url_decode,
    b64url_encode,
    compute_test_proof,
    parse_cookie_header,
    parse_query_dict,
    rsa_verify_rs256,
    sanitize_redirect_after,
    verify_test_proof,
)


class StoreTests(unittest.TestCase):
    def test_pending_login_store_one_time_and_ttl(self):
        store = MemoryPendingLoginStore()
        pending = PendingLogin("s", "n", "v", "/d", BASE_NOW)
        store.save(pending, 10, now=BASE_NOW)
        self.assertIsNotNone(store.consume("s", now=BASE_NOW + 9))
        self.assertIsNone(store.consume("s", now=BASE_NOW + 9))

        store.save(pending, 10, now=BASE_NOW)
        self.assertIsNone(store.consume("s", now=BASE_NOW + 10))

        # Expired entries are cleaned up when other operations touch the store.
        store.save(PendingLogin("old", "n", "v", "/", BASE_NOW), 1, now=BASE_NOW)
        store.save(PendingLogin("new", "n", "v", "/", BASE_NOW + 5), 10, now=BASE_NOW + 5)
        self.assertIsNone(store.consume("old", now=BASE_NOW + 5))
        self.assertIsNotNone(store.consume("new", now=BASE_NOW + 5))

    def test_session_store_indexes_ttl_and_delete(self):
        store = MemorySessionStore()
        s1 = make_session("s1", subject="u1", sid="sid1", expires_at=BASE_NOW + 100)
        s2 = make_session("s2", subject="u1", sid="sid2", expires_at=BASE_NOW + 100)
        s3 = make_session("s3", subject="u2", sid="sid1", expires_at=BASE_NOW + 100)
        for session in (s1, s2, s3):
            store.save(session, now=BASE_NOW)
        self.assertTrue(store.delete("s2", now=BASE_NOW))
        self.assertFalse(store.delete("s2", now=BASE_NOW))
        self.assertEqual(store.delete_sessions_by_sid("sid1", now=BASE_NOW), 2)
        self.assertIsNone(store.get("s1", now=BASE_NOW))
        store.save(s2, now=BASE_NOW)
        self.assertEqual(store.delete_sessions_by_subject("u1", now=BASE_NOW), 1)
        self.assertEqual(store.delete_sessions_by_subject("", now=BASE_NOW), 0)
        self.assertEqual(store.delete_sessions_by_sid("", now=BASE_NOW), 0)

        # Replacing a session updates indexes cleanly.
        store.save(make_session("s4", subject="u4", sid="sid4", expires_at=BASE_NOW + 100), now=BASE_NOW)
        store.save(make_session("s4", subject="u4", sid="sid4-new", expires_at=BASE_NOW + 100), now=BASE_NOW)
        self.assertEqual(store.delete_sessions_by_sid("sid4", now=BASE_NOW), 0)
        self.assertEqual(store.delete_sessions_by_sid("sid4-new", now=BASE_NOW), 1)

        # Expired sessions are purged on access.
        store.save(make_session("exp", subject="uexp", sid="sexp", expires_at=BASE_NOW + 10), now=BASE_NOW)
        self.assertIsNone(store.get("exp", now=BASE_NOW + 10))
        self.assertEqual(store.delete_sessions_by_subject("uexp", now=BASE_NOW + 10), 0)

    def test_revocation_store_ttl_and_jti_dedupe(self):
        store = MemoryRevocationStore()
        store.mark_revoked_sid("sid1", 10, now=BASE_NOW)
        self.assertTrue(store.is_revoked_sid("sid1", now=BASE_NOW + 9))
        self.assertTrue(store.revoked_sid("sid1", now=BASE_NOW + 9))
        self.assertFalse(store.is_revoked_sid("sid1", now=BASE_NOW + 10))
        self.assertFalse(store.is_revoked_sid("", now=BASE_NOW))

        store.mark_revoked_subject("u1", 10, now=BASE_NOW)
        self.assertTrue(store.is_revoked_subject("u1", now=BASE_NOW + 1))
        self.assertTrue(store.revoked_subject("u1", now=BASE_NOW + 1))
        self.assertFalse(store.is_revoked_subject("u1", now=BASE_NOW + 10))

        self.assertTrue(store.mark_jti_seen("jti1", 10, now=BASE_NOW))
        self.assertFalse(store.mark_jti_seen("jti1", 10, now=BASE_NOW + 5))
        self.assertTrue(store.is_revoked_jti("jti1", now=BASE_NOW + 5))
        self.assertTrue(store.revoked_jti("jti1", now=BASE_NOW + 5))
        # After TTL expiry the same jti can be marked again.
        self.assertTrue(store.mark_jti_seen("jti1", 10, now=BASE_NOW + 10))
        self.assertFalse(store.is_revoked_jti("never", now=BASE_NOW))

    def test_memory_stores_are_thread_safe(self):
        store = MemorySessionStore()
        errors = []

        def writer(index):
            try:
                for i in range(50):
                    store.save(
                        make_session(
                            f"s-{index}-{i}",
                            subject=f"user-{index}",
                            sid=f"sid-{index}",
                            expires_at=BASE_NOW + 1000,
                        ),
                        now=BASE_NOW,
                    )
            except Exception as exc:  # pragma: no cover
                errors.append(exc)

        threads = [threading.Thread(target=writer, args=(idx,)) for idx in range(8)]
        for thread in threads:
            thread.start()
        for thread in threads:
            thread.join()
        self.assertEqual(errors, [])
        self.assertEqual(store.delete_sessions_by_sid("sid-3", now=BASE_NOW), 50)
        self.assertEqual(store.delete_sessions_by_subject("user-4", now=BASE_NOW), 50)

        rev = MemoryRevocationStore()
        results = []
        lock = threading.Lock()

        def marker():
            value = rev.mark_jti_seen("shared-jti", 100, now=BASE_NOW)
            with lock:
                results.append(value)

        threads = [threading.Thread(target=marker) for _ in range(10)]
        for thread in threads:
            thread.start()
        for thread in threads:
            thread.join()
        self.assertEqual(results.count(True), 1)
        self.assertEqual(results.count(False), 9)


class CryptoAndJwksTests(unittest.TestCase):
    def test_base64url_helpers(self):
        data = b"\x00\xffhello"
        encoded = b64url_encode(data)
        self.assertNotIn("=", encoded)
        self.assertEqual(b64url_decode(encoded), data)
        self.assertEqual(b64url_decode(encoded + "=="), data)
        for bad in ("a", "!!!", "ab=c", "a=b"):
            with self.subTest(bad=bad):
                with self.assertRaises(ValueError):
                    b64url_decode(bad)

    def test_rsa_verify_function(self):
        # Sign a token with the test helper and verify via the raw crypto API.
        token = make_logout_token()
        from oapi_sdk.core.jwt import decode_jwt

        _header, _payload, signing_input, signature = decode_jwt(token)
        self.assertTrue(rsa_verify_rs256(KEY1.n, KEY1.e, signing_input, signature))
        self.assertFalse(rsa_verify_rs256(KEY2.n, KEY2.e, signing_input, signature))
        self.assertFalse(rsa_verify_rs256(KEY1.n, KEY1.e, signing_input + b"x", signature))
        self.assertFalse(rsa_verify_rs256(KEY1.n, KEY1.e, signing_input, b"short"))
        self.assertFalse(rsa_verify_rs256(0, KEY1.e, signing_input, signature))

    def test_jwks_cache_ttl_and_refresh(self):
        server = MockServer()
        try:
            server.route(
                "GET",
                "/jwks",
                lambda _req: (200, {}, jwks_document((KEY1, "key1"))),
            )
            clock = support.FakeClock(BASE_NOW)
            cache = JwksCache(timeout_seconds=5, ttl_seconds=10, clock=clock)
            keys = cache.get_keys(server.base_url + "/jwks", now=BASE_NOW)
            self.assertEqual(len(keys), 1)
            self.assertEqual(keys[0].kid, "key1")
            cache.get_keys(server.base_url + "/jwks", now=BASE_NOW + 9)
            self.assertEqual(len(server.requests_for("/jwks")), 1)
            cache.get_keys(server.base_url + "/jwks", now=BASE_NOW + 10)
            self.assertEqual(len(server.requests_for("/jwks")), 2)
            cache.get_keys(server.base_url + "/jwks", force_refresh=True, now=BASE_NOW + 10)
            self.assertEqual(len(server.requests_for("/jwks")), 3)
            cache.clear()
            cache.get_keys(server.base_url + "/jwks", now=BASE_NOW + 10)
            self.assertEqual(len(server.requests_for("/jwks")), 4)

            server.route(
                "GET",
                "/bad",
                lambda _req: (200, {}, b"not-json"),
            )
            with self.assertRaises(ServerError):
                cache.get_keys(server.base_url + "/bad", force_refresh=True)
            with self.assertRaises(ServerError):
                cache.get_keys("not-a-url", force_refresh=True)
        finally:
            server.close()

    def test_proof_and_sanitize_helpers(self):
        proof = compute_test_proof("jti", "secret")
        self.assertEqual(len(proof), 64)
        self.assertTrue(verify_test_proof(proof, "jti", "secret"))
        self.assertFalse(verify_test_proof("0" * 64, "jti", "secret"))
        with self.assertRaises(TypeError):
            compute_test_proof(None, "secret")  # type: ignore[arg-type]
        self.assertEqual(sanitize_redirect_after("/ok"), "/ok")
        self.assertEqual(sanitize_redirect_after("//evil"), "/")
        self.assertEqual(sanitize_redirect_after(123), "/")

    def test_header_cookie_and_query_helpers(self):
        from oapi_sdk import get_header

        headers = {"COOKIE": "a=1; b=2", "Content-Type": "application/json"}
        self.assertEqual(get_header(headers, "cookie"), "a=1; b=2")
        self.assertEqual(get_header([("X-Test", "v")], "x-test"), "v")
        self.assertIsNone(get_header(None, "x"))
        self.assertEqual(parse_cookie_header("a=1; b=\"quoted\"; bad; c=x=y"), {"a": "1", "b": "quoted", "c": "x=y"})
        self.assertEqual(parse_cookie_header(None), {})
        self.assertEqual(
            parse_query_dict("?code=a%2Bb&state=s+t&empty="),
            {"code": "a+b", "state": "s t", "empty": ""},
        )
        self.assertEqual(parse_query_dict({"a": ["1", "2"], "b": None}), {"a": "1", "b": ""})

    def test_error_hierarchy_and_models(self):
        for cls in (
            ConfigError,
            InvalidRequest,
            InvalidToken,
            InvalidMessage,
            TokenExchangeError,
            ServerError,
            OpenApiError,
            StorageError,
        ):
            self.assertTrue(issubclass(cls, BrainIDError))
        err = TokenExchangeError(status_code=400, error="invalid_grant", error_description="desc")
        self.assertIn("400", str(err))
        self.assertIn("invalid_grant", str(err))
        open_err = OpenApiError(status_code=500, code="E", msg="boom", body={"x": 1})
        self.assertIn("500", str(open_err))
        self.assertIn("E", str(open_err))

        response = HttpResponse(400, {"Content-Type": "application/json"}, b'{"x":1}')
        self.assertEqual(response.status_code, 400)
        self.assertEqual(response.content_type, "application/json")
        self.assertEqual(response.header("content-type"), "application/json")
        self.assertEqual(response.text(), '{"x":1}')
        self.assertEqual(response.json(), {"x": 1})

        result = AuthResult(authenticated=True, subject="u", sid="s", session_id="i")
        self.assertTrue(result.is_authenticated)
        self.assertEqual(
            result.to_session_check_dict(),
            {"authenticated": True, "subject": "u", "sid": "s", "session_id": "i"},
        )
        self.assertEqual(AuthResult().to_session_check_dict(), {"authenticated": False})

        outcome = LogoutOutcome(kind=LogoutKind.OK, deleted_sessions=2)
        self.assertTrue(outcome.is_ok)
        msg = LogoutMessageResult(handled=True, outcome=outcome, deleted_sessions=2)
        self.assertEqual(msg.kind, LogoutKind.OK)
        self.assertEqual(msg.to_dict()["deleted_sessions"], 2)
        request = HttpRequest(method="POST", path="/x", body=b"a")
        self.assertEqual(request.method, "POST")

    def test_openapi_module_level_exports(self):
        self.assertIsNotNone(BrainIDOpenApiClient)
        self.assertIsNotNone(BrainIDAuth)
        server = MockServer()
        try:
            install_jwks_routes(server)
            config = make_config(server)
            auth = BrainIDAuth(config, clock=support.FakeClock(BASE_NOW))
            self.assertTrue(auth.handle_session_check({}, method="GET").status == 401)
        finally:
            server.close()


if __name__ == "__main__":
    unittest.main()
