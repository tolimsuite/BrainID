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
 * Custom field response
 */
export interface CustomFieldResult {
    /**
     * Custom field ID
     */
    'id'?: string;
    /**
     * Scope
     */
    'scope': CustomFieldResultScopeEnum;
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
    'fieldType': CustomFieldResultFieldTypeEnum;
    /**
     * Required
     */
    'required': boolean;
    /**
     * Options
     */
    'options': Array<string>;
    /**
     * Enabled
     */
    'enabled': boolean;
    /**
     * Sort order
     */
    'sort': number;
    /**
     * Remark
     */
    'remark'?: string;
    /**
     * Created time
     */
    'createTime'?: string;
    /**
     * Updated time
     */
    'updateTime'?: string;
}

export const CustomFieldResultScopeEnum = {
    User: 'USER',
    Organization: 'ORGANIZATION',
} as const;

export type CustomFieldResultScopeEnum = typeof CustomFieldResultScopeEnum[keyof typeof CustomFieldResultScopeEnum];

export const CustomFieldResultFieldTypeEnum = {
    Text: 'TEXT',
    Number: 'NUMBER',
    Date: 'DATE',
    Boolean: 'BOOLEAN',
    Select: 'SELECT',
} as const;

export type CustomFieldResultFieldTypeEnum = typeof CustomFieldResultFieldTypeEnum[keyof typeof CustomFieldResultFieldTypeEnum];
