package cn.tolim.brainid.communal.synchronizer.core.jdbc;

import cn.tolim.brainid.communal.data.synchronizer.entity.Synchronizers;
import cn.tolim.brainid.communal.synchronizer.core.contract.ISynchronizerService;
import cn.tolim.brainid.communal.synchronizer.core.contract.SyncMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class JdbcSynchronizerService implements ISynchronizerService {
    static final Logger _logger = LoggerFactory.getLogger(JdbcSynchronizerService.class);

    Synchronizers synchronizer;

    @Autowired
    JdbcUsersService jdbcUsersService;

    @Autowired
    JdbcOrganizationService jdbcOrganizationService;

    public JdbcSynchronizerService() {
        super();
    }

    @Override
    public void sync() {
        _logger.info("Sync ...");
        jdbcOrganizationService.setSynchronizer(synchronizer);
        jdbcOrganizationService.sync();

        jdbcUsersService.setSynchronizer(synchronizer);
        jdbcUsersService.sync();

    }

    @Override
    public void setSyncMode(SyncMode syncMode) {
        jdbcUsersService.setSyncMode(syncMode);
    }

    @Override
    public void setIncrementalCheckpoint(String lastValue) {
        jdbcUsersService.setIncrementalCheckpoint(lastValue);
    }

    @Override
    public String checkpointAfterRun() {
        return jdbcUsersService.checkpointAfterRun();
    }

    public void setJdbcUsersService(JdbcUsersService jdbcUsersService) {
        this.jdbcUsersService = jdbcUsersService;
    }

    public void setJdbcOrganizationService(JdbcOrganizationService jdbcOrganizationService) {
        this.jdbcOrganizationService = jdbcOrganizationService;
    }

    @Override
    public void setSynchronizer(Synchronizers synchronizer) {
        this.synchronizer = synchronizer;
    }

}
