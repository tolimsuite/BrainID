package cn.tolim.brainid.support.excel;

import cn.tolim.brainid.support.util.JsonUtils;
import java.util.List;

public class ImportDataValidationException extends RuntimeException {

  public ImportDataValidationException(List<DataImportFailReason> info) {
    super(JsonUtils.writeValueAsString(info));
  }
}
