package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

public class ExactMatchRedirectResolver extends DefaultRedirectResolver {

    @Override
    protected boolean redirectMatches(String requestedRedirect, String redirectUri) {
        return requestedRedirect.equals(redirectUri);
    }

}
