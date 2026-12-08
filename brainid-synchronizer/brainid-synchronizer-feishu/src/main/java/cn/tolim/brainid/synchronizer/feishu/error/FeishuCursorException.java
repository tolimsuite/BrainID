package cn.tolim.brainid.synchronizer.feishu.error;

public final class FeishuCursorException extends FeishuDirectoryException {

    public FeishuCursorException(String message) {
        super(message);
    }

    public FeishuCursorException(String message, Throwable cause) {
        super(message, cause);
    }
}