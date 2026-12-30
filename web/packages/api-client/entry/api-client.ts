// This file is part of the checked-in API client; keep it in sync with the OpenAPI contract.
import axios, { type AxiosInstance } from "axios";
import QueryString from "qs";

import {
  AccessCredentialsApi,
  AccessTokenControlApi,
  AccountApi,
  AppAccessPolicyApi,
  AppAccessRequestApi,
  AppAccountApi,
  AppCertificateApi,
  AppGroupManagementApi,
  AppManagementApi,
  AppTemplateApi,
  AuthenticationPolicyApi,
  CurrentSessionStatusApi,
  CurrentUserApi,
  CustomFieldApi,
  EmailTemplateApi,
  GeoIpDatabaseApi,
  IdentityProviderApi,
  IdentitySourceEventApi,
  IdentitySourceEventReceiveApi,
  IdentitySourceManagementApi,
  IdentitySourceSynchronizationApi,
  IntegrationApi,
  LoginConfigurationApi,
  MFAConfigurationApi,
  MailProviderApi,
  OrganizationApi,
  PasswordPolicyConfigurationApi,
  PasswordResetApi,
  PositionApi,
  PublicSecretApi,
  SecurityBasicSettingsApi,
  SecurityDefensePolicyApi,
  SessionManagementApi,
  SmsProviderApi,
  SmsTemplateApi,
  StatisticsApi,
  StorageConfigurationApi,
  StorageFilesApi,
  SystemAdministratorApi,
  SystemConfigurationApi,
  SystemAuditApi,
  UserGroupApi,
  UserManagementApi,
  UserProfileApi,
} from "../src/index.js";

export const apiBasePath = "/apis/brainid.tolim.cn/v1";

export interface BrainIdAxiosOptions {
  baseUrl?: string;
  getAccessToken?: () => string | null | undefined;
  getSessionToken?: () => string | null | undefined;
  withCredentials?: boolean;
}

const CSRF_COOKIE_NAME = "__Host-Csrf-Cookie-9gw1t3s3";
const CSRF_HEADER_NAME = "brainid-csrf";
const CSRF_METHODS = new Set(["post", "put", "patch", "delete"]);

function readCsrfCookie(): string | null {
  if (typeof document === "undefined") {
    return null;
  }
  let cookies: string;
  try {
    cookies = document.cookie;
  } catch {
    return null;
  }
  for (const cookie of cookies.split(";")) {
    const separator = cookie.indexOf("=");
    if (separator < 0 || cookie.slice(0, separator).trim() !== CSRF_COOKIE_NAME) {
      continue;
    }
    const value = cookie.slice(separator + 1).trim();
    return value || null;
  }
  return null;
}

function isSameOriginRequest(baseUrl: string): boolean {
  try {
    return new URL(baseUrl, document.location.href).origin === document.location.origin;
  } catch {
    return false;
  }
}

export function createBrainIdAxiosInstance(options: BrainIdAxiosOptions = {}): AxiosInstance {
  const instance = axios.create({
    baseURL: options.baseUrl ?? "",
    timeout: 30_000,
    withCredentials: options.withCredentials ?? false,
    paramsSerializer: (params) => QueryString.stringify(params, { arrayFormat: "repeat" })
  });
  instance.defaults.headers.common["X-Requested-With"] = "XMLHttpRequest";
  const getAccessToken = options.getAccessToken;
  if (getAccessToken) {
    instance.interceptors.request.use((config) => {
      const token = getAccessToken();
      if (token) {
        config.headers.set("Authorization", "Bearer " + token);
      }
      return config;
    });
  }
  const getSessionToken = options.getSessionToken;
  if (getSessionToken) {
    instance.interceptors.request.use((config) => {
      const token = getSessionToken();
      if (token) {
        config.headers.set("brainid-sso", token);
      }
      return config;
    });
  }
  instance.interceptors.request.use((config) => {
    if (typeof document === "undefined") {
      return config;
    }
    const method = (config.method ?? "get").toLowerCase();
    if (!CSRF_METHODS.has(method) || !config.url || !config.url.startsWith("/apis/")) {
      return config;
    }
    if (!isSameOriginRequest(config.baseURL ?? "")) {
      return config;
    }
    const token = readCsrfCookie();
    if (token) {
      config.headers.set(CSRF_HEADER_NAME, token);
    }
    return config;
  });
  return instance;
}

const defaultAxiosInstance = createBrainIdAxiosInstance();

export function createApiClient(axiosInstance: AxiosInstance = defaultAxiosInstance) {
  const baseURL = axiosInstance.defaults.baseURL ?? "";
  return {
    accessCredentials: new AccessCredentialsApi(undefined, baseURL, axiosInstance),
    accessTokenControl: new AccessTokenControlApi(undefined, baseURL, axiosInstance),
    account: new AccountApi(undefined, baseURL, axiosInstance),
    appAccessPolicy: new AppAccessPolicyApi(undefined, baseURL, axiosInstance),
    appAccessRequest: new AppAccessRequestApi(undefined, baseURL, axiosInstance),
    appAccount: new AppAccountApi(undefined, baseURL, axiosInstance),
    appCertificate: new AppCertificateApi(undefined, baseURL, axiosInstance),
    appGroupManagement: new AppGroupManagementApi(undefined, baseURL, axiosInstance),
    appManagement: new AppManagementApi(undefined, baseURL, axiosInstance),
    appTemplate: new AppTemplateApi(undefined, baseURL, axiosInstance),
    authenticationPolicy: new AuthenticationPolicyApi(undefined, baseURL, axiosInstance),
    currentSessionStatus: new CurrentSessionStatusApi(undefined, baseURL, axiosInstance),
    currentUser: new CurrentUserApi(undefined, baseURL, axiosInstance),
    customField: new CustomFieldApi(undefined, baseURL, axiosInstance),
    emailTemplate: new EmailTemplateApi(undefined, baseURL, axiosInstance),
    geoIpDatabase: new GeoIpDatabaseApi(undefined, baseURL, axiosInstance),
    identityProvider: new IdentityProviderApi(undefined, baseURL, axiosInstance),
    identitySourceEvent: new IdentitySourceEventApi(undefined, baseURL, axiosInstance),
    identitySourceEventReceive: new IdentitySourceEventReceiveApi(undefined, baseURL, axiosInstance),
    identitySourceManagement: new IdentitySourceManagementApi(undefined, baseURL, axiosInstance),
    identitySourceSynchronization: new IdentitySourceSynchronizationApi(undefined, baseURL, axiosInstance),
    integration: new IntegrationApi(undefined, baseURL, axiosInstance),
    loginConfiguration: new LoginConfigurationApi(undefined, baseURL, axiosInstance),
    mFAConfiguration: new MFAConfigurationApi(undefined, baseURL, axiosInstance),
    mailProvider: new MailProviderApi(undefined, baseURL, axiosInstance),
    organization: new OrganizationApi(undefined, baseURL, axiosInstance),
    passwordPolicyConfiguration: new PasswordPolicyConfigurationApi(undefined, baseURL, axiosInstance),
    passwordReset: new PasswordResetApi(undefined, baseURL, axiosInstance),
    position: new PositionApi(undefined, baseURL, axiosInstance),
    publicSecret: new PublicSecretApi(undefined, baseURL, axiosInstance),
    securityBasicSettings: new SecurityBasicSettingsApi(undefined, baseURL, axiosInstance),
    securityDefensePolicy: new SecurityDefensePolicyApi(undefined, baseURL, axiosInstance),
    sessionManagement: new SessionManagementApi(undefined, baseURL, axiosInstance),
    smsProvider: new SmsProviderApi(undefined, baseURL, axiosInstance),
    smsTemplate: new SmsTemplateApi(undefined, baseURL, axiosInstance),
    statistics: new StatisticsApi(undefined, baseURL, axiosInstance),
    storageConfiguration: new StorageConfigurationApi(undefined, baseURL, axiosInstance),
    storageFiles: new StorageFilesApi(undefined, baseURL, axiosInstance),
    systemAdministrator: new SystemAdministratorApi(undefined, baseURL, axiosInstance),
    systemAudit: new SystemAuditApi(undefined, baseURL, axiosInstance),
    systemConfiguration: new SystemConfigurationApi(undefined, baseURL, axiosInstance),
    userGroup: new UserGroupApi(undefined, baseURL, axiosInstance),
    userManagement: new UserManagementApi(undefined, baseURL, axiosInstance),
    userProfile: new UserProfileApi(undefined, baseURL, axiosInstance),
  };
}

export type ApiClient = ReturnType<typeof createApiClient>;

export const apiClient = createApiClient();

export { defaultAxiosInstance as axiosInstance };
