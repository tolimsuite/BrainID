package cn.tolim.brainid.communal.authentication.core.jwt;

public interface RefreshTokenRegistry {

    void register(String sessionId, String tokenId);

    boolean rotate(String sessionId, String currentTokenId, String nextTokenId);

    void revoke(String sessionId);
}
