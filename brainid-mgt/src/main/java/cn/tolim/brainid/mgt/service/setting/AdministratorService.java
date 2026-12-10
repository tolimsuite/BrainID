package cn.tolim.brainid.mgt.service.setting;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.CheckValidityType;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.mgt.pojo.query.setting.AdministratorListQuery;
import cn.tolim.brainid.mgt.pojo.result.setting.AdministratorListResult;
import cn.tolim.brainid.mgt.pojo.result.setting.AdministratorResult;
import cn.tolim.brainid.mgt.pojo.save.setting.AdministratorCreateParam;
import cn.tolim.brainid.mgt.pojo.update.setting.AdministratorUpdateParam;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.util.Optional;

public interface AdministratorService {

  Page<AdministratorListResult> getAdministratorList(
      PageModel model, AdministratorListQuery query);

  Boolean createAdministrator(AdministratorCreateParam param);

  Boolean updateAdministrator(AdministratorUpdateParam param);

  Boolean deleteAdministrator(String id);

  AdministratorResult getAdministrator(String id);

  Boolean updateAdministratorStatus(String id, UserStatus status);

  Boolean resetAdministratorPassword(String id, String password);

  Boolean administratorParamCheck(CheckValidityType type, String value, String id);

  Optional<UserEntity> findByUsernameOrPhoneOrEmail(String keyword);

  UserDetails getUserDetails(String userId);

  UserDetails getUserDetails(UserEntity user);
}
