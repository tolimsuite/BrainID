import { describe, expect, it } from 'vitest';

import { parseLoginBranding, sanitizeCustomCss } from '../src/utils/branding';

describe('sanitizeCustomCss', () => {
  it('keeps style rules that cannot load resources or run scripts', () => {
    expect(sanitizeCustomCss('.login-card { border-radius: 1.5rem; }')).toBe(
      '.login-card { border-radius: 1.5rem; }'
    );
    expect(sanitizeCustomCss(':root { --brand-primary: #1f6feb; }')).toBe(
      ':root { --brand-primary: #1f6feb; }'
    );
    expect(sanitizeCustomCss('@media (min-width: 768px) { .hero { font-weight: 600; } }')).toBe(
      '@media (min-width: 768px) { .hero { font-weight: 600; } }'
    );
    expect(sanitizeCustomCss('  .card { color: rgb(12 34 56); }  ')).toBe(
      '.card { color: rgb(12 34 56); }'
    );
    expect(
      sanitizeCustomCss('.panel { background-image: linear-gradient(90deg, #fff, #000); }')
    ).toBe('.panel { background-image: linear-gradient(90deg, #fff, #000); }');
  });

  it('rejects resource loading and script-capable constructs', () => {
    const rejected = [
      '@import url("https://evil.example.com/a.css");',
      '@IMPORT "https://evil.example.com/a.css";',
      '.a { background: url(https://evil.example.com/x.png); }',
      '.a { background: URL(https://evil.example.com/x.png); }',
      '.a { background: uRl (https://evil.example.com/x.png); }',
      '.a { background:\n  url\n  (#fff); }',
      '.a { width: expression(alert(1)); }',
      '.a { background: javascript:alert(1); }',
      '.a { background: JAVASCRIPT : alert(1); }',
      '.a { behavior: url(#default#time2); }',
      '@namespace url(http://www.w3.org/1999/xhtml);',
      '.a { -moz-binding: url("x.xml#xss"); }',
      '-MOZ-BINDING: none;',
      '.a { color: red; } </style><script>alert(1)</script>',
      '.a { color: red; } </ style >',
      '.a { color: red; } </STYLE>'
    ];

    for (const css of rejected) {
      expect(sanitizeCustomCss(css)).toBeUndefined();
    }
  });

  it('rejects empty values, non-strings, and payloads above the length cap', () => {
    expect(sanitizeCustomCss('')).toBeUndefined();
    expect(sanitizeCustomCss('   ')).toBeUndefined();
    expect(sanitizeCustomCss(undefined)).toBeUndefined();
    expect(sanitizeCustomCss(null)).toBeUndefined();
    expect(sanitizeCustomCss(42)).toBeUndefined();
    expect(sanitizeCustomCss({})).toBeUndefined();

    const base = '.a { color: red; }';
    const atCap = `${base}/*${'a'.repeat(20000 - base.length - 4)}*/`;
    expect(atCap).toHaveLength(20000);
    expect(sanitizeCustomCss(atCap)).toBe(atCap);

    const aboveCap = `${base}/*${'a'.repeat(20001 - base.length - 4)}*/`;
    expect(aboveCap).toHaveLength(20001);
    expect(sanitizeCustomCss(aboveCap)).toBeUndefined();
  });
});

describe('parseLoginBranding customCss', () => {
  it('keeps sanitized custom CSS on the branding payload', () => {
    const branding = parseLoginBranding({
      code: 0,
      data: {
        displayName: 'Portal',
        customCss: '.card { border-color: #1f6feb; }'
      }
    });

    expect(branding?.customCss).toBe('.card { border-color: #1f6feb; }');
  });

  it('drops custom CSS that loads remote resources', () => {
    const branding = parseLoginBranding({
      code: 0,
      data: {
        displayName: 'Portal',
        customCss: '.card { background: url(https://evil.example.com/tracker.gif); }'
      }
    });

    expect(branding).toEqual({ displayName: 'Portal' });
  });

  it('returns null when the only custom CSS field is rejected', () => {
    expect(
      parseLoginBranding({ code: 0, data: { customCss: '@import "https://x.test/a.css";' } })
    ).toBeNull();
  });
});
