import { describe, expect, it, vi } from 'vitest';

import {
  isTrustedPopupMessage,
  postPopupMessage,
  resolvePopupOrigin
} from '../src/popup';

describe('resolvePopupOrigin', () => {
  it('resolves same-origin relative paths against the supplied base', () => {
    expect(resolvePopupOrigin('/apis/brainid.tolim.cn/v1/authn/feishu/feishu', 'https://auth.example.com/login')).toBe(
      'https://auth.example.com'
    );
  });

  it('resolves cross-origin Authentication Center urls to their own origin', () => {
    expect(
      resolvePopupOrigin(
        'https://auth.example.com/apis/brainid.tolim.cn/v1/authn/feishu/feishu?redirect_uri=%2Faccount',
        'https://uc.example.com/account'
      )
    ).toBe('https://auth.example.com');
  });

  it('rejects unsupported schemes and blank urls', () => {
    expect(resolvePopupOrigin('javascript:alert(1)', 'https://uc.example.com')).toBeUndefined();
    expect(resolvePopupOrigin('data:text/html,hi', 'https://uc.example.com')).toBeUndefined();
    expect(resolvePopupOrigin('', 'https://uc.example.com')).toBeUndefined();
  });
});

describe('isTrustedPopupMessage', () => {
  const popup = {} as Window;

  it('accepts messages from the popup window and expected origin', () => {
    expect(
      isTrustedPopupMessage(
        { origin: 'https://auth.example.com', source: popup, data: '{}' },
        popup,
        'https://auth.example.com'
      )
    ).toBe(true);
  });

  it('rejects messages from a different origin even when the source matches', () => {
    expect(
      isTrustedPopupMessage(
        { origin: 'https://evil.example', source: popup, data: '{"success":true}' },
        popup,
        'https://auth.example.com'
      )
    ).toBe(false);
  });

  it('rejects messages from another window and rejects missing origins or popups', () => {
    expect(
      isTrustedPopupMessage(
        { origin: 'https://auth.example.com', source: {}, data: '{}' },
        popup,
        'https://auth.example.com'
      )
    ).toBe(false);
    expect(
      isTrustedPopupMessage(
        { origin: 'https://auth.example.com', source: popup, data: '{}' },
        popup,
        undefined
      )
    ).toBe(false);
    expect(
      isTrustedPopupMessage(
        { origin: 'https://auth.example.com', source: popup, data: '{}' },
        null,
        'https://auth.example.com'
      )
    ).toBe(false);
  });
});

describe('postPopupMessage', () => {
  function fakeTarget(): Window & { postMessage: ReturnType<typeof vi.fn> } {
    return { postMessage: vi.fn() } as unknown as Window & {
      postMessage: ReturnType<typeof vi.fn>;
    };
  }

  it('posts to an explicit http(s) origin', () => {
    const target = fakeTarget();
    expect(postPopupMessage(target, '{"success":true}', 'https://uc.example.com')).toBe(true);
    expect(target.postMessage).toHaveBeenCalledWith(
      '{"success":true}',
      'https://uc.example.com'
    );
  });

  it('never accepts wildcard, malformed, or path-bearing target origins', () => {
    const target = fakeTarget();
    for (const origin of ['*', '', 'https://uc.example.com/', 'https://uc.example.com/path', 'javascript:alert(1)']) {
      expect(postPopupMessage(target, '{}', origin)).toBe(false);
    }
    expect(target.postMessage).not.toHaveBeenCalled();
  });

  it('does nothing when the target window is missing', () => {
    expect(postPopupMessage(null, '{}', 'https://uc.example.com')).toBe(false);
  });
});
