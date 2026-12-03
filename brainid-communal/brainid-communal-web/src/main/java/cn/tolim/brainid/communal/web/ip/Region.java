package cn.tolim.brainid.communal.web.ip;

public class Region {

    String country;

    String province;

    String city;

    String addr;

    public Region() {

    }

    public Region(String addr) {
        this.addr = addr;
    }

    public Region(String country, String province, String city, String addr) {
        super();
        this.country = country;
        this.province = province;
        this.city = city;
        this.addr = addr;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getProvince() {
        return province;
    }

    public void setProvince(String province) {
        this.province = province;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getAddr() {
        return addr;
    }

    public void setAddr(String addr) {
        this.addr = addr;
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("Region [country=");
        builder.append(country);
        builder.append(", province=");
        builder.append(province);
        builder.append(", city=");
        builder.append(city);
        builder.append(", addr=");
        builder.append(addr);
        builder.append("]");
        return builder.toString();
    }

}
