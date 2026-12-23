import { Avatar, Image } from 'antd';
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
      style={{ color: '#f56a00', backgroundColor: '#fde3cf', verticalAlign: 'middle' }}
      size={size}
      shape={shape}
      gap={1}
    >
      {username.substring(0, 1).toLocaleUpperCase()}
    </Avatar>
  );
};

export default UserAvatar;
