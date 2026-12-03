package cn.tolim.brainid.communal.synchronizer.core.support;

import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.synchronizer.entity.Synchronizers;
import cn.tolim.brainid.communal.data.synchronizer.service.SynchronizersService;
import cn.tolim.brainid.communal.synchronizer.core.contract.ISynchronizerService;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;

public class SynchronizerJob implements Job {
    static final Logger logger = LoggerFactory.getLogger(SynchronizerJob.class);
    private static HashMap<String, Integer> jobStatus = new HashMap<>();
    SynchronizersService synchronizersService;

    @Override
    public void execute(JobExecutionContext context) {
        Synchronizers synchronizer = readSynchronizer(context);
        if (jobStatus.get(synchronizer.getId()) == null) {
            jobStatus.put(synchronizer.getId(), JOBSTATUS.STOP);
        } else if (jobStatus.get(synchronizer.getId()) == JOBSTATUS.RUNNING) {
            logger.info("SynchronizerJob is in running . ");
            return;
        }

        logger.debug("SynchronizerJob is running ... ");
        jobStatus.put(synchronizer.getId(), JOBSTATUS.RUNNING);
        try {

            logger.debug("synchronizer : {}", synchronizer.getName() + "(" + synchronizer.getId() + "_" + synchronizer.getSourceType() + ")");
            logger.debug("synchronizer service : {}", synchronizer.getService());
            logger.debug("synchronizer Scheduler : {}", synchronizer.getScheduler());
            ISynchronizerService service = (ISynchronizerService) WebContext.getBean(synchronizer.getService());
            service.setSynchronizer(synchronizer);
            service.sync();
            jobStatus.put(synchronizer.getId(), JOBSTATUS.FINISHED);
            logger.debug("SynchronizerJob is success  ");
        } catch (Exception e) {
            logger.error("Exception ", e);
            jobStatus.put(synchronizer.getId(), JOBSTATUS.STOP);
        }
        logger.debug("SynchronizerJob is finished . ");
    }

    public Synchronizers readSynchronizer(JobExecutionContext context) {
        Synchronizers jobSynchronizer = (Synchronizers) context.getMergedJobDataMap().get("synchronizer");
        if (synchronizersService == null) {
            synchronizersService = WebContext.getBean("synchronizersService", SynchronizersService.class);
        }
        Synchronizers synchronizer = synchronizersService.get(jobSynchronizer.getId());
        logger.trace("synchronizer {}", synchronizer);
        return synchronizer;
    }

    public static class JOBSTATUS {
        public static final int STOP = 0;
        public static final int RUNNING = 1;
        public static final int FINISHED = 2;
    }

}
