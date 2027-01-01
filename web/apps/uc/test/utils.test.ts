import { afterEach, describe, expect, it, vi } from 'vitest';

import { getPageQuery } from '../src/utils/page-query';
import { openPopup } from '../src/utils/popup';
import { emailValidator, phoneIsValidNumber, phoneParseNumber } from '../src/utils/validators';

afterEach(() => {
  vi.restoreAllMocks();
});

describe('getPageQuery', () => {
  it('parses the query string', () => {
    window.history.pushState({}, '', '/login?redirect_uri=https%3A%2F%2Fexample.com&state=abc');

    expect(getPageQuery()).toEqual({
      redirect_uri: 'https://example.com',
      state: 'abc'
    });
  });

  it('parses the query before the hash', () => {
    window.history.pushState({}, '', '/login?state=abc#/profile');

    expect(getPageQuery()).toEqual({ state: 'abc' });
  });

  it('returns an empty object without a query', () => {
    window.history.pushState({}, '', '/login');

    expect(getPageQuery()).toEqual({});
  });
});

describe('openPopup', () => {
  it('opens a centered popup and registers the message handler', () => {
    const popup = {} as Window;
    const open = vi.spyOn(window, 'open').mockReturnValue(popup);
    const addEventListener = vi.spyOn(window, 'addEventListener');

    const result = openPopup('/oauth/authorize?client_id=1', vi.fn());

    expect(open).toHaveBeenCalledTimes(1);
    expect(open.mock.calls[0]?.[1]).toBe('popup');
    expect(open.mock.calls[0]?.[2]).toContain('height=600');
    expect(addEventListener).toHaveBeenCalledWith('message', expect.any(Function), false);
    expect(result).toBe(popup);
  });

  it('only forwards messages from the popup at the expected origin', () => {
    const popup = {} as Window;
    vi.spyOn(window, 'open').mockReturnValue(popup);
    const addEventListener = vi.spyOn(window, 'addEventListener');
    const handler = vi.fn();

    openPopup('https://auth.example.com/apis/brainid.tolim.cn/v1/authn/feishu/feishu', handler);

    const listener = addEventListener.mock.calls.find(
      (call) => call[0] === 'message'
    )?.[1] as (event: MessageEvent) => void;
    expect(listener).toBeTypeOf('function');

    listener({ origin: 'https://evil.example', source: popup } as MessageEvent);
    listener({ origin: 'https://auth.example.com', source: {} } as MessageEvent);
    expect(handler).not.toHaveBeenCalled();

    listener({ origin: 'https://auth.example.com', source: popup } as MessageEvent);
    expect(handler).toHaveBeenCalledTimes(1);
  });
});

describe('validators', () => {
  it('validates email addresses', () => {
    expect(emailValidator('admin@example.com')).toBe(true);
    expect(emailValidator('admin@example')).toBe(false);
    expect(emailValidator('not-an-email')).toBe(false);
  });

  it('validates phone numbers with an area code', () => {
    expect(phoneIsValidNumber('13800138000', '+86')).toBe(true);
    expect(phoneIsValidNumber('12345', '+86')).toBe(false);
  });

  it('parses phone numbers', () => {
    const parsed = phoneParseNumber('+8613800138000');

    expect(parsed).toBeDefined();
  });
});
