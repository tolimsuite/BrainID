package cn.tolim.brainid.communal.data.radius;

import java.util.List;

public interface RadiusAccountingQueryRepository {

    List<RadiusAccountingRecord> page(String instId, RadiusAccountingFilter filter, int limit,
                                      int offset);

    long count(String instId, RadiusAccountingFilter filter);
}