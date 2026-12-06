package cn.tolim.brainid.sso.radius;

public record RadiusAttribute(int type, byte[] value) {

    public RadiusAttribute {
        value = value.clone();
    }

    @Override
    public byte[] value() {
        return value.clone();
    }
}