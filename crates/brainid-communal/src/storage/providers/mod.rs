mod aliyun_oss;
mod minio;
mod none;
mod qiniu_kodo;
mod s3;
mod s3_signature;
mod tencent_cos;
mod transport;

pub use aliyun_oss::AliYunOssStorage;
pub use minio::MinIoStorage;
pub use none::NoneStorage;
pub use qiniu_kodo::QiNiuKodoStorage;
pub use s3::S3Storage;
pub use tencent_cos::TencentCosStorage;
