import { Link } from '@tanstack/react-router';

import { AppWindowIcon, DatabaseIcon, ShieldCheckIcon, UsersIcon } from 'lucide-react';

import { Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { useI18n } from '../../i18n';

const QUICK_LINKS = [
  {
    to: '/applications',
    labelKey: 'nav.applications',
    descriptionKey: 'dashboard.links.applications',
    icon: AppWindowIcon
  },
  {
    to: '/identity',
    labelKey: 'nav.identity',
    descriptionKey: 'dashboard.links.identity',
    icon: UsersIcon
  },
  {
    to: '/roles',
    labelKey: 'nav.roles',
    descriptionKey: 'dashboard.links.roles',
    icon: ShieldCheckIcon
  },
  {
    to: '/data-policies',
    labelKey: 'nav.dataPolicies',
    descriptionKey: 'dashboard.links.dataPolicies',
    icon: DatabaseIcon
  }
] as const;

export function DashboardPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  return (
    <div ref={scope} className="space-y-8">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('dashboard.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('dashboard.subtitle')}</p>
      </header>

      <section className="space-y-3">
        <div className="space-y-1">
          <h2 className="text-sm font-semibold">{t('dashboard.quickEntry')}</h2>
          <p className="text-xs text-muted-foreground">{t('dashboard.quickEntryHint')}</p>
        </div>

        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          {QUICK_LINKS.map((item) => {
            const Icon = item.icon;
            return (
              <Link key={item.to} to={item.to} className="block rounded-xl">
                <Card className="h-full hover:ring-brand/40">
                  <div className="flex flex-col gap-3 px-4">
                    <span className="grid size-10 place-items-center rounded-xl bg-brand-soft text-brand">
                      <Icon className="size-5" />
                    </span>
                    <div className="space-y-1">
                      <p className="text-sm font-medium">{t(item.labelKey)}</p>
                      <p className="text-xs leading-relaxed text-muted-foreground">
                        {t(item.descriptionKey)}
                      </p>
                    </div>
                  </div>
                </Card>
              </Link>
            );
          })}
        </div>
      </section>
    </div>
  );
}
