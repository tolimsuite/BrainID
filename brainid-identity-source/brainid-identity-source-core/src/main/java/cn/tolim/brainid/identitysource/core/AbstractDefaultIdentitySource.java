package cn.tolim.brainid.identitysource.core;

import cn.tolim.brainid.communal.enums.TriggerType;
import cn.tolim.brainid.identitysource.core.client.IdentitySourceClient;
import cn.tolim.brainid.identitysource.core.domain.Dept;
import cn.tolim.brainid.identitysource.core.domain.User;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceEventPostProcessor;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceSyncDeptPostProcessor;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceSyncUserPostProcessor;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.RandomStringUtils;

@Slf4j
@Getter
@RequiredArgsConstructor
public abstract class AbstractDefaultIdentitySource<T extends IdentitySourceConfig>
    implements IdentitySource<T> {

  public static final String URL_JOINER = "/";

  @Override
  public String getId() {
    return id;
  }

  @Override
  public String getName() {
    return name;
  }

  @Override
  public void sync(TriggerType triggerType) {
    String batch = RandomStringUtils.secure().nextAlphanumeric(7);
    LocalDateTime deptListStartTime = LocalDateTime.now();

    List<Dept> deptList = identitySourceClient.getDeptList();

    identitySourceSyncDeptPostProcessor.process(
        batch, getId(), deptList, deptListStartTime, triggerType);

    LocalDateTime userListStartTime = LocalDateTime.now();
    List<User> userList = new ArrayList<>();
    for (Dept dept : deptList) {
      userList.addAll(identitySourceClient.getUserList(dept));
    }
    userList = userList.stream().distinct().collect(Collectors.toList());

    identitySourceSyncUserPostProcessor.process(
        batch, getId(), userList, userListStartTime, triggerType);
  }

  protected List<User> getUser(String id) {
    List<User> userList = new ArrayList<>();
    userList.add(getIdentitySourceClient().getUser(id));
    return userList;
  }

  protected List<Dept> getDept(String id) {
    List<Dept> deptList = new ArrayList<>();
    deptList.add(getIdentitySourceClient().getDept(id));
    return deptList;
  }

  protected List<String> getIdList(String id) {
    List<String> idList = new ArrayList<>();
    idList.add(id);
    return idList;
  }

  private final String id;

  private final String name;

  private final T config;

  protected final IdentitySourceClient identitySourceClient;

  protected final IdentitySourceSyncUserPostProcessor identitySourceSyncUserPostProcessor;

  protected final IdentitySourceSyncDeptPostProcessor identitySourceSyncDeptPostProcessor;

  protected final IdentitySourceEventPostProcessor identitySourceEventPostProcessor;
}
