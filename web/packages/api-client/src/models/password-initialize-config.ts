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
 * Password initialization configuration
 */
export interface PasswordInitializeConfig {
    /**
     * Enable notification
     */
    'enableNotice'?: boolean;
    /**
     * Message channel
     */
    'noticeChannels'?: Array<PasswordInitializeConfigNoticeChannelsEnum>;
}

export const PasswordInitializeConfigNoticeChannelsEnum = {
    Mail: 'mail',
    Sms: 'sms',
} as const;

export type PasswordInitializeConfigNoticeChannelsEnum = typeof PasswordInitializeConfigNoticeChannelsEnum[keyof typeof PasswordInitializeConfigNoticeChannelsEnum];
