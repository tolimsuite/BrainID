package cn.tolim.brainid.communal.data.radius;

import java.util.List;
import java.util.Optional;

public interface RadiusClientRepository {

    List<RadiusClient> findActive(String instId);

    List<RadiusClient> page(String instId, int limit, int offset);

    long count(String instId);

    Optional<RadiusClient> find(String instId, String id);

    RadiusClient insert(RadiusClient client);

    boolean update(RadiusClient client);

    boolean delete(String instId, String id);
}