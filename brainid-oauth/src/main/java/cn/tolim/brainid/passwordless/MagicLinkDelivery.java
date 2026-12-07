package cn.tolim.brainid.passwordless;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;

public interface MagicLinkDelivery {

    void send(UserInfo user, String link, int ttlMinutes);
}