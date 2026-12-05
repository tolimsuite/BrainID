package cn.tolim.brainid.communal.data.notification;

public class NotificationDeliveryException extends RuntimeException {

    private static final long serialVersionUID = 4462164099654234631L;

    private final String code;

    public NotificationDeliveryException(String code, String message) {
        super(message);
        this.code = code;
    }

    public NotificationDeliveryException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}