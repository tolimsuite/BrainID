package cn.tolim.brainid.synchronizer.dingtalk.error;

public class DingTalkDirectoryException extends RuntimeException {

    public DingTalkDirectoryException(String message) {
        super(message);
    }

    public DingTalkDirectoryException(String message, Throwable cause) {
        super(message, cause);
    }
}