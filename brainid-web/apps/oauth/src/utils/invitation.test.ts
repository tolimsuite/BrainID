import { describe, expect, it } from 'vitest';

import { readInvitationToken, validateInvitationForm } from './invitation';

describe('invitation helpers', () => {
  it('reads a trimmed invitation token', () => {
    expect(readInvitationToken('?token=abc123')).toBe('abc123');
    expect(readInvitationToken('?token=%20abc123%20')).toBe('abc123');
    expect(readInvitationToken('?token=%20')).toBe('');
    expect(readInvitationToken('')).toBe('');
  });

  it('requires a password', () => {
    expect(validateInvitationForm('', '')).toBe('passwordRequired');
  });

  it('requires at least eight characters', () => {
    expect(validateInvitationForm('short', 'short')).toBe('passwordTooShort');
    expect(validateInvitationForm('1234567', '1234567')).toBe('passwordTooShort');
  });

  it('requires matching confirmation', () => {
    expect(validateInvitationForm('secret-pass', 'secret-pas')).toBe('passwordMismatch');
  });

  it('accepts a valid form', () => {
    expect(validateInvitationForm('secret-pass', 'secret-pass')).toBeNull();
  });
});
