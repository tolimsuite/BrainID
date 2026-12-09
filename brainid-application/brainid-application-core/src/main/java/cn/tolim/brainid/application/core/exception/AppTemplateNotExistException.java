package cn.tolim.brainid.application.core.exception;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

import cn.tolim.brainid.support.exception.BrainIdException;

public class AppTemplateNotExistException extends BrainIdException {

  public AppTemplateNotExistException() {
    super("app_template_not_exist", "Application template not found", BAD_REQUEST);
  }
}
