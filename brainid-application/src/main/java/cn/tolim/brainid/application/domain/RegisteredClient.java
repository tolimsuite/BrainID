package cn.tolim.brainid.application.domain;

import java.util.Objects;

public record RegisteredClient(Client client, String rawSecret) {

    public RegisteredClient {
        Objects.requireNonNull(client, "client must not be null");
        Objects.requireNonNull(rawSecret, "rawSecret must not be null");
    }

    // the raw secret is handed back once and must never reach logs
    @Override
    public String toString() {
        return "RegisteredClient[client=" + client + "]";
    }
}