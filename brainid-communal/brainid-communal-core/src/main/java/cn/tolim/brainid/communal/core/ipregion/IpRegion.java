package cn.tolim.brainid.communal.core.ipregion;

import java.util.Objects;

public record IpRegion(String country, String province, String city, String isp, String isoCode) {

    private static final String RESERVED_COUNTRY = "Reserved";

    public IpRegion {
        Objects.requireNonNull(country, "country must not be null");
        Objects.requireNonNull(province, "province must not be null");
        Objects.requireNonNull(city, "city must not be null");
        Objects.requireNonNull(isp, "isp must not be null");
        Objects.requireNonNull(isoCode, "isoCode must not be null");
    }

    // ip2region reports private and special-purpose ranges with the country field "Reserved"
    public boolean isReserved() {
        return RESERVED_COUNTRY.equals(country);
    }
}