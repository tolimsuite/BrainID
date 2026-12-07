package cn.tolim.brainid.communal.protocol.saml20.provider;

import org.opensaml.saml.saml2.core.Audience;
import org.opensaml.saml.saml2.core.AudienceRestriction;
import org.opensaml.saml.saml2.core.Conditions;
import org.opensaml.saml.saml2.core.impl.AudienceBuilder;
import org.opensaml.saml.saml2.core.impl.AudienceRestrictionBuilder;
import org.opensaml.saml.saml2.core.impl.ConditionsBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public class ConditionsGenerator {
    private static final Logger logger = LoggerFactory.getLogger(ConditionsGenerator.class);

    public Conditions generateConditions(String audienceUrl, int validInSeconds) {
        Instant now = Instant.now();
        Conditions conditions = new ConditionsBuilder().buildObject();
        conditions.setNotBefore(now);
        conditions.setNotOnOrAfter(now.plus(validInSeconds, ChronoUnit.SECONDS));

        AudienceRestriction audienceRestriction = builderAudienceRestriction(audienceUrl);
        conditions.getAudienceRestrictions().add(audienceRestriction);

        return conditions;
    }

    public AudienceRestriction builderAudienceRestriction(String audienceUrl) {
        AudienceRestriction audienceRestriction = new AudienceRestrictionBuilder().buildObject();

        Audience audience = new AudienceBuilder().buildObject();
        audience.setURI(audienceUrl);

        audienceRestriction.getAudiences().add(audience);
        logger.debug("Audience URL {}", audienceUrl);
        return audienceRestriction;

    }
}