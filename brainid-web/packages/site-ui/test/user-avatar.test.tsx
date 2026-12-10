import { cleanup, render } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import { UserAvatar } from '../src/components/user-avatar';

afterEach(cleanup);

describe('UserAvatar', () => {
  it('renders the first letter of the username when there is no avatar url', () => {
    const { container, getByText } = render(<UserAvatar username="admin" />);

    expect(getByText('A')).toBeDefined();
    expect(container.querySelector('.ant-avatar-sm')).not.toBeNull();
    expect(container.querySelector('img')).toBeNull();
  });

  it('renders the avatar image when a url is provided', () => {
    const { container } = render(
      <UserAvatar username="admin" avatar="https://example.com/avatar.png" />
    );

    expect(container.querySelector('img')?.getAttribute('src')).toBe(
      'https://example.com/avatar.png'
    );
  });

  it('supports square shapes', () => {
    const { container } = render(<UserAvatar username="admin" shape="square" />);

    expect(container.querySelector('.ant-avatar-square')).not.toBeNull();
  });
});
