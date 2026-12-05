package cn.tolim.brainid.sso.radius;

import java.util.List;

public interface RadiusUserDirectory {

    List<RadiusUserAccount> findByUsername(String username, String instId);
}