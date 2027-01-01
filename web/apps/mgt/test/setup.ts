import { MotionGlobalConfig } from '@brainid/site-motion';
import { act } from '@testing-library/react';
import { afterEach, vi } from 'vitest';

MotionGlobalConfig.skipAnimations = true;

afterEach(async () => {
  // Flush pending React scheduler work before Vitest tears down the jsdom environment.
  await act(async () => {
    await new Promise<void>((resolve) => setImmediate(() => resolve()));
    await new Promise<void>((resolve) => setTimeout(resolve, 0));
  });
});

vi.mock('../src/components/administrator-permission', async (importOriginal) => {
  const actual =
    await importOriginal<typeof import('../src/components/administrator-permission')>();
  return {
    ...actual,
    useAdministratorPermission: () => ({
      roles: [],
      permissions: ['*'],
      status: 'ready',
      loading: false,
      hasPermission: () => true
    })
  };
});

if (typeof globalThis.ResizeObserver === 'undefined') {
  globalThis.ResizeObserver = class {
    observe(): void {}

    unobserve(): void {}

    disconnect(): void {}
  } as unknown as typeof globalThis.ResizeObserver;
}

Object.defineProperty(window, 'matchMedia', {
  writable: true,
  value: (query: string) => ({
    matches: false,
    media: query,
    onchange: null,
    addListener: vi.fn(),
    removeListener: vi.fn(),
    addEventListener: vi.fn(),
    removeEventListener: vi.fn(),
    dispatchEvent: vi.fn()
  })
});

window.scrollTo = (() => {}) as typeof window.scrollTo;
