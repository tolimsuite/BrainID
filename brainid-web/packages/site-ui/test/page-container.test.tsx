import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { PageContainer } from '../src/components/page-container';

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

describe('PageContainer', () => {
  it('renders the page title, extra actions, and content', () => {
    const { container } = render(
      <PageContainer title="应用管理" extra={<button type="button">新建</button>}>
        <div>page content</div>
      </PageContainer>
    );

    expect(screen.getByText('应用管理')).toBeDefined();
    expect(screen.getByRole('button', { name: '新建' })).toBeDefined();
    expect(screen.getByText('page content')).toBeDefined();
    expect(container.querySelector('.ant-page-header')).not.toBeNull();
  });

  it('renders a ghost header by default', () => {
    const { container } = render(<PageContainer title="应用管理" />);

    expect(container.querySelector('.ant-page-header-ghost')).not.toBeNull();
  });

  it('renders a back button that calls the provided handler', () => {
    const onBack = vi.fn();
    render(<PageContainer title="应用管理" showBack onBack={onBack} />);

    fireEvent.click(screen.getByRole('img', { name: 'arrow-left' }));

    expect(onBack).toHaveBeenCalledTimes(1);
  });

  it('falls back to browser history for the back button', () => {
    const back = vi.spyOn(window.history, 'back').mockImplementation(() => {});
    render(<PageContainer title="应用管理" showBack />);

    fireEvent.click(screen.getByRole('img', { name: 'arrow-left' }));

    expect(back).toHaveBeenCalledTimes(1);
  });
});
