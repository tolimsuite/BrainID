export function errorStatus(error: unknown): number | undefined {
  if (typeof error === 'object' && error !== null) {
    const status = (error as { response?: { status?: unknown } }).response?.status;
    if (typeof status === 'number') {
      return status;
    }
  }
  return undefined;
}

export function errorCode(error: unknown): number | undefined {
  if (typeof error === 'object' && error !== null) {
    const code = (error as { code?: unknown }).code;
    if (typeof code === 'number') {
      return code;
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
  'The sign-in link has already been used': 'login.magicUsed',
  'The invitation token is invalid or has expired': 'invitation.invalid',
  'The invitation has already been used': 'invitation.used',
  'Too many invitation attempts, please try again later': 'invitation.rateLimited',
  'Too many invitation checks, please try again later': 'invitation.rateLimited',
  'The password does not meet the password policy': 'invitation.passwordPolicy',
  'No device authorization was found for this code': 'device.invalidCode',
  'The user code is not valid': 'device.invalidCode',
  'The device authorization has expired': 'device.expiredCode'
};

const SERVER_MESSAGE_PREFIX_KEYS: Array<[string, string]> = [
  ['An account already exists for ', 'invitation.userExists'],
  ['The device authorization is ', 'device.notPending']
];

export function localizeError(
  error: unknown,
  fallback: string,
  translate: (key: string) => string
): string {
  const message = describeError(error, fallback);
  const key =
    SERVER_MESSAGE_KEYS[message] ??
    SERVER_MESSAGE_PREFIX_KEYS.find(([prefix]) => message.startsWith(prefix))?.[1];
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
