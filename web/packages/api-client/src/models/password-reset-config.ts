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
 * Password reset configuration
 */
export interface PasswordResetConfig {
    /**
     * Enable notification
     */
    'enableNotice'?: boolean;
    /**
     * Message channel
     */
    'noticeChannels'?: Array<PasswordResetConfigNoticeChannelsEnum>;
}

export const PasswordResetConfigNoticeChannelsEnum = {
    Mail: 'mail',
    Sms: 'sms',
} as const;

export type PasswordResetConfigNoticeChannelsEnum = typeof PasswordResetConfigNoticeChannelsEnum[keyof typeof PasswordResetConfigNoticeChannelsEnum];
