import { LdapContextApi, type LdapContext } from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const ldapContextApi = new LdapContextApi(undefined, '', authClient.http);

export async function fetchLdapContext(): Promise<LdapContext | null> {
  const context = unwrap((await ldapContextApi.getConfigLdapcontextGet({ currentUser: {} })).data);
  return context ?? null;
}

export async function updateLdapContext(context: LdapContext): Promise<void> {
  unwrap(
    (
      await ldapContextApi.putConfigLdapcontextUpdate({
        currentUser: {},
        ldapContext: context
      })
    ).data
  );
}

export async function testLdapContext(): Promise<void> {
  unwrap((await ldapContextApi.postConfigLdapcontextTest({ currentUser: {} })).data);
}
