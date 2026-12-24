import PhoneNumberLib from 'google-libphonenumber';

const { PhoneNumberUtil } = PhoneNumberLib;

// Keep this pattern aligned with brainid_support::util::email::is_email_validate.
const EMAIL_REG =
  /^[A-Za-z0-9.!#$%&'*+\/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?(?:\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$/;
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
