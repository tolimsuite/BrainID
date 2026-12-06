import type { BrainIdSession } from '@brainid/authentication';
import { createBrainIdAxiosInstance } from '@brainid/api-client';

import { API_PREFIX } from './api-path';
import { MGPT_SESSION_KEY } from './session-storage';

export const IMPERSONATION_CONSUME_PATH = `${API_PREFIX}/impersonation/consume`;

export interface ImpersonationConsumption {
  token: string;
  type: string;
  expiresIn: number;
  targetUserId: string;
  username: string;
  displayName: string;
  actorId: string;
  reason: string;
}

export function buildImpersonationSession(
  consumption: ImpersonationConsumption,
  now = Date.now()
): BrainIdSession {
  return {
    accessToken: consumption.token,
    type: consumption.type || 'Bearer',
    expiresAt: now + Math.max(consumption.expiresIn, 0) * 1000,
    authorities: [],
    user: {
      id: consumption.targetUserId,
      username: consumption.username,
      displayName: consumption.displayName
    }
  };
}

export async function consumeImpersonationTicket(
  ticket: string
): Promise<ImpersonationConsumption> {
  const client = createBrainIdAxiosInstance();
  const response = await client.post<ImpersonationConsumption>(IMPERSONATION_CONSUME_PATH, {
    ticket
  });
  return response.data;
}

export function storeImpersonationSession(session: BrainIdSession): void {
  sessionStorage.setItem(MGPT_SESSION_KEY, JSON.stringify(session));
}
