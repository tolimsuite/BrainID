package cn.tolim.brainid.sso.radius;

// RFC 2865 requires MD5, so deployments supply this RFC-mandated primitive.
public interface RadiusDigest {

    byte[] md5(byte[] data);

    byte[] hmacMd5(byte[] key, byte[] data);
}