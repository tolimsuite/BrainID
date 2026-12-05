package cn.tolim.brainid.communal.data.risk;

public interface IpRegionResolver {

    RegionSnapshot region(String ipAddress);

    record RegionSnapshot(String country, String province, String city) {
    }
}