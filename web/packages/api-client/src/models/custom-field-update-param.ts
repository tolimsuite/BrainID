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
 * Update custom field request
 */
export interface CustomFieldUpdateParam {
    /**
     * Custom field ID
     */
    'id': string;
    /**
     * Field label
     */
    'label'?: string;
    /**
     * Field type
     */
    'fieldType'?: CustomFieldUpdateParamFieldTypeEnum;
    /**
     * Required
     */
    'required'?: boolean;
    /**
     * Options
     */
    'options'?: Array<string>;
    /**
     * Enabled
     */
    'enabled'?: boolean;
    /**
     * Sort order
     */
    'sort'?: number;
    /**
     * Remark
     */
    'remark'?: string;
}

export const CustomFieldUpdateParamFieldTypeEnum = {
    Text: 'TEXT',
    Number: 'NUMBER',
    Date: 'DATE',
    Boolean: 'BOOLEAN',
    Select: 'SELECT',
} as const;

export type CustomFieldUpdateParamFieldTypeEnum = typeof CustomFieldUpdateParamFieldTypeEnum[keyof typeof CustomFieldUpdateParamFieldTypeEnum];
