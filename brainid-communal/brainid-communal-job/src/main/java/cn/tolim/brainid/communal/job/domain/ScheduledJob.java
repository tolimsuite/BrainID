package cn.tolim.brainid.communal.job.domain;

public interface ScheduledJob {

    String name();

    void run();
}