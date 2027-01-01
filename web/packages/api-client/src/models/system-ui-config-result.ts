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
 * System UI configuration response
 */
export interface SystemUiConfigResult {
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
    'loginBackground'?: SystemUiConfigResultLoginBackgroundEnum;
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
    'themeMode'?: SystemUiConfigResultThemeModeEnum;
}

export const SystemUiConfigResultLoginBackgroundEnum = {
    Default: 'default',
    Warm: 'warm',
    Ocean: 'ocean',
    Forest: 'forest',
    Night: 'night',
} as const;

export type SystemUiConfigResultLoginBackgroundEnum = typeof SystemUiConfigResultLoginBackgroundEnum[keyof typeof SystemUiConfigResultLoginBackgroundEnum];

export const SystemUiConfigResultThemeModeEnum = {
    Light: 'light',
    Dark: 'dark',
    System: 'system',
} as const;

export type SystemUiConfigResultThemeModeEnum = typeof SystemUiConfigResultThemeModeEnum[keyof typeof SystemUiConfigResultThemeModeEnum];
