import { PlusIcon, PencilIcon, Trash2Icon } from 'lucide-react';

import {
  Button,
  Card,
  Skeleton,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { SyncMapping } from '../../../../services/sync-admin';

interface MappingsTabProps {
  mappings: SyncMapping[];
  loading: boolean;
  onCreate: () => void;
  onEdit: (mapping: SyncMapping) => void;
  onDelete: (mapping: SyncMapping) => void;
}

export function MappingsTab({ mappings, loading, onCreate, onEdit, onDelete }: MappingsTabProps) {
  const { t } = useI18n();

  return (
    <>
      <div className="flex justify-end">
        <Button type="button" size="sm" onClick={onCreate}>
          <PlusIcon className="size-3.5" />
          {t('syncAdmin.mappings.create')}
        </Button>
      </div>
      <Card className="overflow-hidden p-0">
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>{t('common.name')}</TableHead>
              <TableHead>{t('syncAdmin.mappings.columns.objectType')}</TableHead>
              <TableHead>{t('syncAdmin.mappings.columns.target')}</TableHead>
              <TableHead>{t('syncAdmin.mappings.columns.source')}</TableHead>
              <TableHead className="text-right">{t('common.actions')}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading ? (
              <TableRow>
                <TableCell colSpan={5}>
                  <Skeleton className="h-5 w-full" />
                </TableCell>
              </TableRow>
            ) : mappings.length === 0 ? (
              <TableRow>
                <TableCell colSpan={5} className="py-8 text-center text-sm text-muted-foreground">
                  {t('common.empty')}
                </TableCell>
              </TableRow>
            ) : (
              mappings.map((mapping) => (
                <TableRow key={String(mapping.id)}>
                  <TableCell>{mapping.name || '—'}</TableCell>
                  <TableCell>{mapping.objectType || '—'}</TableCell>
                  <TableCell>{mapping.targetFieldName || mapping.targetField || '—'}</TableCell>
                  <TableCell>{mapping.sourceFieldName || mapping.sourceField || '—'}</TableCell>
                  <TableCell className="text-right">
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('common.edit')}
                      onClick={() => onEdit(mapping)}
                    >
                      <PencilIcon className="size-4" />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={t('common.delete')}
                      onClick={() => onDelete(mapping)}
                    >
                      <Trash2Icon className="size-4" />
                    </Button>
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>
      </Card>
    </>
  );
}
