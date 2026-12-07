import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
  EChart
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { ChartOption } from '../model';

type ChartCardProps = {
  title: string;
  description: string;
  option: ChartOption;
  hasData: boolean;
  className?: string;
};

export function ChartCard({ title, description, option, hasData, className }: ChartCardProps) {
  const { t } = useI18n();

  return (
    <Card className={className}>
      <CardHeader>
        <CardTitle>{title}</CardTitle>
        <CardDescription>{description}</CardDescription>
      </CardHeader>
      <CardContent>
        {hasData ? (
          <EChart option={option} ariaLabel={title} className="h-64" />
        ) : (
          <div className="grid h-64 place-items-center text-sm text-muted-foreground">
            {t('dashboard.empty')}
          </div>
        )}
      </CardContent>
    </Card>
  );
}
