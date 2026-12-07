import { AppWindowIcon, Trash2Icon } from 'lucide-react';

import {
  Badge,
  Button,
  Skeleton,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow
} from '@brainid/share-ui';

import type { AccessSubjectType } from '../../../../services/access-control';
import { useI18n } from '../../../../i18n';
import { appIconSrc, subjectDisplay, type AccessRow, type SubjectOption } from '../model';

type AccessTableProps = {
  rows: AccessRow[];
  loading: boolean;
  subjectId: string;
  options: Record<AccessSubjectType, SubjectOption[]>;
  selectedSubjectLabel: string;
  onDelete(access: AccessRow): void;
};

export function AccessTable({
  rows,
  loading,
  subjectId,
  options,
  selectedSubjectLabel,
  onDelete
}: AccessTableProps) {
  const { t } = useI18n();

  return (
    <Table stickyLastColumn>
      <TableHeader>
        <TableRow>
          <TableHead>{t('accessControl.columns.app')}</TableHead>
          <TableHead>{t('accessControl.columns.subject')}</TableHead>
          <TableHead>{t('accessControl.columns.descendants')}</TableHead>
          <TableHead className="text-right">{t('accessControl.columns.actions')}</TableHead>
        </TableRow>
      </TableHeader>
      <TableBody>
        {loading ? (
          Array.from({ length: 4 }).map((_, index) => (
            <TableRow key={`access-skeleton-${index}`}>
              <TableCell colSpan={4}>
                <Skeleton className="h-9 w-full" />
              </TableCell>
            </TableRow>
          ))
        ) : rows.length === 0 ? (
          <TableRow>
            <TableCell colSpan={4} className="py-10 text-center text-sm text-muted-foreground">
              {subjectId ? t('accessControl.empty') : t('accessControl.emptyNoSubject')}
            </TableCell>
          </TableRow>
        ) : (
          rows.map((access) => {
            const iconSrc = appIconSrc(access.iconBase64);
            return (
              <TableRow key={access.id}>
                <TableCell>
                  <div className="flex items-center gap-2">
                    <span className="grid size-8 shrink-0 place-items-center overflow-hidden rounded-lg bg-brand-soft text-brand">
                      {iconSrc ? (
                        <img src={iconSrc} alt="" className="size-full object-cover" />
                      ) : (
                        <AppWindowIcon className="size-4" />
                      )}
                    </span>
                    <div className="min-w-0">
                      <p className="truncate font-medium">{access.appName || access.appId}</p>
                      <p className="truncate font-mono text-xs text-muted-foreground">
                        {access.appId}
                      </p>
                    </div>
                  </div>
                </TableCell>
                <TableCell>
                  <Badge variant="outline" className="font-normal">
                    {subjectDisplay(access, options, selectedSubjectLabel, t)}
                  </Badge>
                </TableCell>
                <TableCell className="text-sm text-muted-foreground">
                  {access.subjectType === 'ORG'
                    ? access.includeDescendants
                      ? t('accessControl.descendants.included')
                      : t('accessControl.descendants.currentOnly')
                    : '—'}
                </TableCell>
                <TableCell>
                  <div className="flex justify-end">
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('accessControl.remove')}
                      className="text-destructive hover:text-destructive"
                      onClick={() => onDelete(access)}
                    >
                      <Trash2Icon className="size-4" />
                    </Button>
                  </div>
                </TableCell>
              </TableRow>
            );
          })
        )}
      </TableBody>
    </Table>
  );
}
