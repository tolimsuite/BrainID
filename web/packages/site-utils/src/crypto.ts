const GCM_IV_BYTES = 12;
const GCM_TAG_BITS = 128;

function base64ToBytes(value: string): Uint8Array<ArrayBuffer> {
  const binary = atob(value);
  const bytes = new Uint8Array(new ArrayBuffer(binary.length));
  for (let index = 0; index < binary.length; index += 1) {
    bytes[index] = binary.charCodeAt(index);
  }
  return bytes;
}

function bytesToBase64(bytes: Uint8Array): string {
  let binary = '';
  for (const byte of bytes) {
    binary += String.fromCharCode(byte);
  }
  return btoa(binary);
}

async function importAesKey(base64Key: string, usage: 'encrypt' | 'decrypt'): Promise<CryptoKey> {
  return crypto.subtle.importKey('raw', base64ToBytes(base64Key), { name: 'AES-GCM' }, false, [
    usage
  ]);
}

// Wire format matches the server CryptoFacade: base64(iv[12] || ciphertext+tag).
export async function aesGcmEncrypt(plaintext: string, base64Key: string): Promise<string> {
  const key = await importAesKey(base64Key, 'encrypt');
  const iv = crypto.getRandomValues(new Uint8Array(GCM_IV_BYTES));
  const ciphertext = new Uint8Array(
    await crypto.subtle.encrypt(
      { name: 'AES-GCM', iv, tagLength: GCM_TAG_BITS },
      key,
      new TextEncoder().encode(plaintext)
    )
  );
  const payload = new Uint8Array(iv.length + ciphertext.length);
  payload.set(iv, 0);
  payload.set(ciphertext, iv.length);
  return bytesToBase64(payload);
}

export async function aesGcmDecrypt(payloadBase64: string, base64Key: string): Promise<string> {
  const payload = base64ToBytes(payloadBase64);
  if (payload.length <= GCM_IV_BYTES) {
    throw new Error('Ciphertext is too short');
  }
  const key = await importAesKey(base64Key, 'decrypt');
  const iv = payload.slice(0, GCM_IV_BYTES);
  const ciphertext = payload.slice(GCM_IV_BYTES);
  const plaintext = await crypto.subtle.decrypt(
    { name: 'AES-GCM', iv, tagLength: GCM_TAG_BITS },
    key,
    ciphertext
  );
  return new TextDecoder().decode(plaintext);
}
