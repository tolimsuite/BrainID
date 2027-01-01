"""Shared test support: embedded RSA test keys, pure-Python RS256 signing, mock HTTP server."""

from __future__ import annotations

import asyncio
import base64
import hashlib
import io
import json
import os
import sys
import threading
import traceback
import urllib.error
import urllib.parse
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

TESTS_DIR = os.path.dirname(os.path.abspath(__file__))
PROJECT_DIR = os.path.dirname(TESTS_DIR)
SRC_DIR = os.path.join(PROJECT_DIR, "src")
if SRC_DIR not in sys.path:
    sys.path.insert(0, SRC_DIR)

from oapi_sdk import BrainIDAuth, BrainIDConfig  # noqa: E402
from oapi_sdk.core.crypto import b64url_decode, b64url_encode  # noqa: E402
from oapi_sdk.models import HttpResponse, PendingLogin, Session  # noqa: E402
from oapi_sdk.store import MemoryPendingLoginStore  # noqa: E402

# Fixed 2048-bit RSA test keypairs (n, e, d base64url no padding).
KEY1_N = (
    "nEFV0n81d_4F056RLv9xgMQNFghdA6jx_2h0duslSdEkRePvXEFHNGu6RpFq7Nr7zslVBnJJJ_"
    "K24peVJPLfJ1_p7m5Ghr0XuAHzwvDDXux6ceRA8O7xm8Ymu_mPAJlOgfSgVHS_wcCg82JorniQ7"
    "UwKnuU5P7YNmiKvUkO10spDAUtf4GM7-0CNuopbgpW6O3CTQXtkWuidPUsVUnFKs6355hT2nDXa"
    "wrx2F-NIJ9Xm2xsc-wKksZDH2Nsn__MZwDKeOuR2UR4ax63gVmQSZmEOnJaSlvJ0aQPjl2WPaUP"
    "t0OrI1KirF0-WjaqHuDgKFgs80BXWhCpFfS5ZO9JKzw"
)
KEY1_E = "AQAB"
KEY1_D = (
    "QAwr0HdiBEg0PTS-z-PWs3Ao6QIOlkR2xTkcm-3wv9whISC36Tm8pQkPNoO-r01nb7Bo0Jah0-"
    "UR_7kgYh_HRo1zBs9eyzXQ9hSexSYI_uyxl-N2lwtqL26-S8iUTCuK2Yva-CNOwm1hy8FnpTQ4O3"
    "wy0kSk_a9yzd4vvOmSKs8nJ09lt2kAfhfwYscfotX2Y0qAwDVOXv6JV4ycF4QR8x0n_9q9h_0gB-O"
    "Kgg8RbnE_bw5qAVVaALhu3VLJl5GDyoYw1jrN5H7TvJ0HWOBePscUySwH5-K3lBMrFLYhhXDcsiI"
    "1pYtQ2DIFLk-EReDvL1Eee1bYM0_BPIw4UCXQAQ"
)
KEY2_N = (
    "z-aFSK398FFeGlYaUWeHFhReGA5APNgxoWraNr9G6WtV-3zqS3jqvDwqlWVeaRSR1mqJbyrxMES5"
    "B3op-CUOITEFPaU7m2ws6Jp48k1EBp6xWrGHVqVWONmIdr78BKYFwjNv55gZvkabNCtBPavujFARP"
    "D44yqPK2nr8_W-hBbnFZ8Feg4cDIXSi_r-p_7AWQMuG1GgFHxmYQRyJeC7mv60SkyIV5TR30vih1"
    "CYEbTLMjbccJqIxWU4KwN8lLFA_BO410fqIAE8lLNU-ksAMkhq1wJ1BfI8wvZItSdbjNRplAtPmIR"
    "YX1n089oV9CwudYfMAGD3kU-Wu_9Dzqt2hlQ"
)
KEY2_E = "AQAB"
KEY2_D = (
    "enCUDJLUHGV_W1lcVJb5Ouqx4874zByzVhJ9A4MxOyVI1TzjK6HB9SwmFChIKvC_Vx0VZdBPjZLbu"
    "eibsRX5tViOcpjOeyGBbVgUZPdWWeO6JeSqBUCIgCC1OuINwJsahx4OCMJOXv5sR5Q17yFD84TwMZ"
    "-fiNBgFr4aIxRMK_cF225W7UHMkFMd1Ho9ft7QBLoZCp7aUaSTC9TtdEz6Efu7S2XjopLe9BVzBT"
    "JyQpoqPolbfmQrt_SKdpx35GxJcTvV8ej74Y9g15maTwCnpvcInP5vQ9J6lezwUn9_SsAMYHgXWa"
    "JdnmdW-dk1_rRzUkeCuR8__8aHoW_DfWNxYQ"
)

_SHA256_PREFIX = bytes.fromhex("3031300d060960864801650304020105000420")


class _Drop:
    def __repr__(self) -> str:
        return "DROP"


DROP = _Drop()


class TestKey:
    def __init__(self, name: str, n_b64: str, e_b64: str, d_b64: str) -> None:
        self.name = name
        self.n_b64 = n_b64
        self.e_b64 = e_b64
        self.d_b64 = d_b64
        self.n = int.from_bytes(b64url_decode(n_b64), "big")
        self.e = int.from_bytes(b64url_decode(e_b64), "big")
        self.d = int.from_bytes(b64url_decode(d_b64), "big")

    def jwk(self, kid: str = None, **extra) -> dict:
        data = {
            "kty": "RSA",
            "use": "sig",
            "alg": "RS256",
            "kid": kid if kid is not None else self.name,
            "n": self.n_b64,
            "e": self.e_b64,
        }
        data.update(extra)
        return data

    def sign(self, header: dict, payload: dict) -> str:
        header_b64 = b64url_encode(
            json.dumps(header, separators=(",", ":"), ensure_ascii=False).encode("utf-8")
        )
        payload_b64 = b64url_encode(
            json.dumps(payload, separators=(",", ":"), ensure_ascii=False).encode("utf-8")
        )
        signing_input = f"{header_b64}.{payload_b64}".encode("ascii")
        digest_info = _SHA256_PREFIX + hashlib.sha256(signing_input).digest()
        key_size = (self.n.bit_length() + 7) // 8
        padding_len = key_size - len(digest_info) - 3
        encoded = b"\x00\x01" + b"\xff" * padding_len + b"\x00" + digest_info
        signature_int = pow(int.from_bytes(encoded, "big"), self.d, self.n)
        signature = signature_int.to_bytes(key_size, "big")
        return f"{header_b64}.{payload_b64}.{b64url_encode(signature)}"


KEY1 = TestKey("key1", KEY1_N, KEY1_E, KEY1_D)
KEY2 = TestKey("key2", KEY2_N, KEY2_E, KEY2_D)

CLIENT_ID = "client-1"
CLIENT_SECRET = "secret-1"
APP_CODE = "app"
APP_ISSUER = f"http://auth.test/connect/{APP_CODE}"
BACKCHANNEL_EVENT = "http://schemas.openid.net/event/backchannel-logout"

BASE_NOW = 1_700_000_000


def _apply_overrides(base: dict, overrides: dict) -> dict:
    for key, value in overrides.items():
        if value is DROP:
            base.pop(key, None)
        else:
            base[key] = value
    return base


def _make_header(alg: str = "RS256", typ=None, kid: str = "key1", extra=None) -> dict:
    header = {"alg": alg}
    if typ is not None:
        header["typ"] = typ
    if kid is not DROP and kid is not None:
        header["kid"] = kid
    if extra:
        header.update(extra)
    return header


def make_logout_token(
    key: TestKey = KEY1,
    *,
    kid="key1",
    alg: str = "RS256",
    typ: str = "logout+jwt",
    now: int = BASE_NOW,
    issuer: str = None,
    aud=None,
    header_extra=None,
    **claim_overrides,
) -> str:
    claims = {
        "iss": issuer if issuer is not None else APP_ISSUER,
        "aud": CLIENT_ID if aud is None else aud,
        "iat": now,
        "exp": now + 300,
        "jti": "logout-jti-1",
        "events": {BACKCHANNEL_EVENT: {}},
        "sub": "user-1",
        "sid": "sid-1",
    }
    _apply_overrides(claims, claim_overrides)
    header = _make_header(alg=alg, typ=typ, kid=kid, extra=header_extra)
    return key.sign(header, claims)


def make_id_token(
    key: TestKey = KEY1,
    *,
    kid="key1",
    alg: str = "RS256",
    now: int = BASE_NOW,
    issuer: str = None,
    aud=None,
    header_extra=None,
    **claim_overrides,
) -> str:
    claims = {
        "iss": issuer if issuer is not None else APP_ISSUER,
        "aud": CLIENT_ID if aud is None else aud,
        "sub": "user-1",
        "sid": "sid-1",
        "iat": now,
        "exp": now + 300,
        "nonce": "nonce-1",
    }
    _apply_overrides(claims, claim_overrides)
    header = _make_header(alg=alg, typ="JWT", kid=kid, extra=header_extra)
    return key.sign(header, claims)


def make_access_token(
    key: TestKey = KEY1,
    *,
    kid="key1",
    alg: str = "RS256",
    now: int = BASE_NOW,
    issuer: str = None,
    aud=None,
    header_extra=None,
    **claim_overrides,
) -> str:
    claims = {
        "iss": issuer if issuer is not None else APP_ISSUER,
        "aud": CLIENT_ID if aud is None else aud,
        "sub": "user-1",
        "sid": "sid-1",
        "jti": "access-jti-1",
        "iat": now,
        "exp": now + 300,
    }
    _apply_overrides(claims, claim_overrides)
    header = _make_header(alg=alg, typ="JWT", kid=kid, extra=header_extra)
    return key.sign(header, claims)


def jwks_document(*keys) -> dict:
    entries = []
    for item in keys:
        if isinstance(item, tuple):
            key, kid = item
        else:
            key, kid = item, "key1" if item is KEY1 else "key2"
        entries.append(key.jwk(kid=kid))
    return {"keys": entries}


class SimpleResponse:
    def __init__(self, status: int, headers: dict, body: bytes) -> None:
        self.status = status
        self.status_code = status
        self.headers = {str(k).lower(): str(v) for k, v in headers.items()}
        self.body = body

    def header(self, name: str, default=None):
        return self.headers.get(name.lower(), default)

    def json(self):
        return json.loads(self.body.decode("utf-8"))

    @property
    def text(self) -> str:
        return self.body.decode("utf-8")


class _MockRequest:
    def __init__(self, method: str, path: str, query: str, headers: dict, body: bytes) -> None:
        self.method = method
        self.path = path
        self.query = query
        self.query_params = urllib.parse.parse_qs(query, keep_blank_values=True)
        self.headers = headers
        self.body = body

    def json(self):
        return json.loads(self.body.decode("utf-8"))

    def form(self) -> dict:
        parsed = urllib.parse.parse_qs(self.body.decode("utf-8"), keep_blank_values=True)
        return {k: v[0] for k, v in parsed.items()}

    def header(self, name: str, default=None):
        return self.headers.get(name.lower(), default)


class MockServer:
    """Threaded local mock HTTP server recording every request."""

    def __init__(self) -> None:
        self.lock = threading.RLock()
        self.requests = []
        self.routes = {}
        self.sequences = {}
        self._server = None
        self._thread = None
        self._start()

    def _start(self) -> None:
        outer = self

        class Handler(BaseHTTPRequestHandler):
            protocol_version = "HTTP/1.1"

            def log_message(self, format, *args):  # noqa: A002
                return None

            def _dispatch(self) -> None:
                length_header = self.headers.get("Content-Length")
                try:
                    length = int(length_header) if length_header else 0
                except ValueError:
                    length = 0
                body = self.rfile.read(length) if length > 0 else b""
                parsed = urllib.parse.urlsplit(self.path)
                headers = {k.lower(): v for k, v in self.headers.items()}
                req = _MockRequest(self.command, parsed.path, parsed.query, headers, body)
                with outer.lock:
                    outer.requests.append(req)
                    key = (self.command.upper(), parsed.path)
                    route = outer.routes.get(key)
                    if route is None:
                        route = outer.routes.get(("*", parsed.path))
                    sequence = outer.sequences.get(key)
                    if sequence:
                        route = sequence.pop(0) if len(sequence) > 1 else sequence[0]
                status = 404
                response_headers = {"Content-Type": "application/json"}
                response_body = b'{"error":"not_found"}'
                if route is not None:
                    try:
                        if callable(route):
                            result = route(req)
                        else:
                            result = route
                        if isinstance(result, tuple) and len(result) == 3:
                            status, response_headers, response_body = result
                        elif isinstance(result, SimpleResponse):
                            status = result.status
                            response_headers = result.headers
                            response_body = result.body
                        elif isinstance(result, HttpResponse):
                            status = result.status
                            response_headers = result.headers
                            response_body = result.body
                        else:
                            status, response_headers, response_body = 200, {}, result
                    except Exception:
                        status = 500
                        response_headers = {"Content-Type": "text/plain"}
                        response_body = traceback.format_exc().encode("utf-8")
                if isinstance(response_body, (dict, list)):
                    response_body = json.dumps(
                        response_body, ensure_ascii=False, separators=(",", ":")
                    ).encode("utf-8")
                    response_headers = {"Content-Type": "application/json", **response_headers}
                elif isinstance(response_body, str):
                    response_body = response_body.encode("utf-8")
                elif response_body is None:
                    response_body = b""
                self.send_response(status)
                for header_name, header_value in (response_headers or {}).items():
                    self.send_header(header_name, str(header_value))
                if not any(
                    str(k).lower() == "content-length"
                    for k in (response_headers or {}).keys()
                ):
                    self.send_header("Content-Length", str(len(response_body)))
                self.end_headers()
                if self.command != "HEAD" and response_body:
                    self.wfile.write(response_body)

            do_GET = _dispatch
            do_POST = _dispatch
            do_PUT = _dispatch
            do_DELETE = _dispatch
            do_PATCH = _dispatch
            do_HEAD = _dispatch
            do_OPTIONS = _dispatch

        self._server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        self._server.daemon_threads = True
        self._thread = threading.Thread(
            target=self._server.serve_forever,
            kwargs={"poll_interval": 0.05},
            daemon=True,
        )
        self._thread.start()

    @property
    def base_url(self) -> str:
        host, port = self._server.server_address
        return f"http://{host}:{port}"

    def route(self, method: str, path: str, handler) -> None:
        with self.lock:
            self.routes[(method.upper(), path)] = handler

    def route_sequence(self, method: str, path: str, handlers) -> None:
        with self.lock:
            self.sequences[(method.upper(), path)] = list(handlers)

    def clear_requests(self) -> None:
        with self.lock:
            self.requests.clear()

    def requests_for(self, path: str):
        with self.lock:
            return [r for r in self.requests if r.path == path]

    def close(self) -> None:
        if self._server is not None:
            self._server.shutdown()
            self._server.server_close()
        if self._thread is not None:
            self._thread.join(timeout=5)

    def __enter__(self) -> "MockServer":
        return self

    def __exit__(self, exc_type, exc, tb) -> None:
        self.close()


def make_config(server: MockServer, **overrides) -> BrainIDConfig:
    values = {
        "auth_base_url": "http://auth.test",
        "auth_internal_base_url": server.base_url,
        "openapi_base_url": server.base_url + "/apis/brainid.tolim.cn/v1",
        "app_code": APP_CODE,
        "client_id": CLIENT_ID,
        "client_secret": CLIENT_SECRET,
        "redirect_uri": "http://localhost:8080/auth/callback",
        "post_logout_redirect_uri": "http://localhost:8080/after-logout",
        "session_ttl_seconds": 1800,
    }
    values.update(overrides)
    return BrainIDConfig(**values)


def install_jwks_routes(
    server: MockServer,
    app_code: str = APP_CODE,
    app_keys=(KEY1,),
    logout_keys=(KEY1,),
) -> None:
    def build(keys):
        def handler(_req):
            return 200, {"Content-Type": "application/json"}, jwks_document(*keys)

        return handler

    server.route("GET", f"/connect/{app_code}/jwks", build(app_keys))
    server.route("GET", "/connect/jwks", build(logout_keys))


def token_response(
    id_token: str,
    *,
    access_token: str = "access-1",
    refresh_token: str = "refresh-1",
    expires_in: int = 3600,
    extra=None,
) -> dict:
    result = {
        "id_token": id_token,
        "access_token": access_token,
        "refresh_token": refresh_token,
        "expires_in": expires_in,
        "token_type": "Bearer",
    }
    if extra:
        result.update(extra)
    return result


class FakeClock:
    def __init__(self, current: float = BASE_NOW) -> None:
        self.current = current

    def __call__(self) -> float:
        return self.current

    def advance(self, seconds: float) -> float:
        self.current += seconds
        return self.current


class PeekPendingStore(MemoryPendingLoginStore):
    """Memory pending store remembering saved pending logins for test inspection."""

    def __init__(self) -> None:
        super().__init__()
        self.saved = {}

    def save(self, pending, ttl_seconds, now=None) -> None:
        self.saved[pending.state] = pending
        super().save(pending, ttl_seconds, now=now)


def make_session(
    session_id: str = "session-1",
    *,
    subject: str = "user-1",
    sid: str = "sid-1",
    id_token: str = "id-token-1",
    access_token: str = "access-1",
    expires_at: float = BASE_NOW + 1800,
    created_at: float = BASE_NOW,
    claims: dict = None,
) -> Session:
    return Session(
        session_id=session_id,
        subject=subject,
        sid=sid,
        id_token=id_token,
        access_token=access_token,
        refresh_token=None,
        claims=claims or {"sub": subject, "sid": sid},
        created_at=created_at,
        last_accessed_at=created_at,
        expires_at=expires_at,
    )


def call_wsgi(
    app,
    *,
    method: str = "GET",
    path: str = "/",
    query: str = "",
    headers: dict = None,
    body: bytes = b"",
) -> SimpleResponse:
    environ = {
        "REQUEST_METHOD": method.upper(),
        "PATH_INFO": path,
        "QUERY_STRING": query,
        "wsgi.input": io.BytesIO(body),
        "CONTENT_LENGTH": str(len(body)) if body else "",
        "wsgi.errors": io.StringIO(),
        "wsgi.version": (1, 0),
        "wsgi.run_once": False,
        "wsgi.multithread": True,
        "wsgi.multiprocess": False,
        "wsgi.url_scheme": "http",
        "SERVER_NAME": "localhost",
        "SERVER_PORT": "8080",
    }
    for key, value in (headers or {}).items():
        lower = key.lower()
        if lower == "content-type":
            environ["CONTENT_TYPE"] = value
        elif lower == "content-length":
            environ["CONTENT_LENGTH"] = value
        else:
            environ["HTTP_" + key.upper().replace("-", "_")] = value
    captured = {}

    def start_response(status, response_headers, exc_info=None):
        captured["status"] = status
        captured["headers"] = response_headers

    result = app(environ, start_response)
    response_body = b"".join(result)
    if hasattr(result, "close"):
        result.close()
    status_code = int(captured["status"].split(" ", 1)[0])
    header_dict = {}
    for key, value in captured["headers"]:
        lower = key.lower()
        if lower == "set-cookie" and lower in header_dict:
            continue
        header_dict[lower] = value
    response = SimpleResponse(status_code, header_dict, response_body)
    response.environ = environ
    return response


def asgi_request(
    app,
    *,
    method: str = "GET",
    path: str = "/",
    query: str = "",
    headers: dict = None,
    body: bytes = b"",
    scope_extra: dict = None,
):
    async def run():
        raw_headers = []
        for key, value in (headers or {}).items():
            raw_headers.append((key.lower().encode("latin-1"), value.encode("latin-1")))
        scope = {
            "type": "http",
            "asgi": {"version": "3.0"},
            "http_version": "1.1",
            "method": method.upper(),
            "scheme": "http",
            "path": path,
            "raw_path": path.encode("ascii"),
            "query_string": query.encode("latin-1"),
            "headers": raw_headers,
            "server": ("localhost", 8080),
            "client": ("127.0.0.1", 12345),
            "root_path": "",
        }
        if scope_extra:
            scope.update(scope_extra)
        messages = [{"type": "http.request", "body": body, "more_body": False}]
        sent = []

        async def receive():
            if messages:
                return messages.pop(0)
            return {"type": "http.disconnect"}

        async def send(message):
            sent.append(message)

        await app(scope, receive, send)
        response_messages = [m for m in sent if m.get("type", "").startswith("http.response")]
        if not response_messages:
            return scope, None
        header_dict = {}
        status_code = 200
        payload = b""
        for message in response_messages:
            if message["type"] == "http.response.start":
                status_code = message["status"]
                for key, value in message.get("headers", []):
                    k = key.decode("latin-1") if isinstance(key, bytes) else str(key)
                    v = value.decode("latin-1") if isinstance(value, bytes) else str(value)
                    lower = k.lower()
                    if lower == "set-cookie" and lower in header_dict:
                        continue
                    header_dict[lower] = v
            elif message["type"] == "http.response.body":
                payload += message.get("body", b"") or b""
        response = SimpleResponse(status_code, header_dict, payload)
        response.scope = scope
        return scope, response

    return asyncio.run(run())


def http_request_without_redirects(url: str, method: str = "GET", headers: dict = None, body: bytes = None):
    """Perform an HTTP request and return status/headers/body without following redirects."""
    opener = urllib.request.build_opener(_NoRedirectHandler)
    request = urllib.request.Request(url, data=body, headers=headers or {}, method=method)
    try:
        with opener.open(request, timeout=5) as response:
            return SimpleResponse(
                response.status,
                _first_headers(response.headers),
                response.read(),
            )
    except urllib.error.HTTPError as exc:
        return SimpleResponse(exc.code, _first_headers(exc.headers), exc.read())


def _first_headers(message) -> dict:
    result = {}
    for key, value in message.items():
        lower = key.lower()
        if lower == "set-cookie" and lower in result:
            continue
        result[lower] = value
    return result


class _NoRedirectHandler(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def parse_query_values(url: str) -> dict:
    parsed = urllib.parse.urlsplit(url)
    values = urllib.parse.parse_qs(parsed.query, keep_blank_values=True)
    return {k: v[0] for k, v in values.items()}


# ---------------------------------------------------------------------------
# Shared BrainID SAML conformance fixtures and generator helpers
# ---------------------------------------------------------------------------
FIXTURES_DIR = os.path.join(
    os.path.dirname(os.path.dirname(TESTS_DIR)), "contract-fixtures"
)
SAML_FIXED_NOW = 1798441600 + 60
SAML_FIXTURE_ISSUER = "https://auth.example.com/connect/demo-app"
SAML_FIXTURE_SP_ENTITY = "https://app.example.com/saml/metadata"
SAML_FIXTURE_ACS = "https://app.example.com/auth/callback"
SAML_FIXTURE_REQUEST_ID = "_req-fixture-1"
SAML_FIXTURE_RELAY_STATE = "relay-fixture-1"
SAML_STATUS_SUCCESS = "urn:oasis:names:tc:SAML:2.0:status:Success"
SAML_ASSERTION_NS = "urn:oasis:names:tc:SAML:2.0:assertion"
SAML_PROTOCOL_NS = "urn:oasis:names:tc:SAML:2.0:protocol"


def read_fixture(name: str) -> str:
    with open(os.path.join(FIXTURES_DIR, name), "r", encoding="utf-8") as handle:
        return handle.read()


def saml_cert_pem() -> str:
    return read_fixture("saml-test-cert.pem")


def saml_key_pem() -> str:
    return read_fixture("saml-test-key.pem")


def saml_cert_b64() -> str:
    return read_fixture("saml-test-cert.b64").strip()


def make_saml_config(**overrides) -> BrainIDConfig:
    values = {
        "auth_base_url": "https://auth.example.com",
        "app_code": "demo-app",
        "client_id": CLIENT_ID,
        "client_secret": CLIENT_SECRET,
        "redirect_uri": SAML_FIXTURE_ACS,
        "post_logout_redirect_uri": "https://app.example.com/",
        "protocol": "saml",
        "saml_sp_entity_id": SAML_FIXTURE_SP_ENTITY,
        "saml_acs_url": SAML_FIXTURE_ACS,
        # Shared fixture files use the legacy IdP entity without the "/saml" suffix.
        "saml_idp_entity_id": SAML_FIXTURE_ISSUER,
        "saml_idp_certificate": saml_cert_pem(),
    }
    values.update(overrides)
    return BrainIDConfig(**values)


def saml_seed_pending(
    auth: BrainIDAuth,
    *,
    state: str = SAML_FIXTURE_RELAY_STATE,
    request_id: str = SAML_FIXTURE_REQUEST_ID,
    redirect_after: str = "/after-saml",
    now: float = SAML_FIXED_NOW,
) -> None:
    auth.pending_login_store.save(
        PendingLogin(
            state=state,
            nonce="",
            code_verifier="",
            redirect_after=redirect_after,
            created_at=now,
            request_id=request_id,
        ),
        600,
        now=now,
    )


def _xml_escape_text(value: str) -> str:
    return (
        value.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
    )


def _xml_escape_attr(value: str) -> str:
    return (
        value.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace('"', "&quot;")
        .replace("\t", "&#x9;")
        .replace("\n", "&#xA;")
        .replace("\r", "&#xD;")
    )


def _saml_time(timestamp: float) -> str:
    from oapi_sdk.core.utils import format_utc_instant

    return format_utc_instant(timestamp, millis=True)


def enveloped_sign_xml(
    xml: str,
    element_id: str,
    *,
    cert_der: bytes = None,
    private_key=None,
    algorithm: str = "sha256",
) -> str:
    from oapi_sdk.core.rsa import parse_certificate_der_from_text, parse_rsa_private_key
    from oapi_sdk.core.xml_security import sign_enveloped

    if cert_der is None:
        cert_der, _ = parse_certificate_der_from_text(saml_cert_pem())
    if private_key is None:
        private_key = parse_rsa_private_key(saml_key_pem())
    return sign_enveloped(
        xml, element_id, cert_der, private_key, algorithm=algorithm
    )


def encrypt_saml_assertion(assertion_xml: str) -> str:
    import secrets as _secrets

    from oapi_sdk.core.aes import aes256_cbc_encrypt
    from oapi_sdk.core.rsa import (
        parse_certificate_der_from_text,
        rsa_oaep_sha1_encrypt,
    )

    cert_der, public_key = parse_certificate_der_from_text(saml_cert_pem())
    aes_key = _secrets.token_bytes(32)
    iv = _secrets.token_bytes(16)
    encrypted = aes256_cbc_encrypt(aes_key, iv, assertion_xml.encode("utf-8"))
    payload = iv + encrypted
    encrypted_key = rsa_oaep_sha1_encrypt(public_key, aes_key)
    cert_b64 = base64.b64encode(cert_der).decode("ascii")
    return (
        f'<saml2:EncryptedAssertion xmlns:saml2="{SAML_ASSERTION_NS}">'
        f'<xenc:EncryptedData xmlns:xenc="http://www.w3.org/2001/04/xmlenc#" '
        f'Type="http://www.w3.org/2001/04/xmlenc#Element">'
        f'<xenc:EncryptionMethod Algorithm="http://www.w3.org/2001/04/xmlenc#aes256-cbc"></xenc:EncryptionMethod>'
        f'<ds:KeyInfo xmlns:ds="http://www.w3.org/2000/09/xmldsig#"><xenc:EncryptedKey>'
        f'<xenc:EncryptionMethod Algorithm="http://www.w3.org/2001/09/xmldsig#rsa-oaep-mgf1p"></xenc:EncryptionMethod>'
        f'<ds:KeyInfo><ds:X509Data><ds:X509Certificate>{cert_b64}</ds:X509Certificate></ds:X509Data></ds:KeyInfo>'
        f'<xenc:CipherData><xenc:CipherValue>{base64.b64encode(encrypted_key).decode("ascii")}</xenc:CipherValue></xenc:CipherData>'
        f"</xenc:EncryptedKey></ds:KeyInfo>"
        f'<xenc:CipherData><xenc:CipherValue>{base64.b64encode(payload).decode("ascii")}</xenc:CipherValue></xenc:CipherData>'
        f"</xenc:EncryptedData></saml2:EncryptedAssertion>"
    )


def build_saml_assertion_xml(
    *,
    assertion_id: str = "_assertion-1",
    issuer: str = SAML_FIXTURE_ISSUER,
    sp_entity_id: str = SAML_FIXTURE_SP_ENTITY,
    acs_url: str = SAML_FIXTURE_ACS,
    in_response_to: str = "_req-1",
    in_response_to_on_confirmation: bool = True,
    name_id: str = "user-1",
    name_id_format: str = "urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified",
    session_index: str = "sid-test-1",
    now: float = SAML_FIXED_NOW,
    not_before: float = None,
    not_on_or_after: float = None,
    issue_instant: float = None,
    attributes: dict = None,
    include_attributes: bool = True,
    audience: str = SAML_FIXTURE_SP_ENTITY,
    include_conditions: bool = True,
    include_audience_restriction: bool = True,
    include_subject_confirmation: bool = True,
    subject_confirmation_recipient: str = None,
    subject_confirmation_not_on_or_after: float = None,
    status_version: str = "2.0",
) -> str:
    if not_before is None:
        not_before = now - 30
    if not_on_or_after is None:
        not_on_or_after = now + 300
    if issue_instant is None:
        issue_instant = now
    if attributes is None:
        attributes = {
            "userId": "user-1",
            "username": "alice",
            "email": "alice@example.com",
            "phone": "13800000000",
            "displayName": "Alice Example",
            "nickName": "alice",
        }
    recipient = subject_confirmation_recipient or acs_url
    scd_attrs = f' Recipient="{_xml_escape_attr(recipient)}"'
    if in_response_to_on_confirmation and in_response_to is not None:
        scd_attrs += f' InResponseTo="{_xml_escape_attr(in_response_to)}"'
    conf_expiry = (
        subject_confirmation_not_on_or_after
        if subject_confirmation_not_on_or_after is not None
        else not_on_or_after
    )
    scd = ""
    if include_subject_confirmation:
        scd = (
            '<saml2:SubjectConfirmation Method="urn:oasis:names:tc:SAML:2.0:cm:bearer">'
            f"<saml2:SubjectConfirmationData{scd_attrs} "
            f'NotOnOrAfter="{_saml_time(conf_expiry)}"></saml2:SubjectConfirmationData>'
            "</saml2:SubjectConfirmation>"
        )
    conditions = ""
    if include_conditions:
        cond_attrs = f' NotBefore="{_saml_time(not_before)}" NotOnOrAfter="{_saml_time(not_on_or_after)}"'
        audiences = ""
        if include_audience_restriction:
            audiences = (
                "<saml2:AudienceRestriction>"
                f"<saml2:Audience>{_xml_escape_text(audience)}</saml2:Audience>"
                "</saml2:AudienceRestriction>"
            )
        conditions = f"<saml2:Conditions{cond_attrs}>{audiences}</saml2:Conditions>"
    attr_xml = ""
    if include_attributes:
        parts = []
        for name, value in attributes.items():
            parts.append(
                f'<saml2:Attribute Name="{_xml_escape_attr(name)}" '
                'NameFormat="urn:oasis:names:tc:SAML:2.0:attrname-format:basic">'
                f"<saml2:AttributeValue>{_xml_escape_text(value)}</saml2:AttributeValue>"
                "</saml2:Attribute>"
            )
        attr_xml = "<saml2:AttributeStatement>" + "".join(parts) + "</saml2:AttributeStatement>"
    authn = ""
    if session_index is not None:
        authn = (
            f'<saml2:AuthnStatement AuthnInstant="{_saml_time(issue_instant)}" '
            f'SessionIndex="{_xml_escape_attr(session_index)}">'
            "<saml2:AuthnContext><saml2:AuthnContextClassRef>"
            "urn:oasis:names:tc:SAML:2.0:ac:classes:unspecified"
            "</saml2:AuthnContextClassRef></saml2:AuthnContext></saml2:AuthnStatement>"
        )
    return (
        f'<saml2:Assertion xmlns:saml2="{SAML_ASSERTION_NS}" '
        f'ID="{_xml_escape_attr(assertion_id)}" '
        f'IssueInstant="{_saml_time(issue_instant)}" Version="{_xml_escape_attr(status_version)}">'
        f"<saml2:Issuer>{_xml_escape_text(issuer)}</saml2:Issuer>"
        "<saml2:Subject>"
        f'<saml2:NameID Format="{_xml_escape_attr(name_id_format)}">{_xml_escape_text(name_id)}</saml2:NameID>'
        f"{scd}</saml2:Subject>"
        f"{conditions}{authn}{attr_xml}</saml2:Assertion>"
    )


def build_saml_response_xml(
    assertion_content: str,
    *,
    response_id: str = "_response-1",
    issuer: str = SAML_FIXTURE_ISSUER,
    acs_url: str = SAML_FIXTURE_ACS,
    in_response_to: str = "_req-1",
    response_in_response_to: bool = True,
    status: str = SAML_STATUS_SUCCESS,
    status_element: str = None,
    destination: str = None,
    include_destination: bool = True,
    issue_instant: float = None,
    now: float = SAML_FIXED_NOW,
    version: str = "2.0",
) -> str:
    if issue_instant is None:
        issue_instant = now
    if destination is None:
        destination = acs_url
    dest_attr = (
        f' Destination="{_xml_escape_attr(destination)}"' if include_destination else ""
    )
    irt_attr = (
        f' InResponseTo="{_xml_escape_attr(in_response_to)}"'
        if response_in_response_to and in_response_to is not None
        else ""
    )
    if status_element is None:
        status_element = (
            f"<saml2p:Status><saml2p:StatusCode Value=\"{_xml_escape_attr(status)}\">"
            "</saml2p:StatusCode></saml2p:Status>"
        )
    return (
        '<?xml version="1.0" encoding="UTF-8"?>'
        f'<saml2p:Response xmlns:saml2p="{SAML_PROTOCOL_NS}" '
        f'xmlns:saml2="{SAML_ASSERTION_NS}" '
        f'ID="{_xml_escape_attr(response_id)}" Version="{_xml_escape_attr(version)}" '
        f'IssueInstant="{_saml_time(issue_instant)}"'
        f"{dest_attr}{irt_attr}>"
        f"<saml2:Issuer>{_xml_escape_text(issuer)}</saml2:Issuer>"
        f"{status_element}{assertion_content}</saml2p:Response>"
    )


def build_test_saml_response(
    *,
    sign_response: bool = False,
    sign_assertion: bool = False,
    encrypt_assertion: bool = False,
    response_id: str = "_response-1",
    assertion_id: str = "_assertion-1",
    sign_response_algorithm: str = "sha256",
    sign_assertion_algorithm: str = "sha256",
    response_kwargs: dict = None,
    assertion_kwargs: dict = None,
) -> tuple:
    response_kwargs = dict(response_kwargs or {})
    assertion_kwargs = dict(assertion_kwargs or {})
    assertion_xml = build_saml_assertion_xml(assertion_id=assertion_id, **assertion_kwargs)
    if sign_assertion:
        assertion_xml = enveloped_sign_xml(
            assertion_xml, assertion_id, algorithm=sign_assertion_algorithm
        )
    if encrypt_assertion:
        assertion_xml = encrypt_saml_assertion(assertion_xml)
    response_xml = build_saml_response_xml(
        assertion_xml, response_id=response_id, **response_kwargs
    )
    if sign_response:
        response_xml = enveloped_sign_xml(
            response_xml, response_id, algorithm=sign_response_algorithm
        )
    encoded = base64.b64encode(response_xml.encode("utf-8")).decode("ascii")
    return response_xml, encoded


def build_saml_metadata_xml(entity_id: str, cert_b64: str) -> str:
    return (
        '<?xml version="1.0" encoding="UTF-8"?>'
        '<md:EntityDescriptor xmlns:md="urn:oasis:names:tc:SAML:2.0:metadata" '
        'xmlns:ds="http://www.w3.org/2000/09/xmldsig#" '
        f'entityID="{_xml_escape_attr(entity_id)}">'
        '<md:IDPSSODescriptor protocolSupportEnumeration="urn:oasis:names:tc:SAML:2.0:protocol">'
        '<md:KeyDescriptor use="signing"><ds:KeyInfo><ds:X509Data>'
        f"<ds:X509Certificate>{cert_b64}</ds:X509Certificate>"
        "</ds:X509Data></ds:KeyInfo></md:KeyDescriptor>"
        "</md:IDPSSODescriptor></md:EntityDescriptor>"
    )
