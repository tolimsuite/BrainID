const AUTH_ENDPOINT_PATTERN =
  /^(?:\/login(?:\/|$)|\/logout(?:\/|$)|\/apis\/brainid\.tolim\.cn\/v1alpha1\/(?:sign(?:\/|$)|login(?:\/|$)|logout(?:\/|$)|auth\/token\/refresh(?:\/|$)))/;

export function isAuthEndpoint(url: string | undefined): boolean {
  if (!url) {
    return false;
  }
  let pathname: string;
  try {
    pathname = new URL(url, 'http://localhost').pathname;
  } catch {
    return false;
  }
  return AUTH_ENDPOINT_PATTERN.test(pathname);
}
