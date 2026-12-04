import { authClient } from './client';

export async function redirectWithCongress(target: string): Promise<void> {
  const congress = await authClient.createCongress();
  const redirect = new URL(target);
  redirect.searchParams.set('congress', congress);
  window.location.assign(redirect.toString());
}
