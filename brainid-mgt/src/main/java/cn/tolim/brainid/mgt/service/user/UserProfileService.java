package cn.tolim.brainid.mgt.service.user;

import cn.tolim.brainid.mgt.pojo.update.user.*;

public interface UserProfileService {

  Boolean changeInfo(UpdateUserInfoRequest param);

  Boolean changePassword(ChangePasswordRequest param);

  Boolean prepareChangePhone(PrepareChangePhoneRequest param);

  Boolean changePhone(ChangePhoneRequest param);

  Boolean prepareChangeEmail(PrepareChangeEmailRequest param);

  Boolean changeEmail(ChangeEmailRequest param);

  Boolean forgetPasswordCode(String recipient);

  Boolean prepareForgetPassword(String recipient, String code);

  Boolean forgetPassword(ForgetPasswordRequest forgetPasswordRequest);
}
