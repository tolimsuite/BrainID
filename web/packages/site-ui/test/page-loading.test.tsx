import { cleanup, render } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import PageLoading from '../src/components/page-loading';

afterEach(cleanup);

describe('PageLoading', () => {
  it('renders the pro loading spinner', () => {
    const { container } = render(<PageLoading />);

    expect(container.querySelector('.ant-spin')).not.toBeNull();
  });
});
