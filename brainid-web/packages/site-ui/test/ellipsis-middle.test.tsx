import { cleanup, render } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import { EllipsisMiddle } from '../src/components/ellipsis-middle';

afterEach(cleanup);

describe('EllipsisMiddle', () => {
  it('renders the leading text and keeps the suffix', () => {
    const { container } = render(<EllipsisMiddle text="ABCDEFGHIJ" suffixCount={4} />);

    expect(container.textContent).toContain('ABCDEF');
    expect(container.textContent).toContain('GHIJ');
  });

  it('makes the text copyable when there is leading text', () => {
    const { container } = render(<EllipsisMiddle text="ABCDEFGHIJ" suffixCount={4} />);

    expect(container.querySelector('.ant-typography-copy')).not.toBeNull();
  });

  it('falls back to a dash when the leading text is empty', () => {
    const { getByText, container } = render(<EllipsisMiddle text="    " suffixCount={2} />);

    expect(getByText('-')).toBeDefined();
    expect(container.querySelector('.ant-typography-copy')).toBeNull();
  });
});
