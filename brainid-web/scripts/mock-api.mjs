import http from 'node:http';

const port = Number(process.env.MOCK_PORT ?? 9000);
const appOrigin = process.env.MOCK_APP_ORIGIN ?? 'http://localhost:4200';
const state = { remembered: false };

function token(overrides = {}) {
  return {
    twoFactor: 0,
    ticket: 'mock-ticket',
    type: 'Bearer',
    token: 'mock-access-token',
    refresh_token: 'mock-refresh-token',
    expired: 3600,
    remeberMe: 'false',
    id: 'mock-user',
    name: 'Mock User',
    username: 'demo',
    displayName: '演示账号',
    email: 'demo@example.com',
    instId: 'mock-inst',
    instName: 'BrainID',
    passwordSetType: 0,
    authorities: ['ROLE_USER'],
    ...overrides
  };
}

function envelope(data) {
  return JSON.stringify({ code: 0, message: 'ok', data });
}

function failure(message) {
  return JSON.stringify({ code: 2, message, data: null });
}

const server = http.createServer(async (request, response) => {
  const url = new URL(request.url ?? '/', `http://localhost:${port}`);
  const path = url.pathname;
  const send = (body) => {
    response.writeHead(200, {
      'content-type': 'application/json; charset=utf-8',
      'cache-control': 'no-store'
    });
    response.end(body);
  };

  let body = '';
  for await (const chunk of request) {
    body += chunk;
  }
  let payload;
  try {
    payload = body ? JSON.parse(body) : {};
  } catch {
    payload = {};
  }

  if (path.endsWith('/sign/login/get')) {
    return send(
      envelope({
        state: 'mock-state',
        captcha: 'NONE',
        inst: { id: 'mock-inst', name: 'BrainID', fullName: 'BrainID 身份平台' }
      })
    );
  }
  if (path.endsWith('/sign/login/remember')) {
    return send(
      state.remembered ? envelope(token({ remeberMe: 'true' })) : failure('No remembered session')
    );
  }
  if (path.endsWith('/sign/logon/qrcode/status')) {
    return send(envelope({ status: 'PENDING' }));
  }
  if (path.endsWith('/sign/logon/qrcode') && request.method === 'POST') {
    return send(
      envelope({
        ticket: 'mock-qr-ticket',
        pollToken: 'mock-poll-token',
        scanUrl: `${appOrigin}/passport/callback/wecom?code=qr&state=mock`
      })
    );
  }
  if (path.endsWith('/sign/login/signin')) {
    if (String(payload.remeberMe) === 'true') {
      state.remembered = true;
    }
    return send(
      envelope(
        payload.password === 'mfa' ? token({ twoFactor: 1, token: 'pending-token' }) : token()
      )
    );
  }
  if (path.endsWith('/sign/login/mfa')) {
    return send(envelope(token()));
  }
  if (
    path.endsWith('/sign/login/otp/mobile') ||
    path.endsWith('/sign/login/password/send') ||
    path.endsWith('/sign/login/password/reset')
  ) {
    return send(envelope(null));
  }
  if (path.endsWith('/sign/login/trust')) {
    return send(
      url.searchParams.get('ticket') === 'bad' ? failure('Invalid ticket') : envelope(token())
    );
  }
  if (path.endsWith('/sign/login/congress')) {
    return send(envelope('mock-congress'));
  }
  if (path.endsWith('/login/get')) {
    return send(
      envelope({
        state: 'mock-state',
        captcha: 'NONE',
        inst: { id: 'mock-inst', name: 'BrainID', fullName: 'BrainID 身份平台' }
      })
    );
  }
  if (path.endsWith('/login/captcha')) {
    return send(envelope({ image: '', state: 'mock-state' }));
  }
  if (path.endsWith('/login/signin')) {
    return send(envelope(token()));
  }
  if (path.endsWith('/login/mfa')) {
    return send(failure('MFA_NOT_ENABLED'));
  }
  if (path.endsWith('/login/congress')) {
    return send(envelope(token()));
  }
  if (path.includes('/sign/logon/oauth20/authorize/')) {
    const provider = path.split('/').pop();
    return send(
      envelope(`${appOrigin}/passport/callback/${provider}?code=mock-code&state=mock-state`)
    );
  }
  if (path.includes('/sign/logon/oauth20/callback/')) {
    return send(envelope(token()));
  }
  if (path.endsWith('/sign/logout')) {
    state.remembered = false;
    return send(envelope(null));
  }
  if (path.endsWith('/logout')) {
    return send(envelope(null));
  }
  if (path.endsWith('/sign/captcha')) {
    return send(envelope({ image: '', state: 'mock-state' }));
  }
  return send(envelope(null));
});

server.listen(port, () => {
  console.log(`BrainID mock API listening on http://localhost:${port}`);
});
