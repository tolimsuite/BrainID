package cn.tolim.brainid.mgt.converter.app;

import static cn.tolim.brainid.communal.entity.app.AppCertEntity.APP_ID_FIELD_NAME;
import static cn.tolim.brainid.communal.entity.app.AppCertEntity.USING_TYPE_FIELD_NAME;

import cn.tolim.brainid.communal.entity.app.AppCertEntity;
import cn.tolim.brainid.mgt.pojo.query.app.AppCertQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppCertListResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.ExampleMatcher;
import org.springframework.stereotype.Component;

@Component
public class AppCertConverter {

  public Example<AppCertEntity> queryAppCertListParamConvertToExample(AppCertQuery query) {
    AppCertEntity entity = new AppCertEntity();
    ExampleMatcher exampleMatcher = ExampleMatcher.matching();
    if (!StringUtils.isBlank(query.getAppId())) {
      exampleMatcher.withMatcher(APP_ID_FIELD_NAME, ExampleMatcher.GenericPropertyMatchers.exact());
      entity.setAppId(query.getAppId());
    }
    if (Objects.nonNull(query.getUsingType())) {
      exampleMatcher.withMatcher(
          USING_TYPE_FIELD_NAME, ExampleMatcher.GenericPropertyMatchers.exact());
      entity.setUsingType(query.getUsingType());
    }
    return Example.of(entity, exampleMatcher);
  }

  public List<AppCertListResult> entityConvertToAppCertListResult(List<AppCertEntity> list) {
    List<AppCertListResult> results = new ArrayList<>();
    for (AppCertEntity cert : list) {
      results.add(entityConvertToAppCertListResult(cert));
    }
    return results;
  }

  public AppCertListResult entityConvertToAppCertListResult(AppCertEntity entity) {
    if (entity == null) {
      return null;
    }
    AppCertListResult result = new AppCertListResult();
    result.setId(entity.getId());
    result.setAppId(entity.getAppId());
    result.setSignAlgo(entity.getSignAlgo());
    result.setKeyLong(entity.getKeyLong());
    result.setCert(entity.getCert());
    result.setUsingType(entity.getUsingType());
    return result;
  }
}
