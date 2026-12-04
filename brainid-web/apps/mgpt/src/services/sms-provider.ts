import { SmsProvidersApi, type SmsProvider } from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const smsProvidersApi = new SmsProvidersApi(undefined, '', authClient.http);

export async function fetchSmsProvider(): Promise<SmsProvider | null> {
  const provider = unwrap(
    (await smsProvidersApi.getConfigSmsproviderGet({ currentUser: {} })).data
  );
  return provider ?? null;
}

export async function updateSmsProvider(provider: SmsProvider): Promise<void> {
  unwrap(
    (
      await smsProvidersApi.putConfigSmsproviderUpdate({
        currentUser: {},
        smsProvider: provider
      })
    ).data
  );
}
