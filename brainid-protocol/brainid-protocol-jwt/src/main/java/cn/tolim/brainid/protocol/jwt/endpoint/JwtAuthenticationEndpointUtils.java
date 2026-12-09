package cn.tolim.brainid.protocol.jwt.endpoint;

import cn.tolim.brainid.protocol.jwt.exception.JwtAuthenticationException;
import cn.tolim.brainid.protocol.jwt.exception.JwtError;

public class JwtAuthenticationEndpointUtils {

  public static void throwError(JwtError jwtError) {
    throw new JwtAuthenticationException(jwtError);
  }
}
