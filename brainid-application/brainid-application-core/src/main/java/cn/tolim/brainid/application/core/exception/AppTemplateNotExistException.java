package cn.tolim.brainid.application.core.exception;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;

public class AppTemplateNotExistException extends BrainIdException {

  public AppTemplateNotExistException() {
    super(
        "app_template_not_exist",
        Messages.get("error.application.app.template_not_found"),
        BAD_REQUEST);
  }
}
