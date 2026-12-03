package cn.tolim.brainid.communal.data.account.service.impl;

import cn.tolim.brainid.communal.crypto.password.PasswordGen;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.account.service.PasswordPolicyValidatorService;
import cn.tolim.brainid.communal.data.cnf.entity.CnfPasswordPolicy;
import cn.tolim.brainid.communal.data.cnf.service.CnfPasswordPolicyService;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import org.apache.commons.lang3.StringUtils;
import org.passay.DefaultPasswordValidator;
import org.passay.PasswordData;
import org.passay.PasswordValidator;
import org.passay.RuleResultDetail;
import org.passay.ValidationResult;
import org.passay.resolver.MessageResolver;
import org.passay.resolver.PropertiesMessageResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.context.NoSuchMessageException;
import org.springframework.context.support.MessageSourceAccessor;

import java.util.Locale;

public class PasswordPolicyValidatorServiceImpl implements PasswordPolicyValidatorService {
    public static final String PASSWORD_POLICY_VALIDATE_RESULT = "PASSWORD_POLICY_SESSION_VALIDATE_RESULT_KEY";
    static final Logger _logger = LoggerFactory.getLogger(PasswordPolicyValidatorServiceImpl.class);
    CnfPasswordPolicyService cnfPasswordPolicyService;
    MessageSource messageSource;

    public PasswordPolicyValidatorServiceImpl() {
    }

    public PasswordPolicyValidatorServiceImpl(CnfPasswordPolicyService cnfPasswordPolicyService, MessageSource messageSource) {
        this.messageSource = messageSource;
        this.cnfPasswordPolicyService = cnfPasswordPolicyService;

    }

    @Override
    public CnfPasswordPolicy getPasswordPolicy() {
        return cnfPasswordPolicyService.getPasswordPolicy();
    }


    @Override
    public boolean validator(ChangePassword changePassword) {


        String password = changePassword.getPassword();
        String username = changePassword.getUsername();

        if (StringUtils.isBlank(username)) {
            _logger.debug("username  is Empty ");
            return false;
        }

        if (StringUtils.isBlank(password)) {
            _logger.debug("password  is Empty ");
            return false;
        }

        PasswordValidator validator = new DefaultPasswordValidator(
                new PasswordPolicyMessageResolver(messageSource), cnfPasswordPolicyService.getPasswordPolicyRuleList());

        ValidationResult result = validator.validate(new PasswordData(username, password));

        if (result.isValid()) {
            _logger.debug("Password is valid");
            return true;
        } else {
            _logger.debug("Invalid password:");
            String passwordPolicyMessage = "";
            for (String msg : result.getMessages()) {
                passwordPolicyMessage = passwordPolicyMessage + msg + "<br>";
                _logger.debug("Rule Message {}", msg);
            }
            WebContext.setAttribute(PasswordPolicyValidatorServiceImpl.PASSWORD_POLICY_VALIDATE_RESULT, passwordPolicyMessage);
            return false;
        }
    }


    @Override
    public String generateRandomPassword() {
        CnfPasswordPolicy passwordPolicy = cnfPasswordPolicyService.getPasswordPolicy();

        PasswordGen passwordGen = new PasswordGen(
                passwordPolicy.getRandomPasswordLength()
        );

        return passwordGen.gen(
                passwordPolicy.getLowerCase(),
                passwordPolicy.getUpperCase(),
                passwordPolicy.getDigits(),
                passwordPolicy.getSpecialChar());
    }

    public class PasswordPolicyMessageResolver implements MessageResolver {

        private final MessageSourceAccessor messageSourceAccessor;

        private final MessageResolver fallbackMessageResolver = new PropertiesMessageResolver();

        public PasswordPolicyMessageResolver(final MessageSource messageSource) {
            this.messageSourceAccessor = new MessageSourceAccessor(messageSource);
        }

        public PasswordPolicyMessageResolver(final MessageSource messageSource, final Locale locale) {
            this.messageSourceAccessor = new MessageSourceAccessor(messageSource, locale);
        }

        @Override
        public String resolve(final RuleResultDetail detail) {
            try {
                return this.messageSourceAccessor.getMessage("PasswordPolicy." + detail.getErrorCode(), detail.getValues());
            } catch (NoSuchMessageException e) {
                return this.fallbackMessageResolver.resolve(detail);
            }
        }
    }

}
