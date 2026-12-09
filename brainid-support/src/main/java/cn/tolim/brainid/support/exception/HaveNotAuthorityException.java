package cn.tolim.brainid.support.exception;

public class HaveNotAuthorityException extends BrainIdException {

  public HaveNotAuthorityException(String msg, Throwable t) {
    super(msg, t);
  }

  public HaveNotAuthorityException(String msg) {
    super(msg);
  }
}
