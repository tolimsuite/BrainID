import PhoneNumberLib from 'google-libphonenumber';

const { PhoneNumberUtil } = PhoneNumberLib;

const EMAIL_REG = /^\w+([-+.]\w+)*@\w+([-.]\w+)*\.\w+([-.]\w+)*$/;
const phoneNumberUtil = PhoneNumberUtil.getInstance();

export function emailValidator(value: string): boolean {
  return EMAIL_REG.test(value);
}

export function phoneIsValidNumber(phone: string, phoneAreaCode: string): boolean {
  try {
    const region = phoneNumberUtil.getRegionCodeForCountryCode(
      Number(phoneAreaCode.replace('+', ''))
    );
    const phoneNumber = phoneNumberUtil.parseAndKeepRawInput(phone, region);
    return phoneNumberUtil.isValidNumber(phoneNumber);
  } catch {
    return false;
  }
}

export function phoneParseNumber(phone: string): PhoneNumberLib.PhoneNumber {
  return phoneNumberUtil.parse(phone);
}

export function phoneIsValidFullNumber(phone: string): boolean {
  try {
    return phoneNumberUtil.isValidNumber(phoneNumberUtil.parse(phone));
  } catch {
    return false;
  }
}
