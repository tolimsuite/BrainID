export function getPageQuery(): Record<string, string> {
  const { href } = window.location;
  const qsIndex = href.indexOf('?');
  if (qsIndex === -1) {
    return {};
  }
  const sharpIndex = href.indexOf('#');
  const end = sharpIndex > qsIndex ? sharpIndex : undefined;
  return Object.fromEntries(new URLSearchParams(href.slice(qsIndex + 1, end)));
}

export function redirectTo(url: string): void {
  window.location.replace(url);
}
