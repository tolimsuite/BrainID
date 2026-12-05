package cn.tolim.brainid.communal.protocol.oauth20.par;

import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidRequestException;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class DefaultAuthorizationParametersResolver implements AuthorizationParametersResolver {

    private final ParService parService;

    private final RequestObjectParser requestObjectParser;

    public DefaultAuthorizationParametersResolver(ParService parService,
                                                  RequestObjectParser requestObjectParser) {
        this.parService = parService;
        this.requestObjectParser = requestObjectParser;
    }

    @Override
    public Map<String, String> resolve(Map<String, String> parameters) {
        String requestUri = parameters.get(OAuth2Constants.PARAMETER.REQUEST_URI);
        String request = parameters.get(OAuth2Constants.PARAMETER.REQUEST);
        boolean hasRequestUri = StringUtils.isNotBlank(requestUri);
        boolean hasRequest = StringUtils.isNotBlank(request);
        if (hasRequestUri && hasRequest) {
            throw new InvalidRequestException("request and request_uri cannot be used together");
        }
        Map<String, String> resolved = parameters;
        if (hasRequestUri) {
            Map<String, String> pushed = parService.resolve(
                    requestUri, parameters.get(OAuth2Constants.PARAMETER.CLIENT_ID));
            resolved = mergePushed(pushed, parameters);
        }
        if (hasRequest) {
            resolved = requestObjectParser.merge(request, resolved);
        }
        return resolved;
    }

    private static Map<String, String> mergePushed(Map<String, String> pushed, Map<String, String> query) {
        Map<String, String> merged = new LinkedHashMap<>(query);
        merged.remove(OAuth2Constants.PARAMETER.REQUEST_URI);
        for (Map.Entry<String, String> parameter : pushed.entrySet()) {
            String existing = merged.get(parameter.getKey());
            if (existing != null && !existing.equals(parameter.getValue())) {
                throw new InvalidRequestException(
                        "The request_uri conflicts with the request parameter " + parameter.getKey());
            }
            merged.put(parameter.getKey(), parameter.getValue());
        }
        return merged;
    }
}