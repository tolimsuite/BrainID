import { afterEach, describe, expect, it, vi } from 'vitest';

import { downloadBlob } from '../src/download';

const originalCreate = URL.createObjectURL;
const originalRevoke = URL.revokeObjectURL;

function stubObjectUrls(): { create: ReturnType<typeof vi.fn>; revoke: ReturnType<typeof vi.fn> } {
  const create = vi.fn(() => 'blob:mock-url');
  const revoke = vi.fn();
  Object.defineProperty(URL, 'createObjectURL', { value: create, configurable: true, writable: true });
  Object.defineProperty(URL, 'revokeObjectURL', { value: revoke, configurable: true, writable: true });
  return { create, revoke };
}

afterEach(() => {
  Object.defineProperty(URL, 'createObjectURL', {
    value: originalCreate,
    configurable: true,
    writable: true
  });
  Object.defineProperty(URL, 'revokeObjectURL', {
    value: originalRevoke,
    configurable: true,
    writable: true
  });
  vi.restoreAllMocks();
});

describe('downloadBlob', () => {
  it('downloads the blob under the given name and revokes the object url', () => {
    const { create, revoke } = stubObjectUrls();
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});

    downloadBlob(new Blob(['content']), 'users.xlsx');

    expect(create).toHaveBeenCalledWith(expect.any(Blob));
    expect(click).toHaveBeenCalledTimes(1);
    expect(revoke).toHaveBeenCalledWith('blob:mock-url');
  });

  it('removes the temporary anchor from the document', () => {
    stubObjectUrls();
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});
    const anchor = document.querySelectorAll('a');

    downloadBlob(new Blob(['content']), 'export.csv');

    expect(click).toHaveBeenCalledTimes(1);
    expect(document.querySelectorAll('a')).toHaveLength(anchor.length);
  });
});
