package cn.tolim.brainid.communal.data.cnf.service.impl;

import cn.tolim.brainid.communal.core.constant.database.ConstsProperties;
import cn.tolim.brainid.communal.data.cnf.entity.CnfPasswordPolicy;
import cn.tolim.brainid.communal.data.cnf.mapper.CnfPasswordPolicyMapper;
import cn.tolim.brainid.communal.data.cnf.service.CnfPasswordPolicyService;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import cn.tolim.brainid.communal.data.jpa.query.LambdaQuery;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.passay.data.EnglishCharacterData;
import org.passay.data.EnglishSequenceData;
import org.passay.dictionary.ArrayWordList;
import org.passay.dictionary.Dictionary;
import org.passay.dictionary.WordListDictionary;
import org.passay.dictionary.sort.ArraysSort;
import org.passay.rule.CharacterOccurrencesRule;
import org.passay.rule.CharacterRule;
import org.passay.rule.DictionaryRule;
import org.passay.rule.IllegalSequenceRule;
import org.passay.rule.LengthRule;
import org.passay.rule.Rule;
import org.passay.rule.UsernameRule;
import org.passay.rule.WhitespaceRule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Repository
public class CnfPasswordPolicyServiceImpl extends JpaServiceImpl<CnfPasswordPolicyMapper, CnfPasswordPolicy, String> implements CnfPasswordPolicyService {
    public static final String TOPWEAKPASSWORD_PROPERTYSOURCE = "classpath:/top_weak_password.txt";
    protected static final Cache<String, CnfPasswordPolicy> passwordPolicyStore =
            Caffeine.newBuilder()
                    .expireAfterWrite(60, TimeUnit.MINUTES)
                    .build();
    static final Logger _logger = LoggerFactory.getLogger(CnfPasswordPolicyServiceImpl.class);
    private static final String PASSWORD_POLICY_KEY = "PASSWORD_POLICY_KEY";
    protected CnfPasswordPolicy passwordPolicy;
    ArrayList<Rule> passwordPolicyRuleList;

    @Override
    public CnfPasswordPolicy getPasswordPolicy() {
        passwordPolicy = passwordPolicyStore.getIfPresent(PASSWORD_POLICY_KEY);

        if (passwordPolicy == null) {
            LambdaQuery<CnfPasswordPolicy> query = new LambdaQuery<>();
            query.notNull(CnfPasswordPolicy::getId);
            passwordPolicy = this.get(query);
            _logger.debug("query PasswordPolicy : {}", passwordPolicy);

            passwordPolicy.setRandomPasswordLength(
                    Math.round(
                            (
                                    passwordPolicy.getMaxLength() +
                                            passwordPolicy.getMinLength()
                            ) / 2
                    )
            );

            passwordPolicyRuleList = new ArrayList<>();
            passwordPolicyRuleList.add(new WhitespaceRule());
            passwordPolicyRuleList.add(new LengthRule(passwordPolicy.getMinLength(), passwordPolicy.getMaxLength()));

            if (passwordPolicy.getUpperCase() > 0) {
                passwordPolicyRuleList.add(new CharacterRule(EnglishCharacterData.UpperCase, passwordPolicy.getUpperCase()));
            }

            if (passwordPolicy.getLowerCase() > 0) {
                passwordPolicyRuleList.add(new CharacterRule(EnglishCharacterData.LowerCase, passwordPolicy.getLowerCase()));
            }

            if (passwordPolicy.getDigits() > 0) {
                passwordPolicyRuleList.add(new CharacterRule(EnglishCharacterData.Digit, passwordPolicy.getDigits()));
            }

            if (passwordPolicy.getSpecialChar() > 0) {
                passwordPolicyRuleList.add(new CharacterRule(EnglishCharacterData.Special, passwordPolicy.getSpecialChar()));
            }

            if (passwordPolicy.getUsername() > 0) {
                passwordPolicyRuleList.add(new UsernameRule());
            }

            if (passwordPolicy.getOccurances() > 0) {
                passwordPolicyRuleList.add(new CharacterOccurrencesRule(passwordPolicy.getOccurances()));
            }

            if (passwordPolicy.getAlphabetical() > 0) {
                passwordPolicyRuleList.add(new IllegalSequenceRule(EnglishSequenceData.Alphabetical, 4, false));
            }

            if (passwordPolicy.getNumerical() > 0) {
                passwordPolicyRuleList.add(new IllegalSequenceRule(EnglishSequenceData.Numerical, 4, false));
            }

            if (passwordPolicy.getQwerty() > 0) {
                passwordPolicyRuleList.add(new IllegalSequenceRule(EnglishSequenceData.USQwerty, 4, false));
            }

            if (passwordPolicy.getDictionary() > 0) {
                String dictionaryPath =
                        ConstsProperties.classPathResource(TOPWEAKPASSWORD_PROPERTYSOURCE);
                try {
                    ClassPathResource dictFile = new ClassPathResource(dictionaryPath);
                    String[] words;
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                            dictFile.getInputStream(), StandardCharsets.UTF_8))) {
                        words = reader.lines()
                                .filter(line -> !line.isBlank())
                                .toArray(String[]::new);
                    }
                    Dictionary dictionary = new WordListDictionary(
                            new ArrayWordList(words, true, new ArraysSort()));
                    passwordPolicyRuleList.add(new DictionaryRule(dictionary));
                } catch (IOException e) {
                    _logger.error("Failed to load weak password dictionary from {}", dictionaryPath, e);
                    throw new IllegalStateException(
                            "Failed to load weak password dictionary from " + dictionaryPath, e);
                }
            }

            passwordPolicyStore.put(PASSWORD_POLICY_KEY, passwordPolicy);
        }
        return passwordPolicy;
    }


    @Override
    public List<Rule> getPasswordPolicyRuleList() {
        getPasswordPolicy();
        return passwordPolicyRuleList;
    }

    @Override
    public void buildTipMessage(CnfPasswordPolicy passwordPolicy) {

        List<String> policMessageList = new ArrayList<>();

        String msg;
        if (passwordPolicy.getMinLength() != 0) {
            msg = WebContext.getI18nValue("PasswordPolicy.TOO_SHORT",
                    new Object[]{passwordPolicy.getMinLength()});
            policMessageList.add(msg);
        }
        if (passwordPolicy.getMaxLength() != 0) {
            msg = WebContext.getI18nValue("PasswordPolicy.TOO_LONG",
                    new Object[]{passwordPolicy.getMaxLength()});
            policMessageList.add(msg);
        }

        if (passwordPolicy.getLowerCase() > 0) {
            msg = WebContext.getI18nValue("PasswordPolicy.INSUFFICIENT_LOWERCASE",
                    new Object[]{passwordPolicy.getLowerCase()});
            policMessageList.add(msg);
        }

        if (passwordPolicy.getUpperCase() > 0) {
            msg = WebContext.getI18nValue("PasswordPolicy.INSUFFICIENT_UPPERCASE",
                    new Object[]{passwordPolicy.getUpperCase()});
            policMessageList.add(msg);
        }

        if (passwordPolicy.getDigits() > 0) {
            msg = WebContext.getI18nValue("PasswordPolicy.INSUFFICIENT_DIGIT",
                    new Object[]{passwordPolicy.getDigits()});
            policMessageList.add(msg);
        }

        if (passwordPolicy.getSpecialChar() > 0) {
            msg = WebContext.getI18nValue("PasswordPolicy.INSUFFICIENT_SPECIAL",
                    new Object[]{passwordPolicy.getSpecialChar()});
            policMessageList.add(msg);
        }

        if (passwordPolicy.getExpiration() > 0) {
            msg = WebContext.getI18nValue("PasswordPolicy.INSUFFICIENT_EXPIRES_DAY",
                    new Object[]{passwordPolicy.getExpiration()});
            policMessageList.add(msg);
        }

        passwordPolicy.setPolicMessageList(policMessageList);
    }

}
