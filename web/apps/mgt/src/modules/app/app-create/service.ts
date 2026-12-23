import { apiClient } from '@brainid/api-client';
import type { AppCreateParam } from '@brainid/api-client';

import type { ListTemplate } from './data';

export interface TemplateListQuery {
  name?: string;
}

export async function getAppTemplateList(
  query: TemplateListQuery = {}
): Promise<{ list: ListTemplate[]; total: number }> {
  const { data } = await apiClient.appTemplate.mgtAppTemplateGetAppTemplateList({
    name: query.name
  });
  return {
    list: (data.success && Array.isArray(data.result) ? data.result : []) as ListTemplate[],
    total: Array.isArray(data.result) ? data.result.length : 0
  };
}

export async function createApp(
  params: AppCreateParam
): Promise<{ success?: boolean; result?: { id?: string } }> {
  const { data } = await apiClient.appManagement.mgtAppCreateApp({
    appCreateParam: params
  });
  return data;
}
