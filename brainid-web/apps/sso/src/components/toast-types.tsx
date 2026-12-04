import { Button, toast } from '@brainid/share-ui';

import { useI18n } from '../i18n';

export function ToastTypes() {
  const { t } = useI18n();

  return (
    <div className="flex flex-wrap gap-2">
      <Button
        type="button"
        variant="outline"
        onClick={() =>
          toast(t('toastDemo.defaultTitle'), {
            description: t('toastDemo.defaultDescription')
          })
        }
      >
        {t('toastDemo.default')}
      </Button>
      <Button
        type="button"
        variant="outline"
        onClick={() =>
          toast.success(t('toastDemo.successTitle'), {
            description: t('toastDemo.successDescription')
          })
        }
      >
        {t('toastDemo.success')}
      </Button>
      <Button
        type="button"
        variant="outline"
        onClick={() =>
          toast.info(t('toastDemo.infoTitle'), {
            description: t('toastDemo.infoDescription')
          })
        }
      >
        {t('toastDemo.info')}
      </Button>
      <Button
        type="button"
        variant="outline"
        onClick={() =>
          toast.warning(t('toastDemo.warningTitle'), {
            description: t('toastDemo.warningDescription')
          })
        }
      >
        {t('toastDemo.warning')}
      </Button>
      <Button
        type="button"
        variant="outline"
        onClick={() =>
          toast.error(t('toastDemo.errorTitle'), {
            description: t('toastDemo.errorDescription'),
            duration: 8000
          })
        }
      >
        {t('toastDemo.error')}
      </Button>
    </div>
  );
}
