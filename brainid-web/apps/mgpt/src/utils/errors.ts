export function errorCode(error: unknown): string | undefined {
  if (typeof error === 'object' && error !== null) {
    const data = (error as { response?: { data?: unknown } }).response?.data;
    if (typeof data === 'object' && data !== null) {
      const code = (data as Record<string, unknown>).code;
      if (typeof code === 'string' && code) {
        return code;
      }
    }
  }
  return undefined;
}

const SERVER_MESSAGE_KEYS: Record<string, string> = {
  'Invalid username or password': 'login.invalidCredentials',
  'Administrator role required': 'login.adminRequired'
};

export function localizeError(
  error: unknown,
  fallback: string,
  translate: (key: string) => string
): string {
  const message = describeError(error, fallback);
  const key = SERVER_MESSAGE_KEYS[message];
  return key ? translate(key) : message;
}

export function describeError(error: unknown, fallback: string): string {
  if (typeof error === 'object' && error !== null) {
    const requestError = error as {
      isAxiosError?: boolean;
      message?: string;
      response?: { data?: unknown };
    };
    const data = requestError.response?.data;
    if (typeof data === 'object' && data !== null) {
      const problem = data as Record<string, unknown>;
      if (typeof problem.message === 'string' && problem.message) {
        return problem.message;
      }
      if (typeof problem.detail === 'string' && problem.detail) {
        return problem.detail;
      }
      if (typeof problem.title === 'string' && problem.title) {
        return problem.title;
      }
    }
    if (requestError.isAxiosError) {
      return fallback;
    }
    if (typeof requestError.message === 'string' && requestError.message) {
      return requestError.message;
    }
  }
  return fallback;
}
