package cn.tolim.brainid.protocol.oauth2.client;

final class ClientIds {

    static long parse(String registeredClientId) {
        try {
            return Long.parseLong(registeredClientId);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "registered client id is not a brainid client id: " + registeredClientId, e);
        }
    }

    private ClientIds() {
    }
}