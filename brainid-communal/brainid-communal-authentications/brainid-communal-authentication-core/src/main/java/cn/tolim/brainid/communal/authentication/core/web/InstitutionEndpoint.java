package cn.tolim.brainid.communal.authentication.core.web;

import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.data.common.entity.Message;
import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import cn.tolim.brainid.communal.data.organization.service.InstitutionsService;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/inst")
public class InstitutionEndpoint {
    public static final String HEADER_HOST = "host";
    public static final String HEADER_HOSTNAME = "hostname";
    private static final Logger _logger = LoggerFactory.getLogger(InstitutionEndpoint.class);
    @Autowired
    InstitutionsService institutionsService;

    @Autowired
    ApplicationConfig applicationConfig;

    @GetMapping(value = {"/get"})
    public Message<Institutions> get(
            HttpServletRequest request,
            @RequestHeader(value = "Origin", required = false) String originURL,
            @RequestHeader(value = HEADER_HOSTNAME, required = false) String headerHostName,
            @RequestHeader(value = HEADER_HOST, required = false) String headerHost) {
        _logger.debug("get Institution");

        String host = headerHostName;
        _logger.trace("hostname {}", host);
        if (StringUtils.isEmpty(host)) {
            host = headerHost;
            _logger.trace("host {}", host);
        }

        if (StringUtils.isEmpty(host)) {
            host = applicationConfig.getDomainName();
            _logger.trace("config domain {}", host);
        }

        if (host.indexOf(":") > -1) {
            host = host.split(":")[0];
            _logger.trace("domain split {}", host);
        }

        Institutions inst = institutionsService.get(host);
        _logger.debug("inst {}", inst);
        return new Message<>(inst);
    }
}
