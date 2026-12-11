package cn.tolim.brainid.portal.service;

import cn.tolim.brainid.portal.pojo.request.*;
import cn.tolim.brainid.portal.pojo.result.BoundIdpListResult;
import java.util.List;

public interface AccountService {

  Boolean changeInfo(UpdateUserInfoRequest param);

  Boolean changePassword(ChangePasswordRequest param);

  Boolean resetPassword(ResetPasswordRequest param);

  Boolean prepareChangePhone(PrepareChangePhoneRequest param);

  Boolean changePhone(ChangePhoneRequest param);

  Boolean prepareChangeEmail(PrepareChangeEmailRequest param);

  Boolean changeEmail(ChangeEmailRequest param);

  Boolean prepareChangePassword(PrepareChangePasswordRequest param);

  Boolean forgetPasswordCode(String recipient);

  Boolean prepareForgetPassword(String recipient, String code);

  Boolean forgetPassword(ForgetPasswordRequest forgetPasswordRequest);

  List<BoundIdpListResult> getBoundIdpList();

  Boolean unbindIdp(String id);
}
