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
 * System UI configuration save parameters
 */
export interface SystemUiConfigSaveParam {
    /**
     * Copyright text
     */
    'copyright'?: string;
    /**
     * Footer text
     */
    'footerText'?: string;
    /**
     * Login page background preset
     */
    'loginBackground'?: SystemUiConfigSaveParamLoginBackgroundEnum;
    /**
     * Login subtitle
     */
    'loginSubtitle'?: string;
    /**
     * Primary color
     */
    'primaryColor'?: string;
    /**
     * Whether to show the footer
     */
    'showFooter'?: boolean;
    /**
     * Theme mode
     */
    'themeMode'?: SystemUiConfigSaveParamThemeModeEnum;
}

export const SystemUiConfigSaveParamLoginBackgroundEnum = {
    Default: 'default',
    Warm: 'warm',
    Ocean: 'ocean',
    Forest: 'forest',
    Night: 'night',
} as const;

export type SystemUiConfigSaveParamLoginBackgroundEnum = typeof SystemUiConfigSaveParamLoginBackgroundEnum[keyof typeof SystemUiConfigSaveParamLoginBackgroundEnum];

export const SystemUiConfigSaveParamThemeModeEnum = {
    Light: 'light',
    Dark: 'dark',
    System: 'system',
} as const;

export type SystemUiConfigSaveParamThemeModeEnum = typeof SystemUiConfigSaveParamThemeModeEnum[keyof typeof SystemUiConfigSaveParamThemeModeEnum];
