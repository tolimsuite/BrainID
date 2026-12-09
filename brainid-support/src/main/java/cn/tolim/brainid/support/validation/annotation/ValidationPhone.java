package cn.tolim.brainid.support.validation.annotation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;

public class ValidationPhone implements ConstraintValidator<Phone, String> {
  public static final String PHONE_REGEXP =
      "^((13[0-9])|(14[5-9])|(15([0-3]|[5-9]))|(16([5,6])|(17[0-8])|(18[0-9]))|(19[1,8,9]))\\d{8}$";
  public Pattern pattern;

  @Override
  public void initialize(Phone constraintAnnotation) {
    pattern = Pattern.compile(PHONE_REGEXP);
  }

  @Override
  public boolean isValid(String phone, ConstraintValidatorContext constraintValidatorContext) {
    if (StringUtils.isNotBlank(phone)) {
      return pattern.matcher(phone).matches();
    } else {
      return false;
    }
  }
}
