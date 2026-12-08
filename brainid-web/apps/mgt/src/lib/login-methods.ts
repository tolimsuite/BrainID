const METHOD_LABEL_KEYS: Record<string, string> = {
  PASSWORD: "console.overview.methods.password",
  EMAIL_CODE: "console.overview.methods.emailCode",
  SMS_CODE: "console.overview.methods.smsCode",
  FEISHU: "console.overview.methods.feishu",
  DINGTALK: "console.overview.methods.dingtalk",
  VERIFICATION_CODE: "console.overview.methods.verificationCode",
  EXTERNAL: "console.overview.methods.external",
  OTHER: "console.overview.methods.other"
};

export function methodLabelKey(method: string): string {
  return METHOD_LABEL_KEYS[method] ?? METHOD_LABEL_KEYS.OTHER;
}