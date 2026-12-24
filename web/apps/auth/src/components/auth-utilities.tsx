import { ThemeToggle } from '@brainid/site-ui';
import type { ReactElement } from 'react';

import { LocaleSwitch } from './locale-switch';

export interface AuthUtilitiesProps {
  className?: string;
}

export const AuthUtilities = ({ className }: AuthUtilitiesProps): ReactElement => (
  <div className={className ? `brainid-auth-utility ${className}` : 'brainid-auth-utility'}>
    <ThemeToggle />
    <LocaleSwitch />
  </div>
);
