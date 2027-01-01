/* tslint:disable */
/* eslint-disable */
/**
 * BrainID
 * BrainID identity and authorization API
 *
 * The version of the OpenAPI document: 1.0.1.1+R2027
 *
 *
 * This file is part of the checked-in BrainID API client.
 * Do not edit the class manually.
 */


import type { Configuration } from '../configuration';
import type { AxiosPromise, AxiosInstance, RawAxiosRequestConfig } from 'axios';
import globalAxios from 'axios';
// Some imports not used depending on template conditions
// @ts-ignore
import { DUMMY_BASE_URL, assertParamExists, setApiKeyToObject, setBasicAuthToObject, setBearerAuthToObject, setOAuthToObject, setSearchParams, serializeDataIfNeeded, toPathString, createRequestFunction, replaceWithSerializableTypeIfNeeded } from '../common';
// @ts-ignore
import { BASE_PATH, COLLECTION_FORMATS, type RequestArgs, BaseAPI, RequiredError, operationServerMap } from '../base';
// @ts-ignore
import type { ApiRestResultListDictResult } from '../models';
// @ts-ignore
import type { ApiRestResultPageAuditListResult } from '../models';
// @ts-ignore
import type { Filter } from '../models';
// @ts-ignore
import type { Sort } from '../models';
/**
 * SystemAuditApi - axios parameter creator
 */
export const SystemAuditApiAxiosParamCreator = function (configuration?: Configuration) {
    return {
        /**
         * Get audit types
         * @param {string} userType
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        auditAuditGetAuditDict: async (userType: string, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'userType' is not null or undefined
            assertParamExists('auditAuditGetAuditDict', 'userType', userType)
            const localVarPath = `/apis/brainid.tolim.cn/v1/audit/types/{user_type}`
                .replace('{user_type}', encodeURIComponent(String(userType)));
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            localVarHeaderParameter['Accept'] = 'application/json';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
        /**
         * Query audit list
         * @param {string} userType UserType
         * @param {string} [username] Username
         * @param {Array<AuditAuditGetAuditListEventTypeEnum>} [eventType] Audit type
         * @param {AuditAuditGetAuditListEventStatusEnum} [eventStatus] Event status
         * @param {string} [startEventTime] Event start time
         * @param {string} [endEventTime] Event end time
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        auditAuditGetAuditList: async (userType: string, username?: string, eventType?: Array<AuditAuditGetAuditListEventTypeEnum>, eventStatus?: AuditAuditGetAuditListEventStatusEnum, startEventTime?: string, endEventTime?: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, options: RawAxiosRequestConfig = {}): Promise<RequestArgs> => {
            // verify required parameter 'userType' is not null or undefined
            assertParamExists('auditAuditGetAuditList', 'userType', userType)
            const localVarPath = `/apis/brainid.tolim.cn/v1/audit/list`;
            // use dummy base URL string because the URL constructor only accepts absolute URLs.
            const localVarUrlObj = new URL(localVarPath, DUMMY_BASE_URL);
            let baseOptions;
            if (configuration) {
                baseOptions = configuration.baseOptions;
            }

            const localVarRequestOptions = { method: 'GET', ...baseOptions, ...options};
            const localVarHeaderParameter = {} as any;
            const localVarQueryParameter = {} as any;

            if (username !== undefined) {
                localVarQueryParameter['username'] = username;
            }

            if (eventType) {
                localVarQueryParameter['eventType'] = eventType;
            }

            if (userType !== undefined) {
                localVarQueryParameter['userType'] = userType;
            }

            if (eventStatus !== undefined) {
                localVarQueryParameter['eventStatus'] = eventStatus;
            }

            if (startEventTime !== undefined) {
                localVarQueryParameter['startEventTime'] = (startEventTime as any instanceof Date) ?
                    (startEventTime as any).toISOString() :
                    startEventTime;
            }

            if (endEventTime !== undefined) {
                localVarQueryParameter['endEventTime'] = (endEventTime as any instanceof Date) ?
                    (endEventTime as any).toISOString() :
                    endEventTime;
            }

            if (current !== undefined) {
                localVarQueryParameter['current'] = current;
            }

            if (pageSize !== undefined) {
                localVarQueryParameter['pageSize'] = pageSize;
            }

            if (sorts) {
                localVarQueryParameter['sorts'] = sorts;
            }

            if (filters) {
                localVarQueryParameter['filters'] = filters;
            }

            localVarHeaderParameter['Accept'] = 'application/json';

            setSearchParams(localVarUrlObj, localVarQueryParameter);
            let headersFromBaseOptions = baseOptions && baseOptions.headers ? baseOptions.headers : {};
            localVarRequestOptions.headers = {...localVarHeaderParameter, ...headersFromBaseOptions, ...options.headers};

            return {
                url: toPathString(localVarUrlObj),
                options: localVarRequestOptions,
            };
        },
    }
};

/**
 * SystemAuditApi - functional programming interface
 */
export const SystemAuditApiFp = function(configuration?: Configuration) {
    const localVarAxiosParamCreator = SystemAuditApiAxiosParamCreator(configuration)
    return {
        /**
         * Get audit types
         * @param {string} userType
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async auditAuditGetAuditDict(userType: string, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultListDictResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.auditAuditGetAuditDict(userType, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAuditApi.auditAuditGetAuditDict']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
        /**
         * Query audit list
         * @param {string} userType UserType
         * @param {string} [username] Username
         * @param {Array<AuditAuditGetAuditListEventTypeEnum>} [eventType] Audit type
         * @param {AuditAuditGetAuditListEventStatusEnum} [eventStatus] Event status
         * @param {string} [startEventTime] Event start time
         * @param {string} [endEventTime] Event end time
         * @param {number} [current] Current page, defaults to the first page
         * @param {number} [pageSize] Page size, defaults to ten
         * @param {Array<Sort>} [sorts] Sort
         * @param {Array<Filter>} [filters] Filter
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        async auditAuditGetAuditList(userType: string, username?: string, eventType?: Array<AuditAuditGetAuditListEventTypeEnum>, eventStatus?: AuditAuditGetAuditListEventStatusEnum, startEventTime?: string, endEventTime?: string, current?: number, pageSize?: number, sorts?: Array<Sort>, filters?: Array<Filter>, options?: RawAxiosRequestConfig): Promise<(axios?: AxiosInstance, basePath?: string) => AxiosPromise<ApiRestResultPageAuditListResult>> {
            const localVarAxiosArgs = await localVarAxiosParamCreator.auditAuditGetAuditList(userType, username, eventType, eventStatus, startEventTime, endEventTime, current, pageSize, sorts, filters, options);
            const localVarOperationServerIndex = configuration?.serverIndex ?? 0;
            const localVarOperationServerBasePath = operationServerMap['SystemAuditApi.auditAuditGetAuditList']?.[localVarOperationServerIndex]?.url;
            return (axios, basePath) => createRequestFunction(localVarAxiosArgs, globalAxios, BASE_PATH, configuration)(axios, localVarOperationServerBasePath || basePath);
        },
    }
};

/**
 * SystemAuditApi - factory interface
 */
export const SystemAuditApiFactory = function (configuration?: Configuration, basePath?: string, axios?: AxiosInstance) {
    const localVarFp = SystemAuditApiFp(configuration)
    return {
        /**
         * Get audit types
         * @param {SystemAuditApiAuditAuditGetAuditDictRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        auditAuditGetAuditDict(requestParameters: SystemAuditApiAuditAuditGetAuditDictRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultListDictResult> {
            return localVarFp.auditAuditGetAuditDict(requestParameters.userType, options).then((request) => request(axios, basePath));
        },
        /**
         * Query audit list
         * @param {SystemAuditApiAuditAuditGetAuditListRequest} requestParameters Request parameters.
         * @param {*} [options] Override http request option.
         * @throws {RequiredError}
         */
        auditAuditGetAuditList(requestParameters: SystemAuditApiAuditAuditGetAuditListRequest, options?: RawAxiosRequestConfig): AxiosPromise<ApiRestResultPageAuditListResult> {
            return localVarFp.auditAuditGetAuditList(requestParameters.userType, requestParameters.username, requestParameters.eventType, requestParameters.eventStatus, requestParameters.startEventTime, requestParameters.endEventTime, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, options).then((request) => request(axios, basePath));
        },
    };
};

/**
 * Request parameters for auditAuditGetAuditDict operation in SystemAuditApi.
 */
export interface SystemAuditApiAuditAuditGetAuditDictRequest {
    readonly userType: string
}

/**
 * Request parameters for auditAuditGetAuditList operation in SystemAuditApi.
 */
export interface SystemAuditApiAuditAuditGetAuditListRequest {
    /**
     * UserType
     */
    readonly userType: string

    /**
     * Username
     */
    readonly username?: string

    /**
     * Audit type
     */
    readonly eventType?: Array<AuditAuditGetAuditListEventTypeEnum>

    /**
     * Event status
     */
    readonly eventStatus?: AuditAuditGetAuditListEventStatusEnum

    /**
     * Event start time
     */
    readonly startEventTime?: string

    /**
     * Event end time
     */
    readonly endEventTime?: string

    /**
     * Current page, defaults to the first page
     */
    readonly current?: number

    /**
     * Page size, defaults to ten
     */
    readonly pageSize?: number

    /**
     * Sort
     */
    readonly sorts?: Array<Sort>

    /**
     * Filter
     */
    readonly filters?: Array<Filter>
}

/**
 * SystemAuditApi - object-oriented interface
 */
export class SystemAuditApi extends BaseAPI {
    /**
     * Get audit types
     * @param {SystemAuditApiAuditAuditGetAuditDictRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public auditAuditGetAuditDict(requestParameters: SystemAuditApiAuditAuditGetAuditDictRequest, options?: RawAxiosRequestConfig) {
        return SystemAuditApiFp(this.configuration).auditAuditGetAuditDict(requestParameters.userType, options).then((request) => request(this.axios, this.basePath));
    }

    /**
     * Query audit list
     * @param {SystemAuditApiAuditAuditGetAuditListRequest} requestParameters Request parameters.
     * @param {*} [options] Override http request option.
     * @throws {RequiredError}
     */
    public auditAuditGetAuditList(requestParameters: SystemAuditApiAuditAuditGetAuditListRequest, options?: RawAxiosRequestConfig) {
        return SystemAuditApiFp(this.configuration).auditAuditGetAuditList(requestParameters.userType, requestParameters.username, requestParameters.eventType, requestParameters.eventStatus, requestParameters.startEventTime, requestParameters.endEventTime, requestParameters.current, requestParameters.pageSize, requestParameters.sorts, requestParameters.filters, options).then((request) => request(this.axios, this.basePath));
    }
}

export const AuditAuditGetAuditListEventTypeEnum = {
    BrainidEventLoginUc: 'brainid:event:login:uc',
    BrainidEventLoginMgt: 'brainid:event:login:mgt',
    BrainidEventLogoutUc: 'brainid:event:logout:uc',
    BrainidEventLogoutMgt: 'brainid:event:logout:mgt',
    BrainidEventSaveMfaConfiguration: 'brainid:event:save_mfa_configuration',
    BrainidEventCreateAuthenticationPolicy: 'brainid:event:create_authentication_policy',
    BrainidEventUpdateAuthenticationPolicy: 'brainid:event:update_authentication_policy',
    BrainidEventDeleteAuthenticationPolicy: 'brainid:event:delete_authentication_policy',
    BrainidEventEnableAuthenticationPolicy: 'brainid:event:enable_authentication_policy',
    BrainidEventDisableAuthenticationPolicy: 'brainid:event:disable_authentication_policy',
    BrainidEventAccountCreateOrganization: 'brainid:event:account:create_organization',
    BrainidEventAccountUpdateOrganization: 'brainid:event:account:update_organization',
    BrainidEventAccountDeleteOrganization: 'brainid:event:account:delete_organization',
    BrainidEventAccountMoveOrganization: 'brainid:event:account:move_organization',
    BrainidEventAccountCreateOrganizationMember: 'brainid:event:account:create_organization_member',
    BrainidEventAccountCreateUser: 'brainid:event:account:create_user',
    BrainidEventAccountUpdateUser: 'brainid:event:account:update_user',
    BrainidEventAccountDeleteUser: 'brainid:event:account:delete_user',
    BrainidEventAccountMergeUser: 'brainid:event:account:merge_user',
    BrainidEventAccountEnabledUser: 'brainid:event:account:enabled_user',
    BrainidEventAccountDisabledUser: 'brainid:event:account:disabled_user',
    BrainidEventAccountUserResign: 'brainid:event:account:user_resign',
    BrainidEventAccountUpdatePhone: 'brainid:event:account:update_phone',
    BrainidEventAccountUpdatePassword: 'brainid:event:account:update_password',
    BrainidEventAccountUnlockUser: 'brainid:event:account:unlock_user',
    BrainidEventAccountUpdateAccountInfo: 'brainid:event:account:update_account_info',
    BrainidEventAccountUpdatePassword2: 'brainid:event:account:update_password',
    BrainidEventAccountUpdatePhone2: 'brainid:event:account:update_phone',
    BrainidEventAccountUpdateEmail: 'brainid:event:account:update_email',
    BrainidEventAccountBindMaf: 'brainid:event:account:bind_maf',
    BrainidEventAccountUnbindMaf: 'brainid:event:account:unbind_maf',
    BrainidEventAccountBindIdpUser: 'brainid:event:account:bind_idp_user',
    BrainidEventAccountUnbindIdpUser: 'brainid:event:account:unbind_idp_user',
    BrainidEventAccountPrepareModifyPassword: 'brainid:event:account:prepare_modify_password',
    BrainidEventAccountPrepareModifyPhone: 'brainid:event:account:prepare_modify_phone',
    BrainidEventAccountPrepareModifyEmail: 'brainid:event:account:prepare_modify_email',
    BrainidEventAccountPrepareBindMfa: 'brainid:event:account:prepare_bind_mfa',
    BrainidEventAccountCreateUserGroup: 'brainid:event:account:create_user_group',
    BrainidEventAccountUpdateUserGroup: 'brainid:event:account:update_user_group',
    BrainidEventAccountDeleteUserGroup: 'brainid:event:account:delete_user_group',
    BrainidEventAccountAddUserGroupMember: 'brainid:event:account:add_user_group_member',
    BrainidEventAccountRemoveUserGroupMember: 'brainid:event:account:remove_user_group_member',
    BrainidEventAccountCreateUserDynamicGroup: 'brainid:event:account:create_user_dynamic_group',
    BrainidEventAccountUpdateUserDynamicGroup: 'brainid:event:account:update_user_dynamic_group',
    BrainidEventAccountDeleteUserDynamicGroup: 'brainid:event:account:delete_user_dynamic_group',
    BrainidEventAccountUpdateUserDynamicGroupFilterRule: 'brainid:event:account:update_user_dynamic_group:filter_rule',
    BrainidEventAccountCreateIdentityResource: 'brainid:event:account:create_identity_resource',
    BrainidEventAccountUpdateIdentityResource: 'brainid:event:account:update_identity_resource',
    BrainidEventAccountDeleteIdentityResource: 'brainid:event:account:delete_identity_resource',
    BrainidEventAccountEnableIdentityResource: 'brainid:event:account:enable_identity_resource',
    BrainidEventAccountDisableIdentityResource: 'brainid:event:account:disable_identity_resource',
    BrainidEventAccountIdentityResourceSync: 'brainid:event:account:identity_resource_sync',
    BrainidEventIdpAdd: 'brainid:event:idp_add',
    BrainidEventIdpUpdate: 'brainid:event:idp_update',
    BrainidEventIdpDelete: 'brainid:event:idp_delete',
    BrainidEventIdpEnabled: 'brainid:event:idp_enabled',
    BrainidEventIdpDisabled: 'brainid:event:idp_disabled',
    BrainidEventAppSso: 'brainid:event:app:sso',
    BrainidEventAppLogin: 'brainid:event:app:login',
    BrainidEventAppCreate: 'brainid:event:app:create',
    BrainidEventAppEnabled: 'brainid:event:app:enabled',
    BrainidEventAppDisabled: 'brainid:event:app:disabled',
    BrainidEventAppUpdate: 'brainid:event:app:update',
    BrainidEventAppSaveConfig: 'brainid:event:app:save:config',
    BrainidEventAppDelete: 'brainid:event:app:delete',
    BrainidEventAppAccessPolicy: 'brainid:event:app:access_policy',
    BrainidEventAppEnableAccessPolicy: 'brainid:event:app:enable_access_policy',
    BrainidEventAppDisableAccessPolicy: 'brainid:event:app:disable_access_policy',
    BrainidEventAppCancelAccessPolicy: 'brainid:event:app:cancel_access_policy',
    BrainidEventAppAddAppAccount: 'brainid:event:app:add_app_account',
    BrainidEventAppUpdateDefaultAppAccount: 'brainid:event:app:update_default_app_account',
    BrainidEventAppDeleteAppAccount: 'brainid:event:app:delete_app_account',
    BrainidEventAppSaveSsoConfig: 'brainid:event:app:save_sso_config',
    BrainidEventAppSaveAppPermissionResource: 'brainid:event:app:save_app_permission_resource',
    BrainidEventAppUpdateAppPermissionResource: 'brainid:event:app:update_app_permission_resource',
    BrainidEventAppDeleteAppPermissionResource: 'brainid:event:app:delete_app_permission_resource',
    BrainidEventAppEnableAppPermissionResource: 'brainid:event:app:enable_app_permission_resource',
    BrainidEventAppDisableAppPermissionResource: 'brainid:event:app:disable_app_permission_resource',
    BrainidEventAppDeleteUserIdpBind: 'brainid:event:app:delete_user_idp_bind',
    BrainidEventAppSaveAppPermissionRole: 'brainid:event:app:save_app_permission_role',
    BrainidEventAppUpdateAppPermissionRole: 'brainid:event:app:update_app_permission_role',
    BrainidEventAppDeleteAppPermissionRole: 'brainid:event:app:delete_app_permission_role',
    BrainidEventSettingSaveSecurityBasic: 'brainid:event:setting:save_security_basic',
    BrainidEventSettingSaveSecurityPolicy: 'brainid:event:setting:save_security_policy',
    BrainidEventSettingSavePasswordPolicy: 'brainid:event:setting:save_password_policy',
    BrainidEventSettingUpdatePasswordPolicy: 'brainid:event:setting:update_password_policy',
    BrainidEventSettingDeletePasswordPolicy: 'brainid:event:setting:delete_password_policy',
    BrainidEventSettingEnablePasswordPolicy: 'brainid:event:setting:enable_password_policy',
    BrainidEventSettingDisablePasswordPolicy: 'brainid:event:setting:disable_password_policy',
    BrainidEventSettingSortPasswordPolicy: 'brainid:event:setting:sort_password_policy',
    BrainidEventSettingAddAdministrator: 'brainid:event:setting:add_administrator',
    BrainidEventSettingUpdateAdministrator: 'brainid:event:setting:update_administrator',
    BrainidEventSettingDeleteAdministrator: 'brainid:event:setting:delete_administrator',
    BrainidEventSettingEnableAdministrator: 'brainid:event:setting:enable_administrator',
    BrainidEventSettingDisableAdministrator: 'brainid:event:setting:disable_administrator',
    BrainidEventSettingResetAdministratorPassword: 'brainid:event:setting:reset_administrator_password',
    BrainidEventSettingAddAdministratorRole: 'brainid:event:setting:add_administrator_role',
    BrainidEventSettingUpdateAdministratorRole: 'brainid:event:setting:update_administrator_role',
    BrainidEventSettingDeleteAdministratorRole: 'brainid:event:setting:delete_administrator_role',
    BrainidEventSettingEnableAdministratorRole: 'brainid:event:setting:enable_administrator_role',
    BrainidEventSettingDisableAdministratorRole: 'brainid:event:setting:disable_administrator_role',
    BrainidEventSettingAssignAdministratorRoles: 'brainid:event:setting:assign_administrator_roles',
    BrainidEventSettingSaveMailTemplate: 'brainid:event:setting:save_mail_template',
    BrainidEventSettingSaveMailService: 'brainid:event:setting:save_mail_service',
    BrainidEventSettingOffMailService: 'brainid:event:setting:off_mail_service',
    BrainidEventSettingSaveSmsVerifyService: 'brainid:event:setting:save_sms_verify_service',
    BrainidEventSettingOffSmsVerifyService: 'brainid:event:setting:off_sms_verify_service',
    BrainidEventSettingSaveGeoipService: 'brainid:event:setting:save_geoip_service',
    BrainidEventSettingOffGeoipService: 'brainid:event:setting:off_geoip_service',
    BrainidEventSettingSaveStorageService: 'brainid:event:setting:save_storage_service',
    BrainidEventSettingOffStorageService: 'brainid:event:setting:off_storage_service',
    BrainidEventSettingUpdateSystemUiConfig: 'brainid:event:setting:update_system_ui_config',
    BrainidEventSettingRestoreSystemUiConfig: 'brainid:event:setting:restore_system_ui_config',
    BrainidEventMonitorDownLineSession: 'brainid:event:monitor:down_line_session',
    BrainidEventAppGroupCreate: 'brainid:event:app_group:create',
    BrainidEventAppGroupUpdate: 'brainid:event:app_group:update',
    BrainidEventAppGroupDelete: 'brainid:event:app_group:delete',
    BrainidEventRemoveAppGroupAssociation: 'brainid:event:remove_app_group_association',
} as const;
export type AuditAuditGetAuditListEventTypeEnum = typeof AuditAuditGetAuditListEventTypeEnum[keyof typeof AuditAuditGetAuditListEventTypeEnum];
export const AuditAuditGetAuditListEventStatusEnum = {
    Success: 'success',
    Fail: 'fail',
} as const;
export type AuditAuditGetAuditListEventStatusEnum = typeof AuditAuditGetAuditListEventStatusEnum[keyof typeof AuditAuditGetAuditListEventStatusEnum];
