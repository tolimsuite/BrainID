import {
  DataPoliciesApi,
  type DataPolicyCreateRequest,
  type DataPolicyFetchQuery,
  type DataPolicyPageResponse,
  type DataPolicyUpdateRequest,
  type DataPolicyValidateRequest,
  type DataPolicyValidateResponse,
  type DataPolicyView
} from '@brainid/api-client';

import { authClient } from '../utils/client';

const dataPoliciesApi = new DataPoliciesApi(undefined, '', authClient.http);

export async function fetchDataPolicies(
  query: DataPolicyFetchQuery
): Promise<DataPolicyPageResponse> {
  return (await dataPoliciesApi.getPermissionsDataPoliciesFetch({ query, currentUser: {} })).data;
}

export async function createDataPolicy(request: DataPolicyCreateRequest): Promise<DataPolicyView> {
  return (
    await dataPoliciesApi.postPermissionsDataPoliciesAdd({
      currentUser: {},
      dataPolicyCreateRequest: request
    })
  ).data;
}

export async function updateDataPolicy(request: DataPolicyUpdateRequest): Promise<DataPolicyView> {
  return (
    await dataPoliciesApi.putPermissionsDataPoliciesUpdate({
      currentUser: {},
      dataPolicyUpdateRequest: request
    })
  ).data;
}

export async function deleteDataPolicies(ids: string[]): Promise<void> {
  await dataPoliciesApi.deletePermissionsDataPoliciesDelete({
    request: { ids },
    currentUser: {}
  });
}

export async function validateDataPolicy(
  request: DataPolicyValidateRequest
): Promise<DataPolicyValidateResponse> {
  return (
    await dataPoliciesApi.postPermissionsDataPoliciesValidate({
      currentUser: {},
      dataPolicyValidateRequest: request
    })
  ).data;
}
