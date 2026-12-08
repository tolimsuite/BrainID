import type { MessageTree } from "@brainid/share-i18n";

export const enUS = {
  app: {
    title: "BrainID Unified Identity"
  },
  language: {
    switch: "Switch language"
  },
  login: {
    title: "Sign in",
    accountLabel: "Account",
    accountPlaceholder: "Enter your email or phone number",
    passwordLabel: "Password",
    passwordPlaceholder: "Enter your password",
    showPassword: "Show password",
    hidePassword: "Hide password",
    feishu: {
      app: "Feishu app",
      scanSuffix: " scan to sign in",
      qrLabel: "Feishu sign-in QR code",
      iconLabel: "Sign in with Feishu"
    },
    dingtalk: {
      iconLabel: "Sign in with DingTalk"
    },
    otherMethods: "Other sign-in methods",
    methodUnavailable: "This sign-in method is not available yet.",
    tabs: {
      label: "Sign-in method",
      phone: "Phone sign-in",
      account: "Account sign-in"
    },
    agreePrefix: "I have read and agree to the",
    terms: "Terms of Service",
    and: "and",
    privacy: "Privacy Policy",
    agreementRequired: "Accept the Terms of Service and Privacy Policy to continue.",
    missingFields: "Enter your account and password.",
    submit: "Sign in",
    submitting: "Signing in...",
    forgot: "Forgot password?",
    emailCode: "Email code sign-in",
    phone: {
      label: "Phone number",
      placeholder: "Enter your phone number",
      codeLabel: "Verification code",
      codePlaceholder: "Enter the code",
      requestCode: "Get code",
      resendIn: "Resend in {seconds}s",
      codeSent: "Verification code sent",
      requestFailed: "Failed to send the verification code",
      invalidPhone: "Enter a valid phone number",
      missingFields: "Enter your phone number and the verification code"
    },
    email: {
      label: "Email",
      placeholder: "Enter your email",
      codeLabel: "Verification code",
      codePlaceholder: "Enter the code",
      requestCode: "Get code",
      resendIn: "Resend in {seconds}s",
      codeSent: "Verification code sent",
      requestFailed: "Failed to send the verification code",
      invalidEmail: "Enter a valid email address",
      missingFields: "Enter your email and the verification code"
    }
  },
  forgot: {
    title: "Reset password",
    tabs: {
      label: "Reset method",
      phone: "Reset by phone",
      email: "Reset by email"
    },
    phoneLabel: "Phone number",
    phonePlaceholder: "Enter your phone number",
    emailLabel: "Email",
    emailPlaceholder: "Enter your email",
    codeLabel: "Verification code",
    codePlaceholder: "Enter the code",
    requestCode: "Get code",
    resendIn: "Resend in {seconds}s",
    codeSent: "Verification code sent",
    requestFailed: "Failed to send the verification code",
    invalidSubject: "Enter a valid phone number or email address",
    passwordLabel: "New password",
    passwordPlaceholder: "Enter a new password (at least 12 characters)",
    confirmLabel: "Confirm password",
    confirmPlaceholder: "Enter the new password again",
    mismatch: "The passwords do not match",
    missingFields: "Fill in every field",
    submit: "Reset password",
    submitting: "Resetting...",
    success: "Password reset. Sign in with the new password.",
    backToLogin: "Back to sign in"
  },
  callback: {
    title: "OAuth 2.0 callback",
    missingCode: "The authorization response did not include a code.",
    stateMismatch: "The authorization response did not match this browser session.",
    received: "Authorization code received. Token exchange is not wired yet."
  }
} satisfies MessageTree;