import { isAxiosError } from "axios";
import type { ProblemDetail } from "@brainid/api-client";

export interface AuthenticationErrorOptions {
  code?: string;
  status?: number;
  traceId?: string;
  cause?: unknown;
}

export class AuthenticationError extends Error {
  readonly code?: string;
  readonly status?: number;
  readonly traceId?: string;

  constructor(message: string, options: AuthenticationErrorOptions = {}) {
    super(message, { cause: options.cause });
    this.name = "AuthenticationError";
    this.code = options.code;
    this.status = options.status;
    this.traceId = options.traceId;
  }
}

export function toAuthenticationError(error: unknown): AuthenticationError {
  if (error instanceof AuthenticationError) {
    return error;
  }
  if (isAxiosError(error)) {
    const problem = error.response?.data as Partial<ProblemDetail> | undefined;
    return new AuthenticationError(problem?.detail ?? problem?.title ?? error.message, {
      code: problem?.code ?? undefined,
      status: problem?.status ?? undefined,
      traceId: problem?.traceId ?? undefined,
      cause: error
    });
  }
  if (error instanceof Error) {
    return new AuthenticationError(error.message, { cause: error });
  }
  return new AuthenticationError("Authentication request failed", { cause: error });
}

export function isUnauthorizedError(error: unknown): boolean {
  if (error instanceof AuthenticationError) {
    return error.status === 401;
  }
  return isAxiosError(error) && error.response?.status === 401;
}