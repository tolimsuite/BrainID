package cn.tolim.brainid.communal.synchronizer.core.activedirectory;

import cn.tolim.brainid.communal.data.synchronizer.entity.Synchronizers;
import cn.tolim.brainid.communal.synchronizer.core.contract.ISynchronizerService;
import cn.tolim.brainid.communal.synchronizer.core.contract.SyncMode;
import cn.tolim.brainid.communal.synchronizer.core.ldap.activedirectory.ActiveDirectoryUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class ActiveDirectorySynchronizerService implements ISynchronizerService {
    static final Logger _logger = LoggerFactory.getLogger(ActiveDirectorySynchronizerService.class);

    Synchronizers synchronizer;

    @Autowired
    ActiveDirectoryUsersService activeDirectoryUsersService;

    @Autowired
    ActiveDirectoryOrganizationService activeDirectoryOrganizationService;

    public ActiveDirectorySynchronizerService() {
        super();
    }

    @Override
    public void sync() {
        _logger.info("Sync ...");
        ActiveDirectoryUtils ldapUtils = new ActiveDirectoryUtils(
                synchronizer.getProviderUrl(),
                synchronizer.getPrincipal(),
                synchronizer.getCredentials(),
                synchronizer.getUserBasedn(),
                synchronizer.getMsadDomain());
        ldapUtils.openConnection();

        activeDirectoryOrganizationService.setSynchronizer(synchronizer);
        activeDirectoryOrganizationService.setLdapUtils(ldapUtils);
        activeDirectoryOrganizationService.sync();

        activeDirectoryUsersService.setSynchronizer(synchronizer);
        activeDirectoryUsersService.setLdapUtils(ldapUtils);
        activeDirectoryUsersService.sync();

        ldapUtils.close();
    }

    public ActiveDirectoryUsersService getActiveDirectoryUsersService() {
        return activeDirectoryUsersService;
    }

    @Override
    public void setSyncMode(SyncMode syncMode) {
        activeDirectoryUsersService.setSyncMode(syncMode);
    }

    @Override
    public void setIncrementalCheckpoint(String lastValue) {
        activeDirectoryUsersService.setIncrementalCheckpoint(lastValue);
    }

    @Override
    public String checkpointAfterRun() {
        return activeDirectoryUsersService.checkpointAfterRun();
    }

    public void setActiveDirectoryUsersService(ActiveDirectoryUsersService activeDirectoryUsersService) {
        this.activeDirectoryUsersService = activeDirectoryUsersService;
    }

    public ActiveDirectoryOrganizationService getActiveDirectoryOrganizationService() {
        return activeDirectoryOrganizationService;
    }

    public void setActiveDirectoryOrganizationService(
            ActiveDirectoryOrganizationService activeDirectoryOrganizationService) {
        this.activeDirectoryOrganizationService = activeDirectoryOrganizationService;
    }

    @Override
    public void setSynchronizer(Synchronizers synchronizer) {
        this.synchronizer = synchronizer;
    }

}
