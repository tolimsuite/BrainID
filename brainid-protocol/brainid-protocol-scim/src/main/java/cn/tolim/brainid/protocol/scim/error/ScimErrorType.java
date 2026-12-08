package cn.tolim.brainid.protocol.scim.error;

public enum ScimErrorType {

    INVALID_FILTER("invalidFilter", 400),
    INVALID_PATH("invalidPath", 400),
    INVALID_VALUE("invalidValue", 400),
    INVALID_SYNTAX("invalidSyntax", 400),
    MUTABILITY("mutability", 400),
    UNIQUENESS("uniqueness", 409),
    TOO_MANY("tooMany", 400),
    PRECONDITION_FAILED(null, 412),
    UNSUPPORTED_MEDIA_TYPE(null, 415);

    private final String scimType;
    private final int status;

    ScimErrorType(String scimType, int status) {
        this.scimType = scimType;
        this.status = status;
    }

    public String scimType() {
        return scimType;
    }

    public int status() {
        return status;
    }
}