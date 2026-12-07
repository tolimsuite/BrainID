import { useMemo } from 'react';

import { CheckCircle2Icon } from 'lucide-react';

import { Card } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { AboutFeature } from '../../../../services/about';

const CATEGORY_ORDER = [
  'identity',
  'authentication',
  'federation',
  'authorization',
  'security',
  'operations',
  'platform'
];

export function FeatureCatalog({ features }: { features: AboutFeature[] }) {
  const { t } = useI18n();

  const groups = useMemo(() => {
    const byCategory = new Map<string, AboutFeature[]>();
    for (const feature of features) {
      const bucket = byCategory.get(feature.category);
      if (bucket) {
        bucket.push(feature);
      } else {
        byCategory.set(feature.category, [feature]);
      }
    }
    return [...byCategory.entries()].sort(([left], [right]) => {
      const leftIndex = CATEGORY_ORDER.indexOf(left);
      const rightIndex = CATEGORY_ORDER.indexOf(right);
      return (
        (leftIndex < 0 ? CATEGORY_ORDER.length : leftIndex) -
        (rightIndex < 0 ? CATEGORY_ORDER.length : rightIndex)
      );
    });
  }, [features]);

  return (
    <div className="space-y-4">
      <p className="text-sm font-medium">{t('about.featuresTitle')}</p>
      <div className="grid gap-4 lg:grid-cols-2">
        {groups.map(([category, entries]) => (
          <Card key={category} className="space-y-3 p-4">
            <p className="text-sm font-medium">{t(`about.categories.${category}`)}</p>
            <div className="flex flex-wrap gap-2">
              {entries.map((feature) => (
                <span
                  key={feature.key}
                  className="flex items-center gap-1.5 rounded-md border border-border bg-muted/30 px-2 py-1 text-xs"
                >
                  <CheckCircle2Icon className="size-3.5 text-brand" />
                  {t(`about.featureCatalog.${feature.key}`)}
                </span>
              ))}
            </div>
          </Card>
        ))}
      </div>
    </div>
  );
}
