export type LoginMetricName =
  | 'login_options_loaded'
  | 'login_options_failed'
  | 'captcha_failed'
  | 'login_attempted'
  | 'login_succeeded'
  | 'login_failed'
  | 'qr_login_started'
  | 'qr_login_succeeded'
  | 'qr_login_failed'
  | 'passwordless_magic_sent'
  | 'passwordless_magic_failed'
  | 'passwordless_email_otp_sent'
  | 'passwordless_email_otp_verified'
  | 'passwordless_email_otp_failed'
  | 'passwordless_face_succeeded'
  | 'passwordless_face_failed';

type MetricValue = string | number | boolean;
export type LoginMetricDetail = Record<string, MetricValue>;

export function trackLoginEvent(name: LoginMetricName, detail: LoginMetricDetail = {}): void {
  if (typeof window === 'undefined') {
    return;
  }
  const event = { name, detail, timestamp: Date.now() };
  window.dispatchEvent(new CustomEvent('brainid:login-metric', { detail: event }));

  const endpoint = (import.meta.env.VITE_METRICS_ENDPOINT ?? '').trim();
  if (!endpoint) {
    return;
  }
  const body = JSON.stringify(event);
  if (typeof navigator.sendBeacon === 'function') {
    navigator.sendBeacon(endpoint, new Blob([body], { type: 'application/json' }));
    return;
  }
  void fetch(endpoint, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body,
    keepalive: true
  }).catch(() => undefined);
}
