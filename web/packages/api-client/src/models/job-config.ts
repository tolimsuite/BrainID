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
 * Job configuration
 */
export interface JobConfig {
    'dayOfWeek': Array<JobConfigDayOfWeekEnum>;
    'mode': JobConfigModeEnum;
    'value': string;
}

export const JobConfigDayOfWeekEnum = {
    Always: 'always',
    Monday: 'monday',
    Tuesday: 'tuesday',
    Wednesday: 'wednesday',
    Thursday: 'thursday',
    Friday: 'friday',
    Saturday: 'saturday',
    Sunday: 'sunday',
} as const;

export type JobConfigDayOfWeekEnum = typeof JobConfigDayOfWeekEnum[keyof typeof JobConfigDayOfWeekEnum];
export const JobConfigModeEnum = {
    Period: 'period',
    Timed: 'timed',
} as const;

export type JobConfigModeEnum = typeof JobConfigModeEnum[keyof typeof JobConfigModeEnum];
