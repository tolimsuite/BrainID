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
 * Create custom field request
 */
export interface CustomFieldCreateParam {
    /**
     * Scope
     */
    'scope': CustomFieldCreateParamScopeEnum;
    /**
     * Field key
     */
    'key'?: string;
    /**
     * Field label
     */
    'label'?: string;
    /**
     * Field type
     */
    'fieldType': CustomFieldCreateParamFieldTypeEnum;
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

export const CustomFieldCreateParamScopeEnum = {
    User: 'USER',
    Organization: 'ORGANIZATION',
} as const;

export type CustomFieldCreateParamScopeEnum = typeof CustomFieldCreateParamScopeEnum[keyof typeof CustomFieldCreateParamScopeEnum];

export const CustomFieldCreateParamFieldTypeEnum = {
    Text: 'TEXT',
    Number: 'NUMBER',
    Date: 'DATE',
    Boolean: 'BOOLEAN',
    Select: 'SELECT',
} as const;

export type CustomFieldCreateParamFieldTypeEnum = typeof CustomFieldCreateParamFieldTypeEnum[keyof typeof CustomFieldCreateParamFieldTypeEnum];
