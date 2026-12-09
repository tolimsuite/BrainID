package cn.tolim.brainid.protocol.jwt;

import cn.tolim.brainid.application.core.ApplicationServiceLoader;

public class InMemoryJwtAuthorizationService extends AbstractJwtAuthorizationService {

  public InMemoryJwtAuthorizationService(ApplicationServiceLoader applicationServiceLoader) {
    super(applicationServiceLoader);
  }

  @Override
  public void save(JwtAuthentication token) {}

  @Override
  public void remove(JwtAuthentication authorization) {}

  @Override
  public JwtAuthentication findById(String id) {
    return null;
  }

  @Override
  public JwtAuthentication findByToken(String token) {
    return null;
  }
}
