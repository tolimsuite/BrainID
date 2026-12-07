import { getRouteApi } from '@tanstack/react-router';

import { SocialCallbackStatus } from './components/social-callback-status';
import { useSocialCallback } from './hooks/use-social-callback';

const callbackRouteApi = getRouteApi('/passport/callback/$provider');

export function SocialCallbackPage() {
  const { provider } = callbackRouteApi.useParams();
  const search = callbackRouteApi.useSearch();
  const { failed, retrySearch } = useSocialCallback(provider, search);

  return <SocialCallbackStatus failed={failed} retrySearch={retrySearch} />;
}
