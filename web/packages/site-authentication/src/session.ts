export function isAuthenticationFailure(reason: unknown): boolean {
  if (typeof reason !== 'object' || reason === null) {
    return false;
  }
  const response = (reason as { response?: unknown }).response;
  if (typeof response !== 'object' || response === null) {
    return false;
  }
  return (response as { status?: unknown }).status === 401;
}

export function toSessionError(reason: unknown): Error {
  if (reason instanceof Error) {
    return reason;
  }
  return new Error('Unable to load the current session', { cause: reason });
}
