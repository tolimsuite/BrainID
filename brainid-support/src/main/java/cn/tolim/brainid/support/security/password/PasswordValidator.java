package cn.tolim.brainid.support.security.password;

import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;

public interface PasswordValidator {

  void validate(String password) throws PasswordInvalidException;
}
