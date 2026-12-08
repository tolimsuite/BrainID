import { AxiosError } from "axios";
import type { AxiosResponse } from "axios";
import { describe, expect, it } from "vitest";

import {
  AuthenticationError,
  isUnauthorizedError,
  toAuthenticationError
} from "../../src/core/errors";

function unauthorized(): AxiosError {
  const response = {
    data: {
      code: "AUTHENTICATION_FAILED",
      detail: "authentication failed",
      status: 401,
      title: "Unauthorized",
      traceId: "trace-1"
    },
    status: 401,
    statusText: "Unauthorized",
    headers: {},
    config: {}
  } as AxiosResponse;
  return new AxiosError("Request failed with status code 401", "ERR_BAD_REQUEST", undefined, undefined, response);
}

describe("authentication errors", () => {
  it("maps problem details from axios errors", () => {
    const error = toAuthenticationError(unauthorized());

    expect(error).toBeInstanceOf(AuthenticationError);
    expect(error.message).toBe("authentication failed");
    expect(error.code).toBe("AUTHENTICATION_FAILED");
    expect(error.status).toBe(401);
    expect(error.traceId).toBe("trace-1");
    expect(isUnauthorizedError(error)).toBe(true);
  });

  it("returns an existing authentication error unchanged", () => {
    const original = new AuthenticationError("expired", { status: 401 });

    expect(toAuthenticationError(original)).toBe(original);
  });

  it("maps unknown failures to a generic authentication error", () => {
    const error = toAuthenticationError(new Error("network down"));

    expect(error).toBeInstanceOf(AuthenticationError);
    expect(error.message).toBe("network down");
    expect(error.status).toBeUndefined();
    expect(isUnauthorizedError(error)).toBe(false);
  });
});