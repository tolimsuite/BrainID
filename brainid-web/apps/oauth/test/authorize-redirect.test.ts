import { describe, expect, it } from "vitest";

import { safeAuthorizeRedirect } from "../src/lib/authorize-redirect";

const BASE = "http://localhost:4200";
const PREFIX = "/apis/brainid.tolim.cn/0.1.0-alpha.1";
const AUTHORIZE = `${PREFIX}/oauth2/authorize?response_type=code&client_id=sso-web&state=state-1`;

describe("safeAuthorizeRedirect", () => {
  it("accepts the authorize endpoint on the same host", () => {
    expect(safeAuthorizeRedirect(AUTHORIZE, BASE)).toBe(`http://localhost:4200${AUTHORIZE}`);
    expect(safeAuthorizeRedirect(`http://localhost:7841${AUTHORIZE}`, BASE)).toBe(
      `http://localhost:7841${AUTHORIZE}`
    );
  });

  it("rejects foreign paths, hosts, and response types", () => {
    expect(
      safeAuthorizeRedirect(`${PREFIX}/oauth2/token?grant_type=authorization_code`, BASE)
    ).toBeNull();
    expect(safeAuthorizeRedirect(`http://evil.example.com${AUTHORIZE}`, BASE)).toBeNull();
    expect(
      safeAuthorizeRedirect(`${PREFIX}/oauth2/authorize?response_type=token`, BASE)
    ).toBeNull();
    expect(safeAuthorizeRedirect("javascript:alert(1)", BASE)).toBeNull();
    expect(safeAuthorizeRedirect(undefined, BASE)).toBeNull();
  });
});