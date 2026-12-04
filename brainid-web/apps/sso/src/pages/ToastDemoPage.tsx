import { ToastTypes } from '../components/toast-types';
import { useI18n } from '../i18n';

export function ToastDemoPage() {
  const { t } = useI18n();

  return (
    <div className="flex min-h-svh flex-col items-start justify-center bg-muted p-6 md:p-10">
      <div className="w-full max-w-2xl space-y-4 rounded-xl border bg-card p-6 shadow-sm">
        <div className="space-y-1">
          <h1 className="text-2xl font-bold">{t('toastDemo.title')}</h1>
          <p className="text-sm text-muted-foreground">{t('toastDemo.description')}</p>
        </div>
        <ToastTypes />
      </div>
    </div>
  );
}
