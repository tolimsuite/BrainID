package cn.tolim.brainid.synchronizer.feishu.error;

public class FeishuDirectoryException extends RuntimeException {

    public FeishuDirectoryException(String message) {
        super(message);
    }

    public FeishuDirectoryException(String message, Throwable cause) {
        super(message, cause);
    }
}