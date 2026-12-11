package cn.tolim.brainid.communal.storage;

import cn.tolim.brainid.support.i18n.Messages;
import java.io.Serial;
import org.springframework.http.HttpStatus;

public class UploadException extends StorageProviderException {
  @Serial private static final long serialVersionUID = 6249098979022610064L;

  public UploadException(Throwable cause) {
    super(
        cause,
        "Upload fail",
        Messages.get("error.communal.storage.upload_fail"),
        HttpStatus.INTERNAL_SERVER_ERROR);
  }
}
