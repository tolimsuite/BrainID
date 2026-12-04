import {
  SocialProvidersApi,
  type PageResultSocialProvider,
  type SocialProvider,
  type SocialProviderQuery
} from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const socialProvidersApi = new SocialProvidersApi(undefined, '', authClient.http);

export async function fetchSocialProviders(
  query: SocialProviderQuery
): Promise<PageResultSocialProvider> {
  return unwrap(
    (await socialProvidersApi.getConfigSocialsproviderFetch({ query, currentUser: {} })).data
  );
}

export async function fetchSocialProvider(id: string): Promise<SocialProvider> {
  return unwrap(
    (await socialProvidersApi.getConfigSocialsproviderGetById({ id, currentUser: {} })).data
  );
}

export async function createSocialProvider(provider: SocialProvider): Promise<void> {
  unwrap(
    (
      await socialProvidersApi.postConfigSocialsproviderAdd({
        currentUser: {},
        socialProvider: provider
      })
    ).data
  );
}

export async function updateSocialProvider(provider: SocialProvider): Promise<void> {
  unwrap(
    (
      await socialProvidersApi.putConfigSocialsproviderUpdate({
        currentUser: {},
        socialProvider: provider
      })
    ).data
  );
}

export async function deleteSocialProviders(ids: string[]): Promise<void> {
  unwrap(
    (await socialProvidersApi.deleteConfigSocialsproviderDelete({ ids, currentUser: {} })).data
  );
}
