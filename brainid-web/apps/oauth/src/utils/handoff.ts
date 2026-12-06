import type { BrainIdCongressAudience } from '@brainid/authentication';

import { authClient } from './client';

export async function redirectWithCongress(
  target: string,
  audience: BrainIdCongressAudience
): Promise<void> {
  const congress = await authClient.createCongress(audience);
  const redirect = new URL(target);
  redirect.searchParams.set('congress', congress);
  window.location.assign(redirect.toString());
}
