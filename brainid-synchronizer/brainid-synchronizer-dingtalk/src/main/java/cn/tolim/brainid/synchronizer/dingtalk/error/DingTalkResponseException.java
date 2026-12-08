package cn.tolim.brainid.synchronizer.dingtalk.error;

public final class DingTalkResponseException extends DingTalkDirectoryException {

    public DingTalkResponseException(String message) {
        super(message);
    }

    public DingTalkResponseException(String message, Throwable cause) {
        super(message, cause);
    }
}