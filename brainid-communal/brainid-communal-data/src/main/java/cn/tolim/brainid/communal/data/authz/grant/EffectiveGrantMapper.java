package cn.tolim.brainid.communal.data.authz.grant;

import cn.tolim.brainid.communal.data.jpa.IJpaMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface EffectiveGrantMapper extends IJpaMapper<EffectiveGrantRow, String> {

    List<EffectiveGrantRow> findEffectiveGrants(@Param("instId") String instId,
                                                @Param("appId") String appId,
                                                @Param("userId") String userId);
}
