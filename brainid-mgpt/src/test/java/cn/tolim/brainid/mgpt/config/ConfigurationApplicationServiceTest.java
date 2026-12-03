package cn.tolim.brainid.mgpt.config;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.cnf.entity.CnfEmailSenders;
import cn.tolim.brainid.communal.data.cnf.entity.CnfPasswordPolicy;
import cn.tolim.brainid.communal.data.cnf.service.CnfEmailSendersService;
import cn.tolim.brainid.communal.data.cnf.service.CnfLdapContextService;
import cn.tolim.brainid.communal.data.cnf.service.CnfPasswordPolicyService;
import cn.tolim.brainid.communal.data.cnf.service.CnfSmsProviderService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.organization.service.InstitutionsService;
import cn.tolim.brainid.communal.data.social.entity.SocialsProvider;
import cn.tolim.brainid.communal.data.social.service.SocialsProviderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConfigurationApplicationServiceTest {

    private CnfEmailSendersService emailSendersService;
    private CnfLdapContextService ldapContextService;
    private CnfPasswordPolicyService passwordPolicyService;
    private CnfSmsProviderService smsProviderService;
    private InstitutionsService institutionsService;
    private SocialsProviderService socialsProviderService;
    private PasswordReciprocal passwordReciprocal;
    private ConfigurationApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        emailSendersService = mock(CnfEmailSendersService.class);
        ldapContextService = mock(CnfLdapContextService.class);
        passwordPolicyService = mock(CnfPasswordPolicyService.class);
        smsProviderService = mock(CnfSmsProviderService.class);
        institutionsService = mock(InstitutionsService.class);
        socialsProviderService = mock(SocialsProviderService.class);
        passwordReciprocal = mock(PasswordReciprocal.class);
        AdminDtoMapper dtoMapper = new AdminDtoMapper(JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build());
        service = new ConfigurationApplicationService(
                emailSendersService,
                ldapContextService,
                passwordPolicyService,
                smsProviderService,
                institutionsService,
                socialsProviderService,
                passwordReciprocal,
                dtoMapper);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setInstId("inst-1");
        currentUser.setUsername("admin");
    }

    @Test
    void emailSenderGetDecodesStoredCredential() {
        CnfEmailSenders entity = new CnfEmailSenders();
        entity.setId("inst-1");
        entity.setProtocol("smtp");
        entity.setEncoding("utf-8");
        entity.setCredentials("cipher-text");
        when(emailSendersService.get("inst-1")).thenReturn(entity);
        when(passwordReciprocal.decoder("cipher-text")).thenReturn("plain-text");

        ConfigurationViews.EmailSender view = service.emailSender(currentUser);

        assertThat(view.credentials()).isEqualTo("plain-text");
        assertThat(view.protocol()).isEqualTo("smtp");
    }

    @Test
    void emailSenderUpdateStoresEncodedCredential() {
        CnfEmailSenders existing = new CnfEmailSenders();
        existing.setId("inst-1");
        when(emailSendersService.get("inst-1")).thenReturn(existing);
        when(passwordReciprocal.encode("plain-text")).thenReturn("cipher-text");
        when(emailSendersService.update(any(CnfEmailSenders.class))).thenReturn(true);

        service.updateEmailSender(new ConfigurationViews.EmailSender(
                "inst-1", "mail", "plain-text", "smtp.example", 465,
                1, "sender@example.test", "utf-8", "smtp", 1,
                "inst-1", "BrainID", null, null, null, null, null),
                currentUser);

        verify(emailSendersService).update(any(CnfEmailSenders.class));
        verify(passwordReciprocal).encode("plain-text");
    }

    @Test
    void socialProviderFetchMapsPaginationAndRows() {
        SocialsProvider entity = new SocialsProvider();
        entity.setId("social-1");
        entity.setProvider("FEISHU");
        entity.setProviderName("Feishu");
        entity.setStatus(1);
        entity.setClientSecret("encrypted");
        JpaPageResults<SocialsProvider> page = new JpaPageResults<>(
                2, 20, 21L, List.of(entity));
        when(socialsProviderService.fetchPageResults(any(SocialsProvider.class)))
                .thenReturn(page);

        PageResult<ConfigurationViews.SocialProvider> result =
                service.socialProviders(new SocialProviderQuery(
                        null, null, null, null, null, null,
                        2, 20, null, null, null, null), currentUser);

        assertThat(result.page()).isEqualTo(2);
        assertThat(result.records()).isEqualTo(21);
        assertThat(result.totalPage()).isEqualTo(2);
        assertThat(result.rows()).extracting(ConfigurationViews.SocialProvider::id)
                .containsExactly("social-1");
    }

    @Test
    void passwordPolicyReadsTheGlobalPolicyRatherThanTreatingInstitutionAsPolicyId() {
        CnfPasswordPolicy policy = new CnfPasswordPolicy();
        policy.setId("global-policy");
        policy.setMinLength(12);
        when(passwordPolicyService.getPasswordPolicy()).thenReturn(policy);

        ConfigurationViews.PasswordPolicy view =
                service.passwordPolicy(currentUser).orElseThrow();

        assertThat(view.id()).isEqualTo("global-policy");
        assertThat(view.minLength()).isEqualTo(12);
    }
}
