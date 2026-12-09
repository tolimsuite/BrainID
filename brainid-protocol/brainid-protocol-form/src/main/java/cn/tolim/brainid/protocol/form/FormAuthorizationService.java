package cn.tolim.brainid.protocol.form;

import cn.tolim.brainid.protocol.core.LoginAccount;
import cn.tolim.brainid.protocol.form.client.FormRegisteredClient;
import cn.tolim.brainid.support.security.userdetails.UserDetails;

public interface FormAuthorizationService {

  Boolean hasLoginPermission(FormRegisteredClient client, UserDetails user);

  LoginAccount getDefaultLoginAccount(FormRegisteredClient client, UserDetails user);
}
