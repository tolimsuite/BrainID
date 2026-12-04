import { PasswordPolicyApi, type PasswordPolicy } from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const passwordPolicyApi = new PasswordPolicyApi(undefined, '', authClient.http);

export async function fetchPasswordPolicy(): Promise<PasswordPolicy | null> {
  const policy = unwrap(
    (await passwordPolicyApi.getConfigPasswordpolicyGet({ currentUser: {} })).data
  );
  return policy ?? null;
}

export async function updatePasswordPolicy(policy: PasswordPolicy): Promise<void> {
  unwrap(
    (
      await passwordPolicyApi.putConfigPasswordpolicyUpdate({
        currentUser: {},
        passwordPolicy: policy
      })
    ).data
  );
}
