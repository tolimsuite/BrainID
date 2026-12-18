package cn.tolim.brainid.identitysource.feishu.client;

import static cn.tolim.brainid.identitysource.feishu.FeiShuConstant.DEPARTMENT_GET;
import static cn.tolim.brainid.identitysource.feishu.FeiShuConstant.DEPARTMENT_LIST;
import static cn.tolim.brainid.identitysource.feishu.FeiShuConstant.GET_USER;
import static cn.tolim.brainid.identitysource.feishu.FeiShuConstant.LOGGER_NAME;
import static cn.tolim.brainid.identitysource.feishu.FeiShuConstant.USER_LIST;

import cn.tolim.brainid.identitysource.core.client.IdentitySourceClient;
import cn.tolim.brainid.identitysource.core.domain.Dept;
import cn.tolim.brainid.identitysource.core.domain.User;
import cn.tolim.brainid.identitysource.core.domain.UserDetail;
import cn.tolim.brainid.identitysource.core.exception.ApiCallException;
import cn.tolim.brainid.identitysource.feishu.FeiShuConfig;
import cn.tolim.brainid.identitysource.feishu.domain.BaseRequest;
import cn.tolim.brainid.identitysource.feishu.domain.request.GetDeptListRequest;
import cn.tolim.brainid.identitysource.feishu.domain.request.GetUserListRequest;
import cn.tolim.brainid.identitysource.feishu.domain.response.GetDepartmentResponse;
import cn.tolim.brainid.identitysource.feishu.domain.response.GetDetailsResponse;
import cn.tolim.brainid.identitysource.feishu.domain.response.GetListResponse;
import cn.tolim.brainid.identitysource.feishu.domain.response.GetUserResponse;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.JsonUtils;
import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.Phonenumber;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.type.TypeReference;

@Slf4j(topic = LOGGER_NAME)
public class FeiShuClient extends AbstractFeiShuClient implements IdentitySourceClient {

  public FeiShuClient(FeiShuConfig config) {
    super(config);
  }

  private User buildUser(
      String userId,
      Boolean active,
      String name,
      List<String> deptIdList,
      String avatar,
      String email,
      String enterpriseEmail,
      String mobile,
      String country,
      String nickName) {
    User user = new User();
    user.setUserId(userId);
    user.setActive(active);
    user.setDeptIdList(deptIdList);
    user.setAvatar(avatar);
    user.setEmail(selectPreferredEmail(email, enterpriseEmail));
    user.setOrgEmail(enterpriseEmail);
    user.setPhone(mobile);
    try {
      Phonenumber.PhoneNumber phoneNumber = PhoneNumberUtil.getInstance().parse(mobile, "CN");
      user.setPhone(String.valueOf(phoneNumber.getNationalNumber()));
      user.setPhoneAreaCode(String.valueOf(phoneNumber.getCountryCode()));
    } catch (NumberParseException e) {
      throw new IllegalStateException(
          Messages.get("error.identity_source.feishu.parse_phone_failed"), e);
    }
    UserDetail userDetail = new UserDetail();
    userDetail.setName(name);
    userDetail.setNickName(nickName);
    user.setUserDetail(userDetail);
    return user;
  }

  static String selectPreferredEmail(String email, String enterpriseEmail) {
    if (StringUtils.isNotBlank(enterpriseEmail)) {
      return enterpriseEmail;
    }
    return StringUtils.isNotBlank(email) ? email : null;
  }

  private List<Dept> getDepartmentList(String deptId, List<Dept> departmentList, String pageToken) {
    GetListResponse<GetDepartmentResponse> response =
        request(
            String.format(DEPARTMENT_LIST, deptId),
            new GetDeptListRequest().setPageToken(pageToken),
            new ParameterizedTypeReference<>() {},
            getAccessToken());
    if (response.isSuccess()) {
      GetListResponse.ListData<GetDepartmentResponse> data = response.getData();
      List<GetDepartmentResponse> items = data.getItems();
      if (!CollectionUtils.isEmpty(items)) {
        List<Dept> deptList =
            items.stream()
                .map(item -> {
                  String departmentId = item.getOpenDepartmentId();
                  Dept dept = new Dept();
                  dept.setDeptId(departmentId);
                  dept.setParentId(item.getParentDepartmentId());
                  dept.setName(item.getName());
                  dept.setOrder(Long.valueOf(item.getOrder()));
                  dept.setChildren(getDepartmentList(departmentId, new ArrayList<>(), null));
                  return dept;
                })
                .toList();
        departmentList.addAll(deptList);
      }
      if (StringUtils.isNoneBlank(data.getPageToken())) {
        return getDepartmentList(deptId, departmentList, data.getPageToken());
      }
      return departmentList;
    }
    log.error(
        Messages.get(
            "log.identity_source.feishu.obtain_dept_list_failed", response.getMsg()));
    throw new ApiCallException(
        Messages.get("error.identity_source.feishu.obtain_dept_list_failed", response.getMsg()));
  }

  @Override
  public Dept getDept(String id) {
    GetDetailsResponse<GetDepartmentResponse> response =
        request(
            DEPARTMENT_GET + id,
            new BaseRequest(),
            new ParameterizedTypeReference<>() {},
            getAccessToken());
    if (response.isSuccess()) {
      GetDepartmentResponse department = response.getData().getDepartment();
      Dept dept = new Dept();
      dept.setDeptId(department.getOpenDepartmentId());
      dept.setParentId(department.getParentDepartmentId());
      dept.setName(department.getName());
      return dept;
    }
    log.error(Messages.get("log.identity_source.feishu.obtain_dept_failed", response.getMsg()));
    throw new ApiCallException(
        Messages.get("error.identity_source.feishu.obtain_dept_failed", response.getMsg()));
  }

  @Override
  public List<Dept> getDeptList(String id) {
    return getDepartmentList(id, new ArrayList<>(), null);
  }

  @Override
  public List<Dept> getDeptList() {
    Dept dept = getDept(getRootId());
    List<Dept> deptList = getDeptList(getRootId());
    deptList.add(dept);
    return deptList;
  }

  private List<GetUserResponse> getUserList(
      String deptId, String pageToken, List<GetUserResponse> userList) {
    GetListResponse<GetUserResponse> response =
        request(
            USER_LIST,
            new GetUserListRequest().setPageToken(pageToken).setDepartmentId(deptId),
            new ParameterizedTypeReference<>() {},
            getAccessToken());
    if (response.isSuccess()) {
      GetListResponse.ListData<GetUserResponse> data = response.getData();
      List<GetUserResponse> items = data.getItems();
      if (!CollectionUtils.isEmpty(items)) {
        userList.addAll(items);
      }
      pageToken = data.getPageToken();
      if (StringUtils.isNoneBlank(pageToken)) {
        return getUserList(deptId, pageToken, userList);
      }
      return userList;
    }
    log.error(
        Messages.get(
            "log.identity_source.feishu.obtain_user_list_failed", response.getMsg()));
    throw new ApiCallException(
        Messages.get("error.identity_source.feishu.obtain_user_list_failed", response.getMsg()));
  }

  @Override
  public User getUser(String userId) {
    GetDetailsResponse<GetUserResponse> response =
        request(
            GET_USER + userId,
            new BaseRequest(),
            new ParameterizedTypeReference<>() {},
            getAccessToken());
    if (response.isSuccess()) {
      GetUserResponse user = response.getData().getUser();
      return buildUser(
          user.getUserId(),
          user.getStatus().isActive(),
          user.getName(),
          user.getDepartmentIds(),
          user.getAvatar().getAvatar(),
          user.getEmail(),
          user.getEnterpriseEmail(),
          user.getMobile(),
          user.getCountry(),
          user.getNickname());
    }
    log.error(Messages.get("log.identity_source.feishu.obtain_user_failed", response.getMsg()));
    throw new ApiCallException(
        Messages.get("error.identity_source.feishu.obtain_user_failed", response.getMsg()));
  }

  @Override
  public List<User> getUserList(String deptId) {
    List<GetUserResponse> userList = getUserList(deptId, null, new ArrayList<>());
    return userList.stream()
        .map(user ->
            buildUser(
                user.getUserId(),
                user.getStatus().isActive(),
                user.getName(),
                user.getDepartmentIds(),
                user.getAvatar().getAvatar(),
                user.getEmail(),
                user.getEnterpriseEmail(),
                user.getMobile(),
                user.getCountry(),
                user.getNickname()))
        .toList();
  }

  @Override
  public List<User> getUserList() {
    List<Dept> deptList = getDeptList();
    List<User> users = new ArrayList<>();
    deptList.forEach(dept -> users.addAll(getUserList(dept.getDeptId())));
    return users;
  }

  private <T> T request(
      String url, Object json, ParameterizedTypeReference<T> reference, String token) {
    UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(url);
    if (Objects.nonNull(json)) {
      Map<String, Object> params =
          JsonUtils.readValue(
              JsonUtils.writeValueAsString(json), new TypeReference<Map<String, Object>>() {});
      params.forEach(builder::queryParam);
    }
    T body =
        restClient
            .get()
            .uri(builder.build().encode().toString())
            .headers(headers -> headers.setBearerAuth(token))
            .retrieve()
            .body(reference);
    Assert.notNull(body, "Request [" + url + "] returned an empty response");
    return body;
  }

  private String getRootId() {
    return "0";
  }
}
