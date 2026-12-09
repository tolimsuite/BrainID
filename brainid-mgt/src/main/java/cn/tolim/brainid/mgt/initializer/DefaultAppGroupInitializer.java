package cn.tolim.brainid.mgt.initializer;

import cn.tolim.brainid.communal.entity.app.AppGroupEntity;
import cn.tolim.brainid.communal.enums.app.AppDefaultGroup;
import cn.tolim.brainid.communal.enums.app.AppGroupType;
import cn.tolim.brainid.communal.repository.app.AppGroupRepository;
import java.util.Arrays;
import java.util.Optional;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Order(2)
@Component
public class DefaultAppGroupInitializer extends AbstractSystemInitializer {

  @Override
  @Transactional(rollbackFor = Exception.class)
  public void init() throws InitializationException {

    Arrays.stream(AppDefaultGroup.values())
        .toList()
        .forEach(i -> {
          Optional<AppGroupEntity> optional = appGroupRepository.findByCode(i.getCode());
          if (optional.isEmpty()) {
            AppGroupEntity appGroup = new AppGroupEntity();
            appGroup.setCode(i.getCode());
            appGroup.setName(i.getDesc());
            appGroup.setType(AppGroupType.DEFAULT);
            appGroup.setRemark(
                "This app group is automatically created during system initialization.");
            appGroupRepository.save(appGroup);
          }
        });
  }

  @Override
  public int getOrder() {
    return 4;
  }

  private final AppGroupRepository appGroupRepository;

  public DefaultAppGroupInitializer(AppGroupRepository appGroupRepository) {
    this.appGroupRepository = appGroupRepository;
  }
}
