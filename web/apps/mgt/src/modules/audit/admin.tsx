import type { ReactElement } from 'react';

import AuditTable from './audit-table';
import { UserType } from './data';

export const Admin = (): ReactElement => (
  <AuditTable userType={UserType.admin} hideUsernameSearch />
);

export default Admin;
