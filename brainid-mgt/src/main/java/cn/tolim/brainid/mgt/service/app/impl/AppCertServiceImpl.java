package cn.tolim.brainid.mgt.service.app.impl;

import cn.tolim.brainid.communal.entity.app.AppCertEntity;
import cn.tolim.brainid.communal.repository.app.AppCertRepository;
import cn.tolim.brainid.mgt.converter.app.AppCertConverter;
import cn.tolim.brainid.mgt.pojo.query.app.AppCertQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppCertListResult;
import cn.tolim.brainid.mgt.service.app.AppCertService;
import java.util.List;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class AppCertServiceImpl implements AppCertService {

  @Override
  public List<AppCertListResult> getAppCertListResult(AppCertQuery query) {
    List<AppCertEntity> list =
        appCertRepository.findAll(appCertConverter.queryAppCertListParamConvertToExample(query));
    return appCertConverter.entityConvertToAppCertListResult(list);
  }

  private final AppCertRepository appCertRepository;

  private final AppCertConverter appCertConverter;
}
