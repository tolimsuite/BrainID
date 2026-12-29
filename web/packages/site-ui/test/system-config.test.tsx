import { cleanup, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import {
  SystemConfigProvider,
  applySystemBranding,
  useSystemConfig
} from '../src/system-config';

function Probe() {
  const { name, iconUrl } = useSystemConfig();
  return <span>{`${name}|${iconUrl}`}</span>;
}

afterEach(() => {
  cleanup();
  document.title = '';
  document.head.innerHTML = '';
});

describe('SystemConfigProvider', () => {
  it('applies the loaded system name and favicon globally', async () => {
    const link = document.createElement('link');
    link.rel = 'icon';
    link.href = '/ui-assets/BrainID.svg';
    document.head.appendChild(link);
    const loader = vi.fn().mockResolvedValue({
      name: 'Acme ID',
      iconUrl: '/apis/brainid.tolim.cn/v1/system/icon?v=v1'
    });

    render(
      <SystemConfigProvider loader={loader}>
        <Probe />
      </SystemConfigProvider>
    );

    expect(await screen.findByText(/Acme ID/)).toBeDefined();
    await waitFor(() => {
      expect(document.title).toBe('Acme ID');
      expect(document.querySelector('link[rel="icon"]')?.getAttribute('href')).toBe(
        '/apis/brainid.tolim.cn/v1/system/icon?v=v1'
      );
    });
  });

  it('falls back to the default branding when loading fails', async () => {
    applySystemBranding({ name: 'BrainID', iconUrl: '/ui-assets/BrainID.svg' });
    const loader = vi.fn().mockRejectedValue(new Error('network'));
    render(
      <SystemConfigProvider loader={loader}>
        <Probe />
      </SystemConfigProvider>
    );
    expect(await screen.findByText('BrainID|/ui-assets/BrainID.svg')).toBeDefined();
  });
});
