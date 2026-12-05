const MAX_AVATAR_BYTES = 2 * 1024 * 1024;
const ALLOWED_AVATAR_TYPES = new Set(['image/png', 'image/jpeg', 'image/webp']);

export function isValidAvatarFile(file: { type: string; size: number }): boolean {
  return ALLOWED_AVATAR_TYPES.has(file.type) && file.size > 0 && file.size <= MAX_AVATAR_BYTES;
}
