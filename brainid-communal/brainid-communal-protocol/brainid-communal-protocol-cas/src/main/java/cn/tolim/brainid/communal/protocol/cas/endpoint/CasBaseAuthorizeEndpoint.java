package cn.tolim.brainid.communal.protocol.cas.endpoint;

import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.http.HttpRequestAdapter;
import cn.tolim.brainid.communal.core.http.HttpResponseAdapter;
import cn.tolim.brainid.communal.data.apps.service.AppsCasDetailsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AuthorizeBaseEndpoint;
import cn.tolim.brainid.communal.protocol.cas.ticket.TicketServices;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;

public class CasBaseAuthorizeEndpoint extends AuthorizeBaseEndpoint {
    static final Logger _logger = LoggerFactory.getLogger(CasBaseAuthorizeEndpoint.class);

    @Autowired
    protected AppsCasDetailsService casDetailsService;

    @Autowired
    protected UserInfoService userInfoService;

    @Autowired
    @Qualifier("casTicketServices")
    protected TicketServices ticketServices;

    @Autowired
    @Qualifier("casTicketGrantingTicketServices")
    protected TicketServices casTicketGrantingTicketServices;

    @Autowired
    protected SessionManager sessionManager;

    @Autowired
    @Qualifier("casProxyGrantingTicketServices")
    protected TicketServices casProxyGrantingTicketServices;

    @Autowired
    protected HttpResponseAdapter httpResponseAdapter;

    @Autowired
    protected HttpRequestAdapter httpRequestAdapter;

}
