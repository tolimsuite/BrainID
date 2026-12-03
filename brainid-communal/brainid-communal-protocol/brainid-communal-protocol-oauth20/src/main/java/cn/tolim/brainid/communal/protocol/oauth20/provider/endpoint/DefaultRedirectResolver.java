package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidGrantException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidRequestException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.OAuth2Exception;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.RedirectMismatchException;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

public class DefaultRedirectResolver implements RedirectResolver {

    private Collection<String> redirectGrantTypes = Arrays.asList("authorization_code");

    public void setRedirectGrantTypes(Collection<String> redirectGrantTypes) {
        this.redirectGrantTypes = new HashSet<String>(redirectGrantTypes);
    }

    @Override
    public String resolveRedirect(String requestedRedirect, ClientDetails client) throws OAuth2Exception {

        Set<String> authorizedGrantTypes = client.getAuthorizedGrantTypes();
        if (authorizedGrantTypes.isEmpty()) {
            throw new InvalidGrantException("A client must have at least one authorized grant type.");
        }
        if (!containsRedirectGrantType(authorizedGrantTypes)) {
            throw new InvalidGrantException(
                    "A redirect_uri can only be used by implicit or authorization_code grant types.");
        }

        Set<String> redirectUris = client.getRegisteredRedirectUri();

        if (redirectUris == null || redirectUris.isEmpty()) {
            throw new InvalidRequestException("No redirect URI is registered for the client.");
        }
        return obtainMatchingRedirect(redirectUris, requestedRedirect);

    }

    private boolean containsRedirectGrantType(Set<String> grantTypes) {
        for (String type : grantTypes) {
            if (redirectGrantTypes.contains(type)) {
                return true;
            }
        }
        return false;
    }

    protected boolean redirectMatches(String requestedRedirect, String redirectUri) {
        return requestedRedirect.equals(redirectUri);
    }

    protected boolean hostMatches(String registered, String requested) {
        return registered.equals(requested);
    }

    private String obtainMatchingRedirect(Set<String> redirectUris, String requestedRedirect) {
        Assert.notEmpty(redirectUris, "Redirect URIs cannot be empty");

        if (redirectUris.size() == 1 && requestedRedirect == null) {
            return redirectUris.iterator().next();
        }
        for (String redirectUri : redirectUris) {
            if (requestedRedirect != null && redirectMatches(requestedRedirect, redirectUri)) {
                return requestedRedirect;
            }
        }
        throw new RedirectMismatchException("Invalid redirect: " + requestedRedirect
                + " does not match one of the registered values: " + redirectUris.toString());
    }
}
