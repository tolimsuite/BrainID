package cn.tolim.brainid.sso.directory;

import cn.tolim.brainid.communal.data.account.service.PasswordPolicyValidatorService;
import cn.tolim.brainid.communal.data.idm.service.GroupMemberService;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "brainid.directory", name = "enabled", havingValue = "true")
public class DirectoryWriteConfiguration {

    @Bean
    DirectoryDataGateway directoryDataGateway(
            UserInfoService userInfoService,
            GroupsService groupsService,
            GroupMemberService groupMemberService,
            OrganizationsService organizationsService,
            PasswordPolicyValidatorService passwordPolicyValidatorService,
            @Qualifier("passwordEncoder") PasswordEncoder passwordEncoder,
            @Value("${brainid.directory.inst-id:}") String instId) {
        if (StringUtils.isBlank(instId)) {
            throw new IllegalStateException(
                    "brainid.directory.inst-id is required when brainid.directory.enabled=true");
        }
        return new CommunalDirectoryDataGateway(userInfoService, groupsService,
                groupMemberService, organizationsService, passwordPolicyValidatorService,
                passwordEncoder, instId);
    }
}