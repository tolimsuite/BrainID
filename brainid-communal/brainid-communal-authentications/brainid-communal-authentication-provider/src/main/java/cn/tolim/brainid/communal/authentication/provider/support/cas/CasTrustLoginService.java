package cn.tolim.brainid.communal.authentication.provider.support.cas;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.apereo.cas.client.validation.Assertion;
import org.apereo.cas.client.validation.Cas20ServiceTicketValidator;
import org.apereo.cas.client.validation.TicketValidationException;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CasTrustLoginService {
    private static final Logger _logger = LoggerFactory.getLogger(CasTrustLoginService.class);

    String service;

    Cas20ServiceTicketValidator cas20ServiceTicketValidator;

    public CasTrustLoginService(String casServerUrlPrefix, String service) {
        this.service = service;
        this.cas20ServiceTicketValidator = new Cas20ServiceTicketValidator(casServerUrlPrefix);
    }

    public String buildLoginUser(String ticket) {
        if (StringUtils.isBlank(ticket)) {
            throw new ValidationException("CAS_TICKET_REQUIRED", "CAS ticket is required");
        }
        _logger.debug("build Login User .");
        String user = null;
        Assertion assertion;
        try {
            assertion = cas20ServiceTicketValidator.validate(ticket, service);
            if (assertion != null) {
                user = assertion.getPrincipal().getName();
            }
        } catch (TicketValidationException e) {
            _logger.warn("CAS ticket validation failed for service {}", service);
            throw new ValidationException(
                    "CAS_TICKET_INVALID", "CAS ticket could not be validated", e);
        }
        if (StringUtils.isBlank(user)) {
            throw new ValidationException(
                    "CAS_TICKET_INVALID", "CAS ticket could not be validated");
        }

        _logger.debug("CAS ticket validated");
        return user;
    }

}
