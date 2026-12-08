package cn.tolim.brainid.communal.test.redis;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

public final class TestRedis implements AutoCloseable {

    private static final int REDIS_PORT = 6379;

    private final GenericContainer<?> container;

    public TestRedis() {
        container = new GenericContainer<>(DockerImageName.parse("redis:8-alpine"))
                .withExposedPorts(REDIS_PORT)
                .waitingFor(Wait.forListeningPort());
        container.start();
    }

    public String host() {
        return container.getHost();
    }

    public int port() {
        return container.getMappedPort(REDIS_PORT);
    }

    @Override
    public void close() {
        container.stop();
    }
}