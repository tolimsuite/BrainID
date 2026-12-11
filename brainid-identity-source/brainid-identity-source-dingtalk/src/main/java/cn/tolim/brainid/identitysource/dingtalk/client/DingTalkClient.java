package cn.tolim.brainid.identitysource.dingtalk.client;

import static cn.tolim.brainid.identitysource.dingtalk.DingTalkConstants.LOGGER_NAME;

import cn.tolim.brainid.identitysource.core.client.IdentitySourceClient;
import cn.tolim.brainid.identitysource.core.domain.Dept;
import cn.tolim.brainid.identitysource.core.domain.User;
import cn.tolim.brainid.identitysource.core.domain.UserDetail;
import cn.tolim.brainid.identitysource.core.exception.ApiCallException;
import cn.tolim.brainid.identitysource.dingtalk.DingTalkConfig;
import cn.tolim.brainid.identitysource.dingtalk.DingTalkConstants;
import cn.tolim.brainid.support.i18n.Messages;
import com.dingtalk.api.DefaultDingTalkClient;
import com.dingtalk.api.request.OapiV2DepartmentGetRequest;
import com.dingtalk.api.request.OapiV2DepartmentListsubRequest;
import com.dingtalk.api.request.OapiV2UserGetRequest;
import com.dingtalk.api.request.OapiV2UserListRequest;
import com.dingtalk.api.response.OapiV2DepartmentGetResponse;
import com.dingtalk.api.response.OapiV2DepartmentListsubResponse;
import com.dingtalk.api.response.OapiV2UserGetResponse;
import com.dingtalk.api.response.OapiV2UserListResponse;
import com.taobao.api.ApiException;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

@Slf4j(topic = LOGGER_NAME)
public class DingTalkClient extends AbstractDingTalkClient implements IdentitySourceClient {

  public DingTalkClient(DingTalkConfig config) {
    super(config);
  }

  @Override
  public Dept getDept(String id) {
    try {
      com.dingtalk.api.DingTalkClient client =
          new DefaultDingTalkClient(DingTalkConstants.DEPARTMENT_GET);
      OapiV2DepartmentGetRequest req = new OapiV2DepartmentGetRequest();
      req.setDeptId(Long.valueOf(id));
      req.setLanguage(DingTalkConstants.ZH_CN);
      log.debug(Messages.get("log.identity_source.dingtalk.fetch_dept", id));
      OapiV2DepartmentGetResponse execute = client.execute(req, getAccessToken());

      if (execute.isSuccess()) {
        OapiV2DepartmentGetResponse.DeptGetResponse result = execute.getResult();
        Dept dept = new Dept();
        dept.setDeptId(String.valueOf(result.getDeptId()));
        dept.setParentId(String.valueOf(result.getParentId()));
        dept.setName(result.getName());
        dept.setOrder(result.getOrder());
        return dept;
      }
      log.error(
          Messages.get(
              "log.identity_source.dingtalk.fetch_dept_failed", id, execute.getErrmsg()));
      throw new ApiCallException(execute.getErrmsg());
    } catch (ApiException e) {
      log.error(Messages.get("log.identity_source.dingtalk.fetch_dept_error", id), e);
      throw new ApiCallException(e.getErrMsg());
    }
  }

  @Override
  public List<Dept> getDeptList(String id) {
    return getSubDeptList(id);
  }

  @Override
  public List<Dept> getDeptList() {
    Dept dept = getDept(getRootId());
    List<Dept> deptList = getDeptList(getRootId());
    deptList.add(dept);
    return deptList;
  }

  private List<Dept> getSubDeptList(String deptId) {
    List<Dept> list = new ArrayList<>();
    try {

      com.dingtalk.api.DingTalkClient client =
          new DefaultDingTalkClient(DingTalkConstants.DEPARTMENT_LIST);
      OapiV2DepartmentListsubRequest req = new OapiV2DepartmentListsubRequest();
      req.setDeptId(Long.valueOf(deptId));
      req.setLanguage(DingTalkConstants.ZH_CN);
      log.debug(Messages.get("log.identity_source.dingtalk.fetch_sub_depts", deptId));
      OapiV2DepartmentListsubResponse execute = client.execute(req, getAccessToken());

      if (execute.isSuccess()) {
        for (OapiV2DepartmentListsubResponse.DeptBaseResponse response : execute.getResult()) {
          Dept dept = getDept(String.valueOf(response.getDeptId()));

          String childDeptId = String.valueOf(response.getDeptId());
          dept.setChildren(getSubDeptList(childDeptId));
          list.add(dept);
        }
        return list;
      }
      log.error(
          Messages.get(
              "log.identity_source.dingtalk.fetch_sub_depts_failed", deptId, execute.getErrmsg()));
      throw new ApiCallException(execute.getErrmsg());
    } catch (ApiException e) {
      log.error(Messages.get("log.identity_source.dingtalk.fetch_depts_error", deptId), e);
      throw new ApiCallException(e.getErrMsg());
    }
  }

  @Override
  public User getUser(String id) {
    try {
      OapiV2UserGetRequest req = new OapiV2UserGetRequest();
      req.setUserid(id);
      log.debug(Messages.get("log.identity_source.dingtalk.fetch_user", id));
      com.dingtalk.api.DingTalkClient client =
          new DefaultDingTalkClient(DingTalkConstants.GET_USER);
      OapiV2UserGetResponse execute = client.execute(req, getAccessToken());

      if (execute.isSuccess()) {
        OapiV2UserGetResponse.UserGetResponse result = execute.getResult();
        return buildUser(
            result.getUserid(),
            result.getActive(),
            result.getName(),
            result.getDeptIdList(),
            result.getAvatar(),
            result.getEmail(),
            result.getOrgEmail(),
            result.getMobile(),
            result.getStateCode());
      }
      log.error(
          Messages.get(
              "log.identity_source.dingtalk.fetch_user_failed", id, execute.getErrmsg()));
      throw new ApiCallException(execute.getErrmsg());
    } catch (ApiException e) {
      log.error(Messages.get("log.identity_source.dingtalk.fetch_user_error", id), e);
      throw new ApiCallException(e.getErrMsg());
    }
  }

  @Override
  public List<User> getUserList(String deptId) {
    OapiV2UserListRequest req = new OapiV2UserListRequest();
    req.setDeptId(Long.valueOf(deptId));
    req.setCursor(DingTalkConstants.CURSOR);
    req.setSize(DingTalkConstants.SIZE);
    req.setContainAccessLimit(false);
    req.setLanguage(DingTalkConstants.ZH_CN);
    return getUserList(req);
  }

  @Override
  public List<User> getUserList() {

    List<Dept> list = getDeptList();
    List<User> users = new ArrayList<>();

    for (Dept dept : list) {
      users.addAll(getUserList(dept));
    }
    return users;
  }

  private List<User> getUserList(OapiV2UserListRequest request) {
    List<User> list = new ArrayList<>();
    try {
      log.debug(
          Messages.get(
              "log.identity_source.dingtalk.fetch_users", request.getDeptId()));
      com.dingtalk.api.DingTalkClient client =
          new DefaultDingTalkClient(DingTalkConstants.USER_LIST);
      OapiV2UserListResponse execute = client.execute(request, getAccessToken());

      if (execute.isSuccess()) {
        OapiV2UserListResponse.PageResult result = execute.getResult();
        List<OapiV2UserListResponse.ListUserResponse> userList = result.getList();
        for (OapiV2UserListResponse.ListUserResponse response : userList) {
          User user =
              buildUser(
                  response.getUserid(),
                  response.getActive(),
                  response.getName(),
                  response.getDeptIdList(),
                  response.getAvatar(),
                  response.getEmail(),
                  response.getOrgEmail(),
                  response.getMobile(),
                  response.getStateCode());
          list.add(user);
        }

        if (Boolean.TRUE.equals(result.getHasMore())) {
          request.setCursor(result.getNextCursor());
          list.addAll(getUserList(request));
        }
        return list;
      }
      log.error(
          Messages.get(
              "log.identity_source.dingtalk.fetch_users_failed",
              request.getDeptId(),
              execute.getErrmsg()));
      throw new ApiCallException(execute.getErrmsg());
    } catch (ApiException e) {
      log.error(
          Messages.get("log.identity_source.dingtalk.fetch_users_error", request.getDeptId()), e);
      throw new ApiCallException(e.getErrMsg());
    }
  }

  private User buildUser(
      String userid,
      Boolean active,
      String name,
      List<Long> deptIdList,
      String avatar,
      String email,
      String orgEmail,
      String mobile,
      String stateCode) {
    User user = new User();
    user.setUserId(userid);
    user.setActive(active);
    user.setDeptIdList(deptIdList.stream().map(String::valueOf).toList());
    user.setAvatar(avatar);
    user.setEmail(email);
    user.setOrgEmail(orgEmail);
    user.setPhone(mobile);
    user.setPhoneAreaCode(stateCode);
    UserDetail userDetail = new UserDetail();
    userDetail.setName(name);
    userDetail.setNickName(name);
    user.setUserDetail(userDetail);
    return user;
  }

  private String getRootId() {
    return "1";
  }
}
