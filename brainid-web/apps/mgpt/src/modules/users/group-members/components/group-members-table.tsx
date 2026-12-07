import { Trash2Icon } from 'lucide-react';

import type { GroupMemberView } from '@brainid/api-client';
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

import { useI18n } from '../../../../i18n';
import { memberName } from '../model';

interface GroupMembersTableProps {
  rows: GroupMemberView[];
  loading: boolean;
  failed: boolean;
  onRetry: () => void;
  onDelete: (member: GroupMemberView) => void;
}

export function GroupMembersTable({
  rows,
  loading,
  failed,
  onRetry,
  onDelete
}: GroupMembersTableProps) {
  const { t } = useI18n();

  return (
    <Table stickyLastColumn>
      <TableHeader>
        <TableRow>
          <TableHead>{t('groupMembers.columns.member')}</TableHead>
          <TableHead>{t('groupMembers.columns.username')}</TableHead>
          <TableHead>{t('groupMembers.columns.group')}</TableHead>
          <TableHead>{t('groupMembers.columns.email')}</TableHead>
          <TableHead>{t('groupMembers.columns.mobile')}</TableHead>
          <TableHead>{t('groupMembers.columns.department')}</TableHead>
          <TableHead>{t('groupMembers.columns.type')}</TableHead>
          <TableHead className="text-right">{t('groupMembers.columns.actions')}</TableHead>
        </TableRow>
      </TableHeader>
      <TableBody>
        {loading ? (
          Array.from({ length: 5 }).map((_, index) => (
            <TableRow key={`skeleton-${index}`}>
              <TableCell colSpan={8}>
                <Skeleton className="h-5 w-full" />
              </TableCell>
            </TableRow>
          ))
        ) : rows.length === 0 ? (
          <TableRow>
            <TableCell colSpan={8} className="py-10 text-center text-sm text-muted-foreground">
              {failed ? (
                <Button type="button" variant="outline" size="sm" onClick={onRetry}>
                  {t('common.retry')}
                </Button>
              ) : (
                t('groupMembers.empty')
              )}
            </TableCell>
          </TableRow>
        ) : (
          rows.map((member) => (
            <TableRow key={member.id}>
              <TableCell>
                <p className="truncate font-medium">{memberName(member)}</p>
              </TableCell>
              <TableCell className="text-muted-foreground">{member.username || '—'}</TableCell>
              <TableCell>
                <Badge variant="outline" className="font-normal">
                  {member.groupName || '—'}
                </Badge>
              </TableCell>
              <TableCell className="text-muted-foreground">{member.email || '—'}</TableCell>
              <TableCell className="text-muted-foreground">{member.mobile || '—'}</TableCell>
              <TableCell className="text-muted-foreground">{member.department || '—'}</TableCell>
              <TableCell className="text-muted-foreground">{member.type || '—'}</TableCell>
              <TableCell>
                <div className="flex justify-end">
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon-sm"
                    aria-label={t('groupMembers.delete')}
                    className="text-destructive hover:text-destructive"
                    onClick={() => onDelete(member)}
                  >
                    <Trash2Icon className="size-4" />
                  </Button>
                </div>
              </TableCell>
            </TableRow>
          ))
        )}
      </TableBody>
    </Table>
  );
}
