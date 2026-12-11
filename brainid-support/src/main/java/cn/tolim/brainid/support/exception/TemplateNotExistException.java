package cn.tolim.brainid.support.exception;

import cn.tolim.brainid.support.i18n.Messages;

public class TemplateNotExistException extends NotExistException {

  public TemplateNotExistException(Throwable cause) {
    super(Messages.get("error.support.template.not_found"), cause);
  }
}
