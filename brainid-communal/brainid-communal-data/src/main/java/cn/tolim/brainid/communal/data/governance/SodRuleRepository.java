package cn.tolim.brainid.communal.data.governance;

import java.util.List;

public interface SodRuleRepository {

    List<SodRule> page(String instId, int offset, int limit);

    List<SodRule> enabled(String instId);

    long count(String instId);

    SodRule find(String instId, String id);

    SodRule insert(SodRule rule);

    SodRule update(SodRule rule);

    boolean delete(String instId, String id);
}