package cn.tolim.brainid.synchronizer.dingtalk.error;

public final class DingTalkApiException extends DingTalkDirectoryException {

    private final int errcode;
    private final String errmsg;
    private final boolean tokenError;

    public DingTalkApiException(int errcode, String errmsg, boolean tokenError) {
        super("dingtalk top request failed with errcode " + errcode + " and errmsg "
                + (errmsg == null ? "" : errmsg));
        this.errcode = errcode;
        this.errmsg = errmsg == null ? "" : errmsg;
        this.tokenError = tokenError;
    }

    public int errcode() {
        return errcode;
    }

    public String errmsg() {
        return errmsg;
    }

    public boolean tokenError() {
        return tokenError;
    }
}