package cn.tolim.brainid.support.task;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.config.CronTask;

public class TaskSchedulerRegistrarHelp implements DisposableBean {

  private final Map<String, ScheduledFuture<?>> scheduledTasks = new ConcurrentHashMap<>(16);

  private final TaskScheduler taskScheduler;

  public TaskSchedulerRegistrarHelp(TaskScheduler taskScheduler) {
    this.taskScheduler = taskScheduler;
  }

  public TaskScheduler getScheduler() {
    return this.taskScheduler;
  }

  public void addCronTask(String taskId, Runnable task, String cronExpression) {
    addCronTask(taskId, new CronTask(task, cronExpression));
  }

  private void addCronTask(String taskId, CronTask cronTask) {
    if (cronTask != null) {
      if (this.scheduledTasks.containsKey(taskId)) {
        removeCronTask(taskId);
      }
      this.scheduledTasks.put(taskId, scheduleCronTask(cronTask));
    }
  }

  public void removeCronTask(String taskId) {
    ScheduledFuture<?> scheduledTask = this.scheduledTasks.remove(taskId);
    if (scheduledTask != null) {
      scheduledTask.cancel(true);
    }
  }

  private ScheduledFuture<?> scheduleCronTask(CronTask cronTask) {
    return this.taskScheduler.schedule(cronTask.getRunnable(), cronTask.getTrigger());
  }

  @Override
  public void destroy() {
    for (ScheduledFuture<?> task : this.scheduledTasks.values()) {
      task.cancel(true);
    }
    this.scheduledTasks.clear();
  }
}
