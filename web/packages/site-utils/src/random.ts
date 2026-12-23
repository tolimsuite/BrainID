const RANDOM_STRING_ALPHABET = 'abcdefghijklmnopqrstuvwxyz0123456789';
const PASSWORD_LETTERS_LOWER = 'abcdefghijklmnopqrstuvwxyz';
const PASSWORD_LETTERS_UPPER = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ';
const PASSWORD_DIGITS = '0123456789';
const PASSWORD_SYMBOLS = '!@#$%^&*()-_=+[]{}:,.?';
const PASSWORD_ALPHABET = [
  PASSWORD_LETTERS_LOWER,
  PASSWORD_LETTERS_UPPER,
  PASSWORD_DIGITS,
  PASSWORD_SYMBOLS
].join('');

function randomIndex(upperBound: number): number {
  const limit = Math.floor(0x100000000 / upperBound) * upperBound;
  const value = new Uint32Array(1);
  for (;;) {
    crypto.getRandomValues(value);
    if (value[0] < limit) {
      return value[0] % upperBound;
    }
  }
}

function randomFromAlphabet(length: number, alphabet: string): string {
  let result = '';
  for (let index = 0; index < length; index += 1) {
    result += alphabet[randomIndex(alphabet.length)];
  }
  return result;
}

export function randomString(length: number): string {
  if (length <= 0) {
    return '';
  }
  return randomFromAlphabet(length, RANDOM_STRING_ALPHABET);
}

// Ensures at least one character from every class before shuffling, so the result
// satisfies every password complexity rule while still being uniformly shuffled.
export function randomPassword(length = 12): string {
  if (length < 4) {
    throw new RangeError('Password length must be at least 4');
  }
  const characters = [
    PASSWORD_LETTERS_LOWER[randomIndex(PASSWORD_LETTERS_LOWER.length)],
    PASSWORD_LETTERS_UPPER[randomIndex(PASSWORD_LETTERS_UPPER.length)],
    PASSWORD_DIGITS[randomIndex(PASSWORD_DIGITS.length)],
    PASSWORD_SYMBOLS[randomIndex(PASSWORD_SYMBOLS.length)]
  ];
  while (characters.length < length) {
    characters.push(PASSWORD_ALPHABET[randomIndex(PASSWORD_ALPHABET.length)]);
  }
  for (let index = characters.length - 1; index > 0; index -= 1) {
    const swapIndex = randomIndex(index + 1);
    [characters[index], characters[swapIndex]] = [characters[swapIndex], characters[index]];
  }
  return characters.join('');
}
