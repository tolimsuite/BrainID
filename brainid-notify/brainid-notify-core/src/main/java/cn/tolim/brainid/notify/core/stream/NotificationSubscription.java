package cn.tolim.brainid.notify.core.stream;

public interface NotificationSubscription extends AutoCloseable {

    @Override
    void close();
}