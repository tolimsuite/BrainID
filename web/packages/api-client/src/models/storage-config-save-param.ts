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
 * Storage configuration save request
 */
export interface StorageConfigSaveParam {
    /**
     * Configuration JSON
     */
    'config': { [key: string]: object; };
    /**
     * Storage provider
     */
    'provider': StorageConfigSaveParamProviderEnum;
}

export const StorageConfigSaveParamProviderEnum = {
    AliyunOss: 'aliyun_oss',
    TencentCos: 'tencent_cos',
    QiniuKodo: 'qiniu_kodo',
    Minio: 'minio',
    S3: 's3',
} as const;

export type StorageConfigSaveParamProviderEnum = typeof StorageConfigSaveParamProviderEnum[keyof typeof StorageConfigSaveParamProviderEnum];
