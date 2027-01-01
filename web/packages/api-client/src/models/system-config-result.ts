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


/**
 * System configuration response
 */
export interface SystemConfigResult {
    'name'?: string;
    'iconUrl'?: string;
    'defaultName'?: string;
    'defaultIconUrl'?: string;
    'usingDefaultIcon'?: boolean;
    'loginSubtitle'?: string;
    'loginBackground'?: SystemConfigResultLoginBackgroundEnum;
    'primaryColor'?: string;
    'footerText'?: string;
    'copyright'?: string;
    'themeMode'?: SystemConfigResultThemeModeEnum;
    'showFooter'?: boolean;
}

export const SystemConfigResultLoginBackgroundEnum = {
    Default: 'default',
    Warm: 'warm',
    Ocean: 'ocean',
    Forest: 'forest',
    Night: 'night',
} as const;

export type SystemConfigResultLoginBackgroundEnum = typeof SystemConfigResultLoginBackgroundEnum[keyof typeof SystemConfigResultLoginBackgroundEnum];

export const SystemConfigResultThemeModeEnum = {
    Light: 'light',
    Dark: 'dark',
    System: 'system',
} as const;

export type SystemConfigResultThemeModeEnum = typeof SystemConfigResultThemeModeEnum[keyof typeof SystemConfigResultThemeModeEnum];
