package cn.tolim.brainid.sso.radius;

import java.util.ArrayList;
import java.util.List;

public record RadiusPacket(
        int code,
        int identifier,
        byte[] authenticator,
        List<RadiusAttribute> attributes) {

    public RadiusPacket {
        authenticator = authenticator.clone();
    }

    @Override
    public byte[] authenticator() {
        return authenticator.clone();
    }

    public List<RadiusAttribute> attributes(int type) {
        List<RadiusAttribute> matching = new ArrayList<>();
        for (RadiusAttribute attribute : attributes) {
            if (attribute.type() == type) {
                matching.add(attribute);
            }
        }
        return matching;
    }
}