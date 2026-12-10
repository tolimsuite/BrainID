import { cleanup, render } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import { Container } from '../src/components/container';

afterEach(cleanup);

describe('Container', () => {
  it('renders its children', () => {
    const { getByText } = render(<Container>content</Container>);

    expect(getByText('content')).toBeDefined();
  });

  it('defaults to a 1000px max width', () => {
    const { container } = render(<Container>content</Container>);

    const wrapper = container.querySelector<HTMLElement>('.brainid-container');
    expect(wrapper?.style.maxWidth).toBe('1000px');
  });

  it('accepts a numeric max width', () => {
    const { container } = render(<Container maxWidth={640}>content</Container>);

    const wrapper = container.querySelector<HTMLElement>('.brainid-container');
    expect(wrapper?.style.maxWidth).toBe('640px');
  });

  it('accepts a string max width', () => {
    const { container } = render(<Container maxWidth="80%">content</Container>);

    const wrapper = container.querySelector<HTMLElement>('.brainid-container');
    expect(wrapper?.style.maxWidth).toBe('80%');
  });
});
