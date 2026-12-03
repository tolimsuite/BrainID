export class AuthenticationError extends Error {
  readonly code?: number;

  constructor(message: string, code?: number, options?: ErrorOptions) {
    super(message, options);
    this.name = 'AuthenticationError';
    this.code = code;
  }
}

export class TokenRefreshError extends AuthenticationError {
  constructor(message = 'Unable to refresh the authentication token', options?: ErrorOptions) {
    super(message, undefined, options);
    this.name = 'TokenRefreshError';
  }
}
