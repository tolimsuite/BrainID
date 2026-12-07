export const MFA_QR_OPTIONS = { margin: 1, width: 220 };

export const RECOVERY_CODES_FILE_NAME = 'brainid-recovery-codes.txt';

export function recoveryCodesText(codes: string[]): string {
  return `${codes.join('\n')}\n`;
}
