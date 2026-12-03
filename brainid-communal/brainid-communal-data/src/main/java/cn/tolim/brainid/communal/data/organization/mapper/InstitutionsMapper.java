package cn.tolim.brainid.communal.data.organization.mapper;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import org.apache.ibatis.annotations.Select;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

public interface InstitutionsMapper extends IJpaMapper<Institutions, String> {

    @Select("select * from  brainid_institutions where  (id = #{value} or domain = #{value} or consoledomain = #{value} ) and status = " + ConstsStatus.ACTIVE)
    public Institutions findByDomain(String domain);
}
