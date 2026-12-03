export function describeError(error: unknown, fallback: string): string {
  if (typeof error === 'object' && error !== null) {
    const response = (error as { response?: { data?: unknown } }).response;
    const data = response?.data;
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
    if (error instanceof Error && error.message) {
      return error.message;
    }
  }
  return fallback;
}
