package cn.tolim.brainid.sso.wsfed;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;

public interface WsFedTokenIssuer {

    String issue(WsFedRequest request, UserInfo user);
}