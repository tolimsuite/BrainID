package cn.tolim.brainid.oapi.sdk.rabbitmq;

import cn.tolim.brainid.oapi.sdk.auth.Auth;
import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.error.ServerError;
import cn.tolim.brainid.oapi.sdk.model.LogoutOutcome;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.DeliverCallback;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Optional RabbitMQ consumer for BrainID logout notifications.
 *
 * <p>Declares a durable topic exchange and durable queue, binds the configured routing key
 * and dispatches each message through {@link Auth#handleLogoutMessage(String)}.</p>
 */
public class RabbitMQLogoutConsumer implements AutoCloseable {
    private final Auth auth;
    private final Config config;
    private Connection connection;
    private Channel channel;
    private String consumerTag;

    public RabbitMQLogoutConsumer(Auth auth) {
        this.auth = auth;
        this.config = auth.getConfig();
    }

    public boolean isEnabled() {
        return !config.getRabbitmqUrl().isEmpty();
    }

    public synchronized void start() {
        if (!isEnabled()) {
            return;
        }
        if (channel != null && channel.isOpen()) {
            return;
        }
        ConnectionFactory factory = new ConnectionFactory();
        try {
            factory.setUri(config.getRabbitmqUrl());
            Connection newConnection = factory.newConnection();
            Channel newChannel = newConnection.createChannel();
            newChannel.exchangeDeclare(config.getRabbitmqExchange(), "topic", true);
            newChannel.queueDeclare(config.getRabbitmqQueue(), true, false, false, null);
            newChannel.queueBind(config.getRabbitmqQueue(), config.getRabbitmqExchange(),
                    config.getRabbitmqRoutingKey());
            final Channel consumerChannel = newChannel;
            DeliverCallback deliverCallback = (tag, delivery) -> {
                String payload = new String(delivery.getBody(), StandardCharsets.UTF_8);
                boolean ack;
                try {
                    LogoutOutcome outcome = auth.handleLogoutMessage(payload);
                    ack = outcome.shouldAck();
                } catch (RuntimeException e) {
                    ack = false;
                }
                try {
                    synchronized (consumerChannel) {
                        if (ack) {
                            consumerChannel.basicAck(delivery.getEnvelope().getDeliveryTag(), false);
                        } else {
                            consumerChannel.basicNack(delivery.getEnvelope().getDeliveryTag(), false, true);
                        }
                    }
                } catch (IOException ignored) {
                    // Connection/channel failure is handled by the broker redelivery contract.
                }
            };
            this.consumerTag = newChannel.basicConsume(config.getRabbitmqQueue(), false,
                    deliverCallback, tag -> {
                    });
            this.connection = newConnection;
            this.channel = newChannel;
        } catch (Exception e) {
            closeQuietly();
            throw new ServerError("rabbitmq consumer start failed: " + e.getClass().getSimpleName());
        }
    }

    public synchronized void stop() {
        closeQuietly();
    }

    @Override
    public void close() {
        stop();
    }

    private void closeQuietly() {
        if (channel != null) {
            try {
                if (consumerTag != null && channel.isOpen()) {
                    channel.basicCancel(consumerTag);
                }
            } catch (Exception ignored) {
                // Best-effort shutdown.
            }
            try {
                if (channel.isOpen()) {
                    channel.close();
                }
            } catch (Exception ignored) {
                // Best-effort shutdown.
            }
        }
        if (connection != null) {
            try {
                if (connection.isOpen()) {
                    connection.close();
                }
            } catch (Exception ignored) {
                // Best-effort shutdown.
            }
        }
        channel = null;
        connection = null;
        consumerTag = null;
    }
}
