#!/usr/bin/env python3
"""Generate the Rust-deployment nginx templates from deploy/nginx (Java deployment).

The only difference: the frontend for auth/uc/mgt is served as static files from
/app/frontends/<app> (built from brainid-web) instead of by the Java Spring app; API
and protocol paths are proxied to the Rust app exactly like the Java templates.

Run from anywhere: python3 rust/deploy/gen_nginx_templates.py
"""
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]

CACHE_MAP = 'map $uri $brainid_frontend_cache {\n    default "no-cache";\n    "~*\\.[0-9a-fA-F]{8}(\\.[a-z0-9]+)+$" "public, max-age=31536000, immutable";\n}\n\n'

APPS = {
    "BRAINID_UC_DOMAIN": ("uc", ["/apis/", "/oauth2/", "/login/oauth2/", "/logout/connect/"]),
    "BRAINID_MGT_DOMAIN": ("mgt", ["/apis/", "/oauth2/", "/login/oauth2/", "/logout/connect/"]),
    "BRAINID_OPENAPI_DOMAIN": ("openapi", None),
    "BRAINID_AUTH_DOMAIN": (
        "auth",
        ["/apis/", "/oauth2/", "/connect/", "/.well-known/", "/userinfo"],
    ),
}


def server_blocks(text):
    """Yield (start, end) spans of each top-level server { ... } block."""
    i = 0
    while True:
        i = text.find("server {", i)
        if i < 0:
            return
        brace = text.find("{", i)
        depth = 0
        j = brace
        while j < len(text):
            if text[j] == "{":
                depth += 1
            elif text[j] == "}":
                depth -= 1
                if depth == 0:
                    break
            j += 1
        yield i, j + 1
        i = j + 1


def transform(block):
    matched_env = None
    for env in APPS:
        if "server_name ${" + env + "}" in block:
            matched_env = env
            break
    if matched_env is None:
        return block  # the 8080 -> https redirect server (multiple server_names)
    app, prefixes = APPS[matched_env]
    if prefixes is None:
        return block  # open-api has no SPA

    loc_i = block.find("    location / {")
    if loc_i < 0:
        return block
    loc_brace = block.find("{", loc_i)
    depth = 0
    j = loc_brace
    while j < len(block):
        if block[j] == "{":
            depth += 1
        elif block[j] == "}":
            depth -= 1
            if depth == 0:
                break
        j += 1
    inner = block[loc_brace + 1:j].strip("\n")
    headers = "\n".join(l for l in inner.splitlines() if l.strip().startswith("add_header"))

    parts = []
    for p in prefixes:
        parts.append("    location ^~ " + p + " {\n" + inner + "\n    }\n\n")

    parts.append(
        "    root /app/frontends/" + app + ";\n"
        "    index index.html;\n"
        "\n"
        "    location / {\n"
        + headers + "\n"
        "        add_header Cache-Control $brainid_frontend_cache always;\n"
        "        try_files $uri $uri/ @brainid_backend;\n"
        "    }\n"
        "\n"
        "    location @brainid_backend {\n"
        + inner + "\n"
        "        proxy_intercept_errors on;\n"
        "        error_page 404 = @brainid_spa;\n"
        "    }\n"
        "\n"
        "    location @brainid_spa {\n"
        + headers + "\n"
        "        add_header Cache-Control \"no-cache\" always;\n"
        "        if ($uri ~ \"\\.[^/]+$\") { return 404; }\n"
        "        try_files /index.html =404;\n"
        "    }\n"
    )
    return block[:loc_i] + "".join(parts) + block[j + 1:]


def main():
    out = HERE / "nginx"
    out.mkdir(parents=True, exist_ok=True)
    for name in ("http.conf.template", "tls.conf.template"):
        src = (ROOT / "deploy" / "nginx" / name).read_text()
        blocks = []
        pos = 0
        for a, b in server_blocks(src):
            blocks.append(src[pos:a])
            blocks.append(transform(src[a:b]))
            pos = b
        blocks.append(src[pos:])
        result = CACHE_MAP + "".join(blocks)
        result = "\n".join(line.rstrip() for line in result.splitlines()) + "\n"
        (out / name).write_text(result)
        print("wrote", out / name, len(result))


if __name__ == "__main__":
    main()
