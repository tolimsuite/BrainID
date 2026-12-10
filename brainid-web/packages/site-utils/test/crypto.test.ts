// @vitest-environment node
import { describe, expect, it } from 'vitest';

import { aesGcmDecrypt, aesGcmEncrypt } from '../src/crypto';

function toBase64(bytes: Uint8Array): string {
  let binary = '';
  for (const byte of bytes) {
    binary += String.fromCharCode(byte);
  }
  return btoa(binary);
}

function fromBase64(value: string): Uint8Array {
  const binary = atob(value);
  const bytes = new Uint8Array(binary.length);
  for (let index = 0; index < binary.length; index += 1) {
    bytes[index] = binary.charCodeAt(index);
  }
  return bytes;
}

function generateKey(): string {
  return toBase64(crypto.getRandomValues(new Uint8Array(32)));
}

describe('aesGcmEncrypt / aesGcmDecrypt', () => {
  it('round-trips plaintext with the same key', async () => {
    const key = generateKey();
    const payload = await aesGcmEncrypt('Passw0rd!', key);
    await expect(aesGcmDecrypt(payload, key)).resolves.toBe('Passw0rd!');
  });

  it('produces base64 payloads carrying the iv prefix', async () => {
    const key = generateKey();
    const payload = await aesGcmEncrypt('x', key);
    expect(fromBase64(payload).length).toBe(12 + 1 + 16);
  });

  it('produces different ciphertexts for the same plaintext', async () => {
    const key = generateKey();
    expect(await aesGcmEncrypt('secret', key)).not.toBe(await aesGcmEncrypt('secret', key));
  });

  it('rejects decryption with another key', async () => {
    const payload = await aesGcmEncrypt('secret', generateKey());
    await expect(aesGcmDecrypt(payload, generateKey())).rejects.toThrow();
  });

  it('rejects payloads shorter than the iv', async () => {
    await expect(
      aesGcmDecrypt(toBase64(new Uint8Array(8)), generateKey())
    ).rejects.toThrow('Ciphertext is too short');
  });
});
