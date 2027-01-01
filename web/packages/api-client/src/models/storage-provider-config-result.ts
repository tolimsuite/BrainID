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


// May contain unused imports in some cases
// @ts-ignore
import type { Config } from './config';

/**
 * Storage configuration response
 */
export interface StorageProviderConfigResult {
    'hasSecret'?: boolean;
    'config'?: Config;
    'enabled'?: boolean;
    'provider'?: StorageProviderConfigResultProviderEnum;
}

export const StorageProviderConfigResultProviderEnum = {
    AliyunOss: 'aliyun_oss',
    TencentCos: 'tencent_cos',
    QiniuKodo: 'qiniu_kodo',
    Minio: 'minio',
    S3: 's3',
} as const;

export type StorageProviderConfigResultProviderEnum = typeof StorageProviderConfigResultProviderEnum[keyof typeof StorageProviderConfigResultProviderEnum];
