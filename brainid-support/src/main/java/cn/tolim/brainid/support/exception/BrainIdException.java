package cn.tolim.brainid.support.exception;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.http.HttpStatus;

public class BrainIdException extends RuntimeException {

  public static final String DEFAULT_EXCEPTION = "unknown_exception";

  public static final String CONSTRAINT_VIOLATION_EXCEPTION = "constraint_violation_exception";

  public static final String BIND_EXCEPTION = "bind_exception";

  public static final HttpStatus DEFAULT_STATUS = HttpStatus.INTERNAL_SERVER_ERROR;

  public static final String ERROR = "error";

  public static final String DESCRIPTION = "error_description";

  public static final String STATUS = "status";
  private final HttpStatus status;
  private final String error;
  private Map<String, String> additionalInformation = null;

  public BrainIdException(String msg, Throwable t) {
    super(msg, t);
    this.error = DEFAULT_EXCEPTION;
    this.status = DEFAULT_STATUS;
  }

  public BrainIdException(String msg) {
    this(DEFAULT_EXCEPTION, msg, DEFAULT_STATUS);
  }

  public BrainIdException(String msg, HttpStatus status) {
    this(DEFAULT_EXCEPTION, msg, status);
  }

  public BrainIdException(String error, String description) {
    super(description);
    this.error = error;
    this.status = DEFAULT_STATUS;
  }

  public BrainIdException(String error, String description, HttpStatus status) {
    super(description);
    this.error = error;
    this.status = status;
  }

  public BrainIdException(Throwable cause, String error, String description, HttpStatus status) {
    super(description, cause);
    this.error = error;
    this.status = status;
  }

  public static BrainIdException valueOf(Map<String, String> errorParams) {
    String errorCode = errorParams.get(ERROR);
    String errorMessage = errorParams.getOrDefault(DESCRIPTION, null);
    HttpStatus status = DEFAULT_STATUS;
    if (errorParams.containsKey(STATUS)) {
      try {
        status = HttpStatus.valueOf(Integer.parseInt(errorParams.get(STATUS)));
      } catch (NumberFormatException e) {

      }
    }
    BrainIdException ex = new BrainIdException(errorCode, errorMessage, status);
    Set<Map.Entry<String, String>> entries = errorParams.entrySet();
    for (Map.Entry<String, String> entry : entries) {
      String key = entry.getKey();
      if (!ERROR.equals(key) && !DESCRIPTION.equals(key)) {
        ex.addAdditionalInformation(key, entry.getValue());
      }
    }

    return ex;
  }

  public String getErrorCode() {
    return error;
  }

  public HttpStatus getHttpStatus() {
    return status;
  }

  public Map<String, String> getAdditionalInformation() {
    return this.additionalInformation;
  }

  public void addAdditionalInformation(String key, String value) {
    if (this.additionalInformation == null) {
      this.additionalInformation = new TreeMap<>();
    }
    this.additionalInformation.put(key, value);
  }

  @Override
  public String toString() {
    return getSummary();
  }

  public String getSummary() {

    StringBuilder builder = new StringBuilder();

    String delim = "";

    String error = this.getErrorCode();
    if (error != null) {
      builder.append(delim).append("error=\"").append(error).append("\"");
      delim = ", ";
    }

    String errorMessage = this.getMessage();
    if (errorMessage != null) {
      builder.append(delim).append("error_description=\"").append(errorMessage).append("\"");
      delim = ", ";
    }

    Map<String, String> additionalParams = this.getAdditionalInformation();
    if (additionalParams != null) {
      for (Map.Entry<String, String> param : additionalParams.entrySet()) {
        builder
            .append(delim)
            .append(param.getKey())
            .append("=\"")
            .append(param.getValue())
            .append("\"");
        delim = ", ";
      }
    }

    return builder.toString();
  }
}
