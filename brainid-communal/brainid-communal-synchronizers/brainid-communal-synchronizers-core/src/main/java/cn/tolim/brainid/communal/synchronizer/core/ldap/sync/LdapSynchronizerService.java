package cn.tolim.brainid.communal.synchronizer.core.ldap.sync;

import cn.tolim.brainid.communal.data.synchronizer.entity.Synchronizers;
import cn.tolim.brainid.communal.synchronizer.core.contract.ISynchronizerService;
import cn.tolim.brainid.communal.synchronizer.core.contract.SyncMode;
import cn.tolim.brainid.communal.synchronizer.core.ldap.LdapUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class LdapSynchronizerService implements ISynchronizerService {
    static final Logger _logger = LoggerFactory.getLogger(LdapSynchronizerService.class);

    Synchronizers synchronizer;

    @Autowired
    LdapUsersService ldapUsersService;

    @Autowired
    LdapOrganizationService ldapOrganizationService;

    public LdapSynchronizerService() {
        super();
    }

    @Override
    public void sync() {
        _logger.info("Sync ...");
        LdapUtils ldapUtils = new LdapUtils(
                synchronizer.getProviderUrl(),
                synchronizer.getPrincipal(),
                synchronizer.getCredentials(),
                synchronizer.getUserBasedn());
        ldapUtils.openConnection();
        try {
            ldapOrganizationService.setSynchronizer(synchronizer);
            ldapUsersService.setSynchronizer(synchronizer);

            ldapOrganizationService.setLdapUtils(ldapUtils);
            ldapUsersService.setLdapUtils(ldapUtils);

            ldapOrganizationService.sync();
            ldapUsersService.sync();
        } finally {
            // close the LDAP connection even if the organization or user sync fails
            ldapUtils.close();
        }
    }

    public LdapUsersService getLdapUsersService() {
        return ldapUsersService;
    }

    @Override
    public void setSyncMode(SyncMode syncMode) {
        ldapUsersService.setSyncMode(syncMode);
    }

    @Override
    public void setIncrementalCheckpoint(String lastValue) {
        ldapUsersService.setIncrementalCheckpoint(lastValue);
    }

    @Override
    public String checkpointAfterRun() {
        return ldapUsersService.checkpointAfterRun();
    }

    public void setLdapUsersService(LdapUsersService ldapUsersService) {
        this.ldapUsersService = ldapUsersService;
    }

    public LdapOrganizationService getLdapOrganizationService() {
        return ldapOrganizationService;
    }

    public void setLdapOrganizationService(LdapOrganizationService ldapOrganizationService) {
        this.ldapOrganizationService = ldapOrganizationService;
    }

    @Override
    public void setSynchronizer(Synchronizers synchronizer) {
        this.synchronizer = synchronizer;

    }

}
