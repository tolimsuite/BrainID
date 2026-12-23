import { useTranslation } from '@brainid/site-i18n/react';
import type { ReactElement } from 'react';

import { AppProtocolType } from '../../../app-list/data';
import type { GetApp } from '../../data';
import FormProtocolConfig from './form-protocol-config';
import CasProtocolConfig from './cas-protocol-config';
import JwtProtocolConfig from './jwt-protocol-config';
import OidcProtocolConfig from './oidc-protocol-config';
import SamlProtocolConfig from './saml-protocol-config';

export interface AppProtocolProps {
  app: GetApp;
}

export const AppProtocol = ({ app }: AppProtocolProps): ReactElement | null => {
  const t = useTranslation();
  void t;
  const protocol = app.protocol?.toLowerCase();
  if (protocol === AppProtocolType.jwt) {
    return <JwtProtocolConfig app={app} />;
  }
  if (protocol === AppProtocolType.oidc) {
    return <OidcProtocolConfig app={app} />;
  }
  if (protocol === AppProtocolType.form) {
    return <FormProtocolConfig app={app} />;
  }
  if (protocol === AppProtocolType.cas) {
    return <CasProtocolConfig app={app} />;
  }
  if (protocol === AppProtocolType.saml) {
    return <SamlProtocolConfig app={app} />;
  }
  return null;
};

export default AppProtocol;
