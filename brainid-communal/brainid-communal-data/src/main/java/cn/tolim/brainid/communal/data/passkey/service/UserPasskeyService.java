package cn.tolim.brainid.communal.data.passkey.service;

import cn.tolim.brainid.communal.data.passkey.entity.UserPasskey;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

import java.util.List;

public interface UserPasskeyService extends IJpaService<UserPasskey, String> {

    List<UserPasskey> findByUserId(String userId);

    UserPasskey findByCredentialId(String credentialId);

    UserPasskey findByUserIdAndCredentialId(String userId, String credentialId);

    boolean saveOrUpdatePasskey(UserPasskey userPasskey);

    boolean updateSignatureCount(String credentialId, Long signatureCount);

    boolean deletePasskey(String userId, String credentialId);

    int cleanExpiredPasskeys();

    int countByUserId(String userId);

    boolean existsByCredentialId(String credentialId);

    java.util.Map<String, Object> getPasskeyStats(String userId);
}
