package cn.tolim.brainid.uc.service;

import cn.tolim.brainid.uc.pojo.request.*;
import cn.tolim.brainid.uc.pojo.result.BoundIdpListResult;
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

  List<BoundIdpListResult> getBoundIdpList();

  Boolean unbindIdp(String id);
}
