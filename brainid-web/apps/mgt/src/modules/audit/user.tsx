import type { ReactElement } from 'react';

import AuditTable from './audit-table';
import { UserType } from './data';

export const User = (): ReactElement => <AuditTable userType={UserType.user} />;

export default User;
