package cn.tolim.brainid.communal.data.account.mapper;

import cn.tolim.brainid.communal.data.account.entity.Accounts;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

import java.util.List;

public interface AccountsMapper extends IJpaMapper<Accounts, String> {

    @Select("select * from brainid_accounts where appid=#{appId} and    relatedusername=#{relatedUsername}")
    public List<Accounts> queryByAppIdAndAccount(@Param("appId") String appId, @Param("relatedUsername") String relatedUsername);

    @Update("update brainid_accounts set status = #{status}  where id= #{id}")
    public int updateStatus(Accounts accounts);
}
