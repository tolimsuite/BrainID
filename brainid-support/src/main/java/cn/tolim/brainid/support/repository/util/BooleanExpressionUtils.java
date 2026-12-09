package cn.tolim.brainid.support.repository.util;

import cn.tolim.brainid.support.util.DateUtils;
import com.querydsl.core.types.dsl.BooleanExpression;
import java.time.LocalDateTime;
import org.apache.commons.lang3.StringUtils;

public class BooleanExpressionUtils {

  public static BooleanExpression addExpression(
      String value, BooleanExpression exp, BooleanExpression subExp) {
    return StringUtils.isNotBlank(value) ? addSubExpression(exp, subExp) : exp;
  }

  public static BooleanExpression addSubExpression(
      BooleanExpression exp, BooleanExpression subExp) {
    return exp == null ? subExp : exp.and(subExp);
  }

  public static String like(String property) {
    return "%" + property + "%";
  }

  public static String leftLike(String property) {
    return "%" + property;
  }

  public static String rightLike(String property) {
    return property + "%";
  }

  public static String like(String property, boolean leftLike) {
    return leftLike ? "%" + property : property + "%";
  }

  public static Integer toInteger(String value) throws NumberFormatException {
    return StringUtils.isNotBlank(value) ? Integer.parseInt(value) : 0;
  }

  public static Long toLong(String value) throws NumberFormatException {
    return StringUtils.isNotBlank(value) ? Long.parseLong(value) : 0L;
  }

  public static Boolean toBoolean(String value) {
    return StringUtils.isNotBlank(value) ? Boolean.valueOf(value) : Boolean.FALSE;
  }

  public static LocalDateTime toLocalDateTime(String value) {
    return StringUtils.isNotBlank(value)
        ? DateUtils.stringToLocalDateTime(value)
        : LocalDateTime.now();
  }
}
