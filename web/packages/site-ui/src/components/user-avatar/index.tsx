import { Avatar, Image, theme } from 'antd';
import type { AvatarSize } from 'antd/es/avatar/AvatarContext';
import type { ReactElement } from 'react';

import { FALLBACK_AVATAR } from './fallback-avatar';

export interface UserAvatarProps {
  avatar?: string;
  username: string;
  size?: AvatarSize;
  shape?: 'circle' | 'square';
}

export const UserAvatar = ({
  avatar,
  username,
  size = 'small',
  shape = 'circle'
}: UserAvatarProps): ReactElement => {
  const { token } = theme.useToken();

  if (avatar) {
    return (
      <Avatar
        size={size}
        shape={shape}
        src={<Image placeholder src={avatar} fallback={FALLBACK_AVATAR} />}
      />
    );
  }

  return (
    <Avatar
      style={{
        color: token.colorPrimaryText,
        backgroundColor: token.colorPrimaryBg,
        verticalAlign: 'middle'
      }}
      size={size}
      shape={shape}
      gap={1}
    >
      {username.substring(0, 1).toLocaleUpperCase()}
    </Avatar>
  );
};

export default UserAvatar;
