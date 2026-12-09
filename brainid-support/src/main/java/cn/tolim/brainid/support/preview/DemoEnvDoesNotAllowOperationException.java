package cn.tolim.brainid.support.preview;

import static org.springframework.http.HttpStatus.FORBIDDEN;

import cn.tolim.brainid.support.exception.BrainIdException;

public class DemoEnvDoesNotAllowOperationException extends BrainIdException {

  public DemoEnvDoesNotAllowOperationException() {
    super(
        "demo_environment_does_not_allow_operation",
        "Operation is not allowed in the demo environment",
        FORBIDDEN);
  }
}
