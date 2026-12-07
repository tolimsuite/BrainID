import { apiGet, unwrapPayload } from './http';

export interface AboutFeature {
  key: string;
  category: string;
}

export interface AboutRuntime {
  javaVersion: string;
  javaVendor: string;
  springBootVersion?: string;
  operatingSystem: string;
}

export interface AboutInfo {
  product: string;
  edition: string;
  version: string;
  apiVersion: string;
  runtime: AboutRuntime;
  features: AboutFeature[];
}

export async function fetchAbout(): Promise<AboutInfo> {
  return unwrapPayload<AboutInfo>(await apiGet<unknown>('/about'));
}
