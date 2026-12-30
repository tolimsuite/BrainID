import { apiClient } from '@brainid/api-client';
import type {
  CustomFieldCreateParam,
  CustomFieldResult,
  CustomFieldUpdateParam
} from '@brainid/api-client';

import type { CustomFieldListQuery } from './data';

export async function getCustomFieldList(
  query: CustomFieldListQuery = {}
): Promise<{ list: CustomFieldResult[]; total: number }> {
  const { data } = await apiClient.customField.mgtCustomFieldGetCustomFieldList({
    current: query.current,
    pageSize: query.pageSize,
    scope: query.scope,
    enabled: query.enabled,
    keyword: query.keyword
  });
  return data.success && data.result
    ? { list: data.result.list ?? [], total: data.result.pagination?.total ?? 0 }
    : { list: [], total: 0 };
}

export async function getCustomField(id: string): Promise<CustomFieldResult | undefined> {
  const { data } = await apiClient.customField.mgtCustomFieldGetCustomField({ id });
  return data.success ? data.result : undefined;
}

export async function createCustomField(param: CustomFieldCreateParam) {
  const { data } = await apiClient.customField.mgtCustomFieldCreateCustomField({
    customFieldCreateParam: param
  });
  return data;
}

export async function updateCustomField(param: CustomFieldUpdateParam) {
  const { data } = await apiClient.customField.mgtCustomFieldUpdateCustomField({
    customFieldUpdateParam: param
  });
  return data;
}

export async function deleteCustomField(id: string) {
  const { data } = await apiClient.customField.mgtCustomFieldDeleteCustomField({ id });
  return data;
}

export async function enableCustomField(id: string) {
  const { data } = await apiClient.customField.mgtCustomFieldEnableCustomField({ id });
  return data;
}

export async function disableCustomField(id: string) {
  const { data } = await apiClient.customField.mgtCustomFieldDisableCustomField({ id });
  return data;
}
