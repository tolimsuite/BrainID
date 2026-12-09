package cn.tolim.brainid.protocol.jwt;

import cn.tolim.brainid.protocol.core.LoginAccount;
import cn.tolim.brainid.protocol.jwt.client.JwtRegisteredClient;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import org.jspecify.annotations.Nullable;

public interface JwtAuthorizationService {

  void save(JwtAuthentication token);

  void remove(JwtAuthentication authorization);

  @Nullable JwtAuthentication findById(String id);

  @Nullable JwtAuthentication findByToken(String token);

  Boolean hasLoginPermission(JwtRegisteredClient client, UserDetails user);

  LoginAccount getDefaultLoginAccount(JwtRegisteredClient client, UserDetails user);
}
