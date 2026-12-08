package cn.tolim.brainid.synchronizer.dingtalk.error;

public final class DingTalkTokenException extends DingTalkDirectoryException {

    public DingTalkTokenException(String message) {
        super(message);
    }

    public DingTalkTokenException(String message, Throwable cause) {
        super(message, cause);
    }
}