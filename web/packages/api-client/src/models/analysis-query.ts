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
 * Statistics query parameters
 */
export interface AnalysisQuery {
    /**
     * End date
     */
    'endTime': string;
    /**
     * Start date
     */
    'startTime': string;
    'timeInterval'?: AnalysisQueryTimeIntervalEnum;
}

export const AnalysisQueryTimeIntervalEnum = {
    Hour: 'HOUR',
    Day: 'DAY',
    Month: 'MONTH',
} as const;

export type AnalysisQueryTimeIntervalEnum = typeof AnalysisQueryTimeIntervalEnum[keyof typeof AnalysisQueryTimeIntervalEnum];
