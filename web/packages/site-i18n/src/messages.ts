import type { MessageTree, Messages } from './types';

export function flattenMessages(tree: MessageTree, prefix = ''): Messages {
  const result: Messages = {};
  for (const [key, value] of Object.entries(tree)) {
    const path = prefix ? `${prefix}.${key}` : key;
    if (typeof value === 'string') {
      result[path] = value;
    } else {
      Object.assign(result, flattenMessages(value, path));
    }
  }
  return result;
}
