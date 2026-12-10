import type { FooterProps as ProFooterProps } from '@ant-design/pro-components';
import { DefaultFooter } from '@ant-design/pro-components';
import type { ReactElement } from 'react';

export interface FooterProps extends ProFooterProps {
  copyrightHolder?: string;
  copyrightSince?: number;
}

export const Footer = ({
  copyrightHolder = 'BrainID',
  copyrightSince = 2022,
  links = [],
  ...props
}: FooterProps): ReactElement => {
  const currentYear = new Date().getFullYear();

  return (
    <DefaultFooter
      style={{ backgroundColor: 'transparent' }}
      copyright={`Copyright ${copyrightSince}-${currentYear} ${copyrightHolder}`}
      links={links}
      {...props}
    />
  );
};

export default Footer;
