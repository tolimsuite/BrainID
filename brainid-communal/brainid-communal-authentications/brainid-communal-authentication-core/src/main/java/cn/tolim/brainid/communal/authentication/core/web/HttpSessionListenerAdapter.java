package cn.tolim.brainid.communal.authentication.core.web;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.core.util.date.DateUtils;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import jakarta.servlet.annotation.WebListener;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;

import java.util.Date;

@WebListener
public class HttpSessionListenerAdapter implements HttpSessionListener {
    private static final Logger _logger = LoggerFactory.getLogger(HttpSessionListenerAdapter.class);

    public HttpSessionListenerAdapter() {
        super();
        _logger.debug("SessionListenerAdapter inited . ");
    }

    @Override
    public void sessionCreated(HttpSessionEvent sessionEvent) {
        _logger.trace("new session Created :" + sessionEvent.getSession().getId());
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent sessionEvent) {
        HttpSession session = sessionEvent.getSession();
        Authentication authentication = (Authentication) session.getAttribute(WebConstants.AUTHENTICATION);
        Object principal = authentication == null ? null : authentication.getPrincipal();
        _logger.trace("principal {}", principal);
        if (principal != null) {
            if (principal instanceof SignPrincipal && ((SignPrincipal) principal).getUserInfo() != null) {
                SignPrincipal signPrincipal = (SignPrincipal) principal;
                _logger.trace("{} HttpSession Id  {} for userId  {} , username {} @Ticket {} Destroyed",
                        DateUtils.formatDateTime(new Date()),
                        session.getId(),
                        signPrincipal.getUserInfo().getId(),
                        signPrincipal.getUserInfo().getUsername(),
                        signPrincipal.getSessionId());
            } else if (principal instanceof User) {
                User user = (User) principal;
                _logger.trace("{} HttpSession Id  {} for username {} Destroyed",
                        DateUtils.formatDateTime(new Date()),
                        session.getId(),
                        user.getUsername());
            } else {
                _logger.trace("{} HttpSession Id  {} for principal {} Destroyed",
                        DateUtils.formatDateTime(new Date()),
                        session.getId(),
                        principal);
            }
        } else {
            _logger.trace("{} HttpSession Id  {} Destroyed",
                    DateUtils.formatDateTime(new Date()),
                    session.getId());
        }
    }

}
