package cn.tolim.brainid.support.util;

import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.Phonenumber;

public class PhoneUtils {

  public static final String PLUS_SIGN = "+";

  public static String getPhoneAreaCode(String phone) {
    Phonenumber.PhoneNumber phoneNumber = parsePhone(phone);
    return String.valueOf(phoneNumber.getCountryCode());
  }

  public static String getPhoneNumber(String phone) {
    Phonenumber.PhoneNumber phoneNumber = parsePhone(phone);
    return String.valueOf(phoneNumber.getNationalNumber());
  }

  public static Phonenumber.PhoneNumber parsePhone(String phone) {
    try {
      return PhoneNumberUtil.getInstance().parse(phone, "CN");
    } catch (NumberParseException e) {
      throw new BrainIdException(Messages.get("error.support.phone.parse_failed"), e);
    }
  }

  public static boolean isPhoneValidate(String phone) {
    if (phone == null || phone.isBlank()) {
      return false;
    }
    try {
      return PhoneNumberUtil.getInstance().isValidNumber(parsePhone(phone));
    } catch (BrainIdException e) {
      return false;
    }
  }
}
