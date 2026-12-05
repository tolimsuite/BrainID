package cn.tolim.brainid.communal.data.risk;

public interface QuotaService {

    void check(String instId, String quotaKey, long increment);
}