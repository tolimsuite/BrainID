package cn.tolim.brainid.openapi.authorization.store;

import cn.tolim.brainid.openapi.authorization.AccessToken;
import java.io.Serializable;

public interface AccessTokenStore extends Serializable {

  void save(AccessToken token);

  void deleteByToken(String token);

  AccessToken findByToken(String token);

  AccessToken findByClientId(String clientId);

  Long findRemainingExpiresIn(String token);
}
