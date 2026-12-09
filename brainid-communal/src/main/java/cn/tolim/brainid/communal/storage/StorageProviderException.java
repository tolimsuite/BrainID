package cn.tolim.brainid.communal.storage;

import cn.tolim.brainid.support.exception.BrainIdException;
import java.io.Serial;
import org.springframework.http.HttpStatus;

public class StorageProviderException extends BrainIdException {
  @Serial private static final long serialVersionUID = 6249098979022610064L;

  public StorageProviderException(String msg, Throwable t) {
    super(msg, t);
  }

  public StorageProviderException(String msg) {
    super(msg);
  }

  public StorageProviderException(String msg, HttpStatus status) {
    super(msg, status);
  }

  public StorageProviderException(String error, String description, HttpStatus status) {
    super(error, description, status);
  }

  public StorageProviderException(
      Throwable cause, String error, String description, HttpStatus status) {
    super(cause, error, description, status);
  }
}
