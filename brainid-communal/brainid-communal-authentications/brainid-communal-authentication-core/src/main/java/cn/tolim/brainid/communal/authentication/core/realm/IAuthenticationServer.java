package cn.tolim.brainid.communal.authentication.core.realm;

public interface IAuthenticationServer {

    public boolean authenticate(String username, String password);

    public boolean isMapping();
}
