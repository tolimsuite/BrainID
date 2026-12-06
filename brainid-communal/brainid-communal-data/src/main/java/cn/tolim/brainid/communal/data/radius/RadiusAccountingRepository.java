package cn.tolim.brainid.communal.data.radius;

public interface RadiusAccountingRepository {

    void save(RadiusAccountingEvent event);
}