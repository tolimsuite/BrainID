package cn.tolim.brainid.support.exception;

public class TemplateNotExistException extends NotExistException {

  public TemplateNotExistException(Throwable cause) {
    super("Template does not exist", cause);
  }
}
