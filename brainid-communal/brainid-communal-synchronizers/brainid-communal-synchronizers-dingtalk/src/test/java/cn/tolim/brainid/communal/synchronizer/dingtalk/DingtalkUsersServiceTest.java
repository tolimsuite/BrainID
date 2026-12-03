package cn.tolim.brainid.communal.synchronizer.dingtalk;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroRelated;
import com.dingtalk.api.response.OapiV2UserListResponse;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DingtalkUsersServiceTest {

    @Test
    void mapsDingtalkUserDefaultsAndDepartmentContext() {
        OapiV2UserListResponse.ListUserResponse source = new OapiV2UserListResponse.ListUserResponse();
        source.setUserid("u-1");
        source.setName("Alice");
        source.setEmail(" ");
        source.setMobile("13800000000");
        source.setActive(true);
        source.setHiredDate(0L);
        source.setJobNumber("E-1");
        source.setTitle("Engineer");

        SynchroRelated relatedOrg = new SynchroRelated(
                "org-1",
                "Engineering",
                "Engineering",
                "ORGANIZATION",
                "sync-1",
                "Dingtalk",
                "origin-1",
                "Engineering",
                "",
                "",
                "inst-1");

        UserInfo result = new DingtalkUsersService().buildUserInfo(source, relatedOrg);

        assertThat(result.getUsername()).isEqualTo("u-1");
        assertThat(result.getEmail()).isEqualTo("u-1@tolim.cn");
        assertThat(result.getDepartmentId()).isEqualTo("org-1");
        assertThat(result.getDepartment()).isEqualTo("Engineering");
        assertThat(result.getStatus()).isEqualTo(ConstsStatus.ACTIVE);
    }
}
