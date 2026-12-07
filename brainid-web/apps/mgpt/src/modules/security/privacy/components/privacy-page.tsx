import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../../i18n';
import { RequestsPanel } from './requests-panel';

export function PrivacyPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  return (
    <div ref={scope} className="space-y-6">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('privacy.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('privacy.description')}</p>
      </header>
      <RequestsPanel />
    </div>
  );
}
