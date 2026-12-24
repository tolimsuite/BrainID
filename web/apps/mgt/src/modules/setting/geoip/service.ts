import { apiClient } from '@brainid/api-client';
import type { ApiRestResultBoolean, GeoIpProviderResult, GeoIpProviderSaveParam } from '@brainid/api-client';

export async function getGeoIpConfig(): Promise<GeoIpProviderResult | undefined> {
  const { data } = await apiClient.geoIpDatabase.mgtGeoIpLibraryGetGeoIpLibrary();
  return data.success ? data.result : undefined;
}

export async function saveGeoIpConfig(
  params: GeoIpProviderSaveParam
): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.geoIpDatabase.mgtGeoIpLibrarySaveGeoIpLibrary({
    geoIpProviderSaveParam: params
  });
  return data;
}

export async function disableGeoIpConfig(): Promise<ApiRestResultBoolean> {
  const { data } = await apiClient.geoIpDatabase.mgtGeoIpLibraryDisableGeoIpLibrary();
  return data;
}
