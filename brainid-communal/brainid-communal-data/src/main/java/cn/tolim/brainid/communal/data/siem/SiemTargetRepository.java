package cn.tolim.brainid.communal.data.siem;

import java.util.List;
import java.util.Optional;

public interface SiemTargetRepository {

    void insert(SiemTarget target);

    Optional<SiemTarget> find(String instId, String id);

    boolean update(SiemTarget target);

    boolean delete(String instId, String id);

    List<SiemTarget> page(String instId, int limit, int offset);

    long count(String instId);

    List<SiemTarget> active();
}