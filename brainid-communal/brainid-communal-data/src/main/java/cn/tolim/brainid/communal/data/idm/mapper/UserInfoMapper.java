package cn.tolim.brainid.communal.data.idm.mapper;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

import java.util.List;


public interface UserInfoMapper extends IJpaMapper<UserInfo, String> {

    @Select("select * from  brainid_userinfo where username = #{username} and status = " + ConstsStatus.ACTIVE)
    public UserInfo findByUsername(@Param("username") String username);

    @Select("select * from  brainid_userinfo where username = #{username} and instid = #{instId} and status = " + ConstsStatus.ACTIVE)
    public UserInfo findByUsernameAndInstId(@Param("username") String username, @Param("instId") String instId);

    @Select("select * from  brainid_userinfo where ( email = #{value} or mobile= #{value} ) and status = " + ConstsStatus.ACTIVE)
    public UserInfo findByEmailMobile(String emailMobile);

    @Select("select * from  brainid_userinfo where ( email = #{value} or mobile= #{value} ) and instid = #{instId} and status = " + ConstsStatus.ACTIVE)
    public UserInfo findByEmailMobileAndInstId(@Param("value") String emailMobile, @Param("instId") String instId);

    @Update("update brainid_userinfo set picture = null, modifieddate = current_timestamp where id = #{id}")
    public int clearAvatar(@Param("id") String id);

    public List<Organizations> findDeptsByUserId(@Param("userId") String userId);

    public void updateLocked(UserInfo userInfo);

    public void updateLockout(UserInfo userInfo);

    public void badPasswordCount(UserInfo userInfo);

    public void badPasswordCountReset(UserInfo userInfo);

    public int changePassword(ChangePassword changePassword);

    public int updateAppLoginPassword(UserInfo userInfo);

    public int updateProtectedApps(UserInfo userInfo);

    public int updateSharedSecret(UserInfo userInfo);

    public int advanceSharedCounter(UserInfo userInfo);

    public int updatePasswordQuestion(UserInfo userInfo);

    public int updateAuthnType(UserInfo userInfo);

    public int updateEmail(UserInfo userInfo);

    public int updateMobile(UserInfo userInfo);

    public int updateProfile(UserInfo userInfo);

    @Update("update brainid_userinfo set gridlist =  #{gridList} where id = #{id}")
    public int updateGridList(UserInfo userInfo);

    @Update("update brainid_userinfo set status =  #{status} where id = #{id} and instid = #{instId} ")
    public int updateStatus(UserInfo userInfo);
}
