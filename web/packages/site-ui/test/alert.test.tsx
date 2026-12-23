import { cleanup, render } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import { Alert } from '../src/components/alert';

afterEach(cleanup);

describe('Alert', () => {
  it('renders the standard antd types', () => {
    const { container } = render(<Alert type="warning" message="Careful" />);

    const alert = container.querySelector('.ant-alert');
    expect(alert?.className).toContain('ant-alert-warning');
  });

  it('renders message and description', () => {
    const { getByText } = render(
      <Alert type="info" message="Title" description="Details" />
    );

    expect(getByText('Title')).toBeDefined();
    expect(getByText('Details')).toBeDefined();
  });

  it('renders the grey variant with the custom class applied', () => {
    const { container } = render(<Alert type="grey" message="Hint" className="custom-alert" />);

    const alert = container.querySelector('.ant-alert');
    expect(alert).not.toBeNull();
    expect(alert?.className).toContain('custom-alert');
    expect(alert?.className).toContain('ant-alert');
  });

  it('keeps incoming style overrides for the grey variant', () => {
    const { container } = render(
      <Alert type="grey" message="Hint" style={{ marginTop: 8 }} />
    );

    const alert = container.querySelector<HTMLElement>('.ant-alert');
    expect(alert?.style.marginTop).toBe('8px');
  });

  it('passes ordinary alert props through', () => {
    const { container } = render(<Alert type="success" message="Done" showIcon />);

    expect(container.querySelector('.ant-alert-icon')).not.toBeNull();
  });
});
