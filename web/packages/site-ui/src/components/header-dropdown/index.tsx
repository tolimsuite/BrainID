import { Dropdown } from 'antd';
import type { DropDownProps } from 'antd/es/dropdown';
import { createStyles } from 'antd-style';
import classNames from 'classnames';
import type { FC } from 'react';

export type HeaderDropdownProps = {
  overlayClassName?: string;
  placement?: 'bottomLeft' | 'bottomRight' | 'topLeft' | 'topCenter' | 'topRight' | 'bottomCenter';
} & Omit<DropDownProps, 'overlay' | 'overlayClassName' | 'placement' | 'classNames'>;

const useStyles = createStyles(({ token, css }) => ({
  root: css({
    [`@media screen and (max-width: ${token.screenXS})`]: {
      width: '100%'
    }
  })
}));

const HeaderDropdown: FC<HeaderDropdownProps> = ({ overlayClassName, ...restProps }) => {
  const { styles } = useStyles();

  return (
    <Dropdown classNames={{ root: classNames(styles.root, overlayClassName) }} {...restProps} />
  );
};

export default HeaderDropdown;
