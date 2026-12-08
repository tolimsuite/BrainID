package cn.tolim.brainid.protocol.scim.domain;

public record ScimPage(int startIndex, int count) {

    public static final int DEFAULT_START_INDEX = 1;
    public static final int DEFAULT_COUNT = 100;
    public static final int MAX_COUNT = 100;

    public ScimPage {
        // RFC 7644 section 3.4.2.4: values below the minimum are interpreted as the minimum.
        startIndex = Math.max(startIndex, DEFAULT_START_INDEX);
        count = Math.min(Math.max(count, 0), MAX_COUNT);
    }

    public long offset() {
        return (long) startIndex - DEFAULT_START_INDEX;
    }
}