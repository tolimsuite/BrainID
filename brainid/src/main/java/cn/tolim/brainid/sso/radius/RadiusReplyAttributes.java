package cn.tolim.brainid.sso.radius;

import org.apache.commons.lang3.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class RadiusReplyAttributes {

    private static final int INTEGER_LENGTH = 4;

    private final List<RadiusAttribute> accessAcceptAttributes;

    public RadiusReplyAttributes(long sessionTimeoutSeconds, String filterId,
                                 String replyMessage) {
        if (sessionTimeoutSeconds < 0 || sessionTimeoutSeconds > 0xFFFFFFFFL) {
            throw new IllegalStateException(
                    "brainid.radius.session-timeout-seconds must fit an unsigned 32-bit value; got "
                            + sessionTimeoutSeconds);
        }
        List<RadiusAttribute> attributes = new ArrayList<>(3);
        if (StringUtils.isNotBlank(replyMessage)) {
            attributes.add(new RadiusAttribute(RadiusProtocol.ATTRIBUTE_REPLY_MESSAGE,
                    replyMessage.getBytes(StandardCharsets.UTF_8)));
        }
        if (StringUtils.isNotBlank(filterId)) {
            attributes.add(new RadiusAttribute(RadiusProtocol.ATTRIBUTE_FILTER_ID,
                    filterId.getBytes(StandardCharsets.UTF_8)));
        }
        if (sessionTimeoutSeconds > 0) {
            attributes.add(new RadiusAttribute(RadiusProtocol.ATTRIBUTE_SESSION_TIMEOUT,
                    encodeInteger(sessionTimeoutSeconds)));
        }
        this.accessAcceptAttributes = List.copyOf(attributes);
    }

    public List<RadiusAttribute> accessAccept() {
        return accessAcceptAttributes;
    }

    private static byte[] encodeInteger(long value) {
        return new byte[]{
                (byte) (value >>> 24), (byte) (value >>> 16), (byte) (value >>> 8), (byte) value};
    }
}