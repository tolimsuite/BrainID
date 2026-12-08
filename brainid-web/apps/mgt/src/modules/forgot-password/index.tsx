import { useLocale } from "../../hooks/use-locale";
import { PasswordResetForm } from "./components/password-reset-form";
import { usePasswordReset } from "./hooks/use-password-reset";

export function ForgotPasswordPage() {
  useLocale();
  const controls = usePasswordReset();

  return <PasswordResetForm {...controls} />;
}