import type { ReactElement } from 'react';

import type { MfaMethod } from '../data';

interface MethodIconProps {
  method: MfaMethod;
}

const METHOD_ICON_SRC: Record<MfaMethod, string> = {
  SMS: '/ui-assets/mfa/sms.svg',
  EMAIL: '/ui-assets/mfa/email.svg',
  OTP: '/ui-assets/mfa/otp.svg',
  FACE: '/ui-assets/mfa/face.svg',
  FINGERPRINT: '/ui-assets/mfa/fingerprint.svg'
};

export const MethodIcon = ({ method }: MethodIconProps): ReactElement => (
  <img
    src={METHOD_ICON_SRC[method]}
    alt=""
    aria-hidden="true"
    draggable={false}
  />
);

export default MethodIcon;
