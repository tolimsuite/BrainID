package cn.tolim.brainid.communal.protocol.authorize.singlelogout;

import cn.tolim.brainid.communal.authentication.core.session.VisitedDto;
import cn.tolim.brainid.communal.core.http.HttpRequestAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;

import java.util.Map;

public abstract class SingleLogout {
    private static final Logger _logger = LoggerFactory.getLogger(SingleLogout.class);

    public abstract void sendRequest(Authentication authentication, VisitedDto visited);

    public void postMessage(String url, Map<String, Object> paramMap) {
        _logger.debug("post logout message to url {}", url);
        (new HttpRequestAdapter()).post(url, paramMap);
    }
}
