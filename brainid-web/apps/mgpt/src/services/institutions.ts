import { InstitutionsApi, type InstitutionView } from '@brainid/api-client';
import { unwrap } from '@brainid/authentication';

import { authClient } from '../utils/client';

const institutionsApi = new InstitutionsApi(undefined, '', authClient.http);

export async function fetchInstitution(): Promise<InstitutionView> {
  return unwrap((await institutionsApi.getConfigInstitutionsGet({ currentUser: {} })).data);
}

export async function updateInstitution(institution: InstitutionView): Promise<void> {
  unwrap(
    (
      await institutionsApi.putConfigInstitutionsUpdate({
        currentUser: {},
        institutionView: institution
      })
    ).data
  );
}
