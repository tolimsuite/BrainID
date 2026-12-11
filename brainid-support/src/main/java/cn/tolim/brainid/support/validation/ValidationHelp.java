package cn.tolim.brainid.support.validation;

import cn.tolim.brainid.support.i18n.Messages;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.groups.Default;
import java.io.Serial;
import java.io.Serializable;
import java.text.MessageFormat;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.springframework.util.CollectionUtils;

public class ValidationHelp implements Serializable {

  @Serial private static final long serialVersionUID = 5985007275059803332L;
  private static final Validator VALIDATOR =
      Validation.buildDefaultValidatorFactory().getValidator();

  private ValidationHelp() {}

  public static <T> ValidationResult<T> validateEntity(T obj) {

    Set<ConstraintViolation<T>> validateSet = VALIDATOR.validate(obj, Default.class);
    return buildValidationResult(validateSet);
  }

  public static <T> ValidationResult<T> validateEntity(T obj, Class<?>[] groups) {

    Set<ConstraintViolation<T>> validateSet = VALIDATOR.validate(obj, groups);
    return buildValidationResult(validateSet);
  }

  public static <T> ValidationResult<T> validateProperty(T obj, String propertyName) {
    Set<ConstraintViolation<T>> validateSet =
        VALIDATOR.validateProperty(obj, propertyName, Default.class);
    return buildValidationResult(validateSet);
  }

  private static <T> ValidationResult<T> buildValidationResult(
      Set<ConstraintViolation<T>> validateSet) {
    ValidationResult<T> validationResult = new ValidationResult<>();
    if (!CollectionUtils.isEmpty(validateSet)) {
      validationResult.setHasErrors(true);
      Map<String, String> errorMsgMap = new HashMap<>(16);
      for (ConstraintViolation<T> constraintViolation : validateSet) {
        errorMsgMap.put(
            constraintViolation.getPropertyPath().toString(),
            resolveMessage(constraintViolation.getMessage()));
      }
      validationResult.setErrorMsg(errorMsgMap);
    }
    validationResult.setConstraintViolations(validateSet);
    return validationResult;
  }

  private static String resolveMessage(String message) {
    if (message != null
        && message.length() > 2
        && message.startsWith("{")
        && message.endsWith("}")) {
      return Messages.get(message.substring(1, message.length() - 1));
    }
    return message;
  }

  public static class ValidationResult<T> implements Serializable {

    @Serial private static final long serialVersionUID = 5938977611874009190L;

    private boolean hasErrors;

    private Map<String, String> errorMsg;

    private Set<ConstraintViolation<T>> constraintViolations;

    public String getMessage() {
      if (errorMsg == null || errorMsg.isEmpty()) {
        return StringUtils.EMPTY;
      }
      StringBuilder message = new StringBuilder();
      errorMsg.forEach(
          (key, value) -> message.append(MessageFormat.format("{0}:{1} \r\n", key, value)));
      return message.toString();
    }

    public boolean isHasErrors() {
      return hasErrors;
    }

    public void setHasErrors(boolean hasErrors) {
      this.hasErrors = hasErrors;
    }

    public Map<String, String> getErrorMsg() {
      return errorMsg;
    }

    public void setErrorMsg(Map<String, String> errorMsg) {
      this.errorMsg = errorMsg;
    }

    public Set<ConstraintViolation<T>> getConstraintViolations() {
      return constraintViolations;
    }

    public void setConstraintViolations(Set<ConstraintViolation<T>> constraintViolations) {
      this.constraintViolations = constraintViolations;
    }

    @Override
    public String toString() {
      return "ValidationResult{" + "hasErrors=" + hasErrors + ", errorMsg=" + errorMsg + '}';
    }
  }
}
