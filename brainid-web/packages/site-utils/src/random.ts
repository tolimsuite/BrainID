export function randomString(length: number): string {
  if (length <= 0) {
    return '';
  }
  const rounds = Math.ceil(length / 10) + 1;
  let result = '';
  for (let index = 0; index < rounds; index += 1) {
    result += Math.random().toString(36).substring(2);
  }
  return result.substring(0, length);
}
