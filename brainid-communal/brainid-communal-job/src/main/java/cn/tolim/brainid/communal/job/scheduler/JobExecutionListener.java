package cn.tolim.brainid.communal.job.scheduler;

import cn.tolim.brainid.communal.job.domain.JobRunResult;

@FunctionalInterface
public interface JobExecutionListener {

    void onRun(JobRunResult result);
}