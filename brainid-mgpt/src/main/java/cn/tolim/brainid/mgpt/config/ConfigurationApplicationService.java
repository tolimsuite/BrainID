package cn.tolim.brainid.mgpt.config;

import cn.tolim.brainid.mgpt.support.AdminDtoMapper;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.cnf.entity.CnfEmailSenders;
import cn.tolim.brainid.communal.data.cnf.entity.CnfLdapContext;
import cn.tolim.brainid.communal.data.cnf.entity.CnfPasswordPolicy;
import cn.tolim.brainid.communal.data.cnf.entity.CnfSmsProvider;
import cn.tolim.brainid.communal.data.cnf.service.CnfEmailSendersService;
import cn.tolim.brainid.communal.data.cnf.service.CnfLdapContextService;
import cn.tolim.brainid.communal.data.cnf.service.CnfPasswordPolicyService;
import cn.tolim.brainid.communal.data.cnf.service.CnfSmsProviderService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import cn.tolim.brainid.communal.data.organization.service.InstitutionsService;
import cn.tolim.brainid.communal.data.social.entity.SocialsProvider;
import cn.tolim.brainid.communal.data.social.service.SocialsProviderService;
import cn.tolim.brainid.communal.synchronizer.core.ldap.LdapUtils;
import cn.tolim.brainid.communal.synchronizer.core.ldap.activedirectory.ActiveDirectoryUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class ConfigurationApplicationService {

    private final CnfEmailSendersService emailSendersService;
    private final CnfLdapContextService ldapContextService;
    private final CnfPasswordPolicyService passwordPolicyService;
    private final CnfSmsProviderService smsProviderService;
    private final InstitutionsService institutionsService;
    private final SocialsProviderService socialsProviderService;
    private final PasswordReciprocal passwordReciprocal;
    private final AdminDtoMapper dtoMapper;

    public ConfigurationApplicationService(
            CnfEmailSendersService emailSendersService,
            CnfLdapContextService ldapContextService,
            CnfPasswordPolicyService passwordPolicyService,
            CnfSmsProviderService smsProviderService,
            InstitutionsService institutionsService,
            SocialsProviderService socialsProviderService,
            PasswordReciprocal passwordReciprocal,
            AdminDtoMapper dtoMapper) {
        this.emailSendersService = emailSendersService;
        this.ldapContextService = ldapContextService;
        this.passwordPolicyService = passwordPolicyService;
        this.smsProviderService = smsProviderService;
        this.institutionsService = institutionsService;
        this.socialsProviderService = socialsProviderService;
        this.passwordReciprocal = passwordReciprocal;
        this.dtoMapper = dtoMapper;
    }

    public ConfigurationViews.EmailSender emailSender(UserInfo currentUser) {
        CnfEmailSenders source = emailSendersService.get(currentUser.getInstId());
        if (source == null || StringUtils.isBlank(source.getCredentials())) {
            return new ConfigurationViews.EmailSender(
                    null, null, null, null, null, 0, null,
                    "utf-8", "smtp", 0, null, null, null,
                    null, null, null, null);
        }
        source.setCredentials(decode(source.getCredentials()));
        return dtoMapper.view(source, ConfigurationViews.EmailSender.class);
    }

    public void updateEmailSender(ConfigurationViews.EmailSender request,
                                  UserInfo currentUser) {
        CnfEmailSenders entity = dtoMapper.entity(request, CnfEmailSenders.class);
        entity.setInstId(currentUser.getInstId());
        entity.setId(currentUser.getInstId());
        entity.setCredentials(encode(entity.getCredentials()));
        if (emailSendersService.get(currentUser.getInstId()) == null) {
            requireSaved(emailSendersService.insert(entity));
            return;
        }
        requireSaved(emailSendersService.update(entity));
    }

    public Optional<ConfigurationViews.LdapContext> ldapContext(UserInfo currentUser) {
        CnfLdapContext source = ldapContextService.get(currentUser.getInstId());
        if (source == null) {
            return Optional.empty();
        }
        source.setCredentials(decode(source.getCredentials()));
        return Optional.of(dtoMapper.view(source, ConfigurationViews.LdapContext.class));
    }

    public void updateLdapContext(ConfigurationViews.LdapContext request,
                                  UserInfo currentUser) {
        CnfLdapContext entity = dtoMapper.entity(request, CnfLdapContext.class);
        entity.setInstId(currentUser.getInstId());
        entity.setId(currentUser.getInstId());
        entity.setCredentials(encode(entity.getCredentials()));
        boolean saved = ldapContextService.get(currentUser.getInstId()) == null
                ? ldapContextService.insert(entity)
                : ldapContextService.update(entity);
        requireSaved(saved);
    }

    public boolean testLdapContext(UserInfo currentUser) {
        CnfLdapContext source = ldapContextService.get(currentUser.getInstId());
        if (source == null) {
            return false;
        }
        String credentials = decode(source.getCredentials());
        LdapUtils ldapUtils = createLdapUtils(source, credentials);
        if (ldapUtils == null) {
            return false;
        }
        try {
            return ldapUtils.openConnection() != null;
        } finally {
            ldapUtils.close();
        }
    }

    public Optional<ConfigurationViews.PasswordPolicy> passwordPolicy(UserInfo currentUser) {
        CnfPasswordPolicy source = passwordPolicyService.getPasswordPolicy();
        return source == null ? Optional.empty()
                : Optional.of(dtoMapper.view(source,
                ConfigurationViews.PasswordPolicy.class));
    }

    public void updatePasswordPolicy(ConfigurationViews.PasswordPolicy request,
                                      UserInfo currentUser) {
        CnfPasswordPolicy entity = dtoMapper.entity(request, CnfPasswordPolicy.class);
        CnfPasswordPolicy existing = passwordPolicyService.getPasswordPolicy();
        if (existing == null) {
            throw new NotFoundException("PASSWORD_POLICY_NOT_FOUND",
                    "Password policy was not found");
        }
        entity.setId(existing.getId());
        requireSaved(passwordPolicyService.update(entity));
    }

    public Optional<ConfigurationViews.SmsProvider> smsProvider(UserInfo currentUser) {
        CnfSmsProvider source = smsProviderService.get(currentUser.getInstId());
        if (source == null) {
            return Optional.empty();
        }
        if (StringUtils.isNotBlank(source.getId())) {
            source.setAppSecret(decode(source.getAppSecret()));
        }
        return Optional.of(dtoMapper.view(source,
                ConfigurationViews.SmsProvider.class));
    }

    public void updateSmsProvider(ConfigurationViews.SmsProvider request,
                                  UserInfo currentUser) {
        CnfSmsProvider entity = dtoMapper.entity(request, CnfSmsProvider.class);
        entity.setInstId(currentUser.getInstId());
        entity.setId(currentUser.getInstId());
        entity.setAppSecret(encode(entity.getAppSecret()));
        boolean saved = smsProviderService.get(currentUser.getInstId()) == null
                ? smsProviderService.insert(entity)
                : smsProviderService.update(entity);
        requireSaved(saved);
    }

    public InstitutionView institution(UserInfo currentUser) {
        Institutions source = institutionsService.get(currentUser.getInstId());
        if (source == null) {
            throw new NotFoundException("INSTITUTION_NOT_FOUND",
                    "Institution was not found");
        }
        return dtoMapper.view(source, InstitutionView.class);
    }

    public void updateInstitution(InstitutionView request, UserInfo currentUser) {
        Institutions entity = dtoMapper.entity(request, Institutions.class);
        entity.setId(currentUser.getInstId());
        requireSaved(institutionsService.update(entity));
        institutionsService.clearInstitutionsCache(currentUser.getInstId());
    }

    public PageResult<ConfigurationViews.SocialProvider> socialProviders(
            SocialProviderQuery query, UserInfo currentUser) {
        SocialsProvider filter = socialFilter(query, currentUser.getInstId());
        return PageResult.from(socialsProviderService.fetchPageResults(filter),
                source -> dtoMapper.view(source,
                        ConfigurationViews.SocialProvider.class));
    }

    public boolean hasSocialProvider(SocialProviderQuery query,
                                     UserInfo currentUser) {
        SocialsProvider filter = socialFilter(query, currentUser.getInstId());
        return !socialsProviderService.query(filter).isEmpty();
    }

    private SocialsProvider socialFilter(SocialProviderQuery query, String instId) {
        SocialsProvider filter = new SocialsProvider();
        filter.setId(query.id());
        filter.setProvider(query.provider());
        filter.setProviderName(query.providerName());
        filter.setDisplay(query.display());
        if (query.status() != null) {
            filter.setStatus(query.status());
        }
        filter.setInstId(instId);
        if (query.pageSize() != null && query.pageSize() > 0) {
            filter.setPageSize(query.pageSize());
        }
        if (query.pageNumber() != null && query.pageNumber() > 0) {
            filter.setPageNumber(query.pageNumber());
        }
        if (query.startRow() != null && query.startRow() > 0) {
            filter.setStartRow(query.startRow());
        }
        if (query.rows() != null && query.rows() > 0) {
            filter.setRows(query.rows());
        }
        filter.setSortKey(query.sortKey());
        filter.setSortOrder(query.sortOrder());
        return filter;
    }

    public ConfigurationViews.SocialProvider socialProvider(String id,
                                                            UserInfo currentUser) {
        SocialsProvider source = socialsProviderService.get(id, currentUser.getInstId());
        if (source == null) {
            throw new NotFoundException("SOCIAL_PROVIDER_NOT_FOUND",
                    "Social provider was not found");
        }
        source.setClientSecret(decode(source.getClientSecret()));
        return dtoMapper.view(source, ConfigurationViews.SocialProvider.class);
    }

    public void createSocialProvider(ConfigurationViews.SocialProvider request,
                                     UserInfo currentUser) {
        SocialsProvider entity = dtoMapper.entity(request, SocialsProvider.class);
        entity.setInstId(currentUser.getInstId());
        entity.setClientSecret(encode(entity.getClientSecret()));
        requireSaved(socialsProviderService.insert(entity));
    }

    public void updateSocialProvider(ConfigurationViews.SocialProvider request,
                                     UserInfo currentUser) {
        SocialsProvider existing = socialsProviderService.get(
                request.id(), currentUser.getInstId());
        if (existing == null) {
            throw new NotFoundException("SOCIAL_PROVIDER_NOT_FOUND",
                    "Social provider was not found");
        }
        SocialsProvider entity = dtoMapper.entity(request, SocialsProvider.class);
        entity.setInstId(currentUser.getInstId());
        if (StringUtils.isNotBlank(entity.getClientSecret())) {
            entity.setClientSecret(encode(entity.getClientSecret()));
        }
        requireSaved(socialsProviderService.update(entity));
    }

    public void deleteSocialProviders(java.util.List<String> ids,
                                      UserInfo currentUser) {
        requireSaved(socialsProviderService.deleteBatch(ids, currentUser.getInstId()));
    }

    private LdapUtils createLdapUtils(CnfLdapContext source, String credentials) {
        if (LdapUtils.Product.ActiveDirectory.equalsIgnoreCase(source.getProduct())) {
            return new ActiveDirectoryUtils(
                    source.getProviderUrl(),
                    source.getPrincipal(),
                    credentials,
                    source.getBasedn(),
                    source.getMsadDomain());
        }
        if (LdapUtils.Product.OpenLDAP.equalsIgnoreCase(source.getProduct())
                || LdapUtils.Product.StandardLDAP.equalsIgnoreCase(source.getProduct())) {
            return new LdapUtils(
                    source.getProviderUrl(),
                    source.getPrincipal(),
                    credentials,
                    source.getBasedn());
        }
        return null;
    }

    private String decode(String value) {
        return StringUtils.isBlank(value) ? value : passwordReciprocal.decoder(value);
    }

    private String encode(String value) {
        return StringUtils.isBlank(value) ? value : passwordReciprocal.encode(value);
    }

    private void requireSaved(boolean saved) {
        if (!saved) {
            throw new ConflictException("CONFIG_SAVE_FAILED",
                    "Configuration could not be saved");
        }
    }
}
