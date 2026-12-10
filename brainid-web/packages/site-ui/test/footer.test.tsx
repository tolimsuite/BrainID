import { cleanup, render } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import { Footer } from '../src/components/footer';

afterEach(cleanup);

describe('Footer', () => {
  it('renders the default copyright with the current year', () => {
    const { getByText } = render(<Footer />);

    expect(getByText(`Copyright 2022-${new Date().getFullYear()} BrainID`)).toBeDefined();
  });

  it('accepts a custom holder and starting year', () => {
    const { getByText } = render(<Footer copyrightHolder="Acme" copyrightSince={2020} />);

    expect(getByText(`Copyright 2020-${new Date().getFullYear()} Acme`)).toBeDefined();
  });

  it('renders the provided links', () => {
    const { getByText } = render(
      <Footer
        links={[{ key: 'docs', title: '使用文档', href: 'https://example.com/docs', blankTarget: true }]}
      />
    );

    const link = getByText('使用文档');
    expect(link.closest('a')?.getAttribute('href')).toBe('https://example.com/docs');
  });

  it('lets callers override the copyright through props', () => {
    const { getByText } = render(<Footer copyright="Custom notice" />);

    expect(getByText('Custom notice')).toBeDefined();
  });
});
