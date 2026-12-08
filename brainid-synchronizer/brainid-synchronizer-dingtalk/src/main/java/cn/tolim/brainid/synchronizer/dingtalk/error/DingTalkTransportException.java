package cn.tolim.brainid.synchronizer.dingtalk.error;

public final class DingTalkTransportException extends DingTalkDirectoryException {

    public DingTalkTransportException(String message) {
        super(message);
    }

    public DingTalkTransportException(String message, Throwable cause) {
        super(message, cause);
    }
}