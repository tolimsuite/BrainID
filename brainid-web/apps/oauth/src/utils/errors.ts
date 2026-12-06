export function errorStatus(error: unknown): number | undefined {
  if (typeof error === 'object' && error !== null) {
    const status = (error as { response?: { status?: unknown } }).response?.status;
    if (typeof status === 'number') {
      return status;
    }
  }
  return undefined;
}

const SERVER_MESSAGE_KEYS: Record<string, string> = {
  'Invalid username or password': 'login.invalidCredentials',
  'Administrator role required': 'login.adminRequired',
  'The verification code is invalid': 'login.codeInvalid',
  'Authentication failed': 'login.faceFailed',
  'Face verification failed': 'login.faceFailed',
  'Please wait before requesting another code': 'login.rateLimited',
  'Too many verification codes were requested': 'login.rateLimited',
  'Too many verification attempts, please try again later': 'login.rateLimited',
  'Please wait before requesting another sign-in link': 'login.rateLimited',
  'Too many sign-in links were requested': 'login.rateLimited',
  'The sign-in link has expired': 'login.magicExpired',
  'The sign-in link has already been used': 'login.magicUsed'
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
