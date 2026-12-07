import { SearchIcon } from 'lucide-react';

import { Button, Card, Input } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../../i18n';
import { useUserTags } from '../hooks/use-user-tags';
import { UserTagDeleteDialog } from './user-tag-delete-dialog';
import { UserTagDialog } from './user-tag-dialog';
import { UserTagPageHeader } from './user-tag-page-header';
import { UserTagPagination } from './user-tag-pagination';
import { UserTagTable } from './user-tag-table';

export function UserTagPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const tags = useUserTags();

  return (
    <div ref={scope} className="space-y-6">
      <UserTagPageHeader onRefresh={tags.reload} onCreate={tags.openCreate} />

      <Card className="gap-0 overflow-hidden p-0">
        <div className="flex flex-wrap items-center gap-2 border-b p-3">
          <form
            className="flex flex-1 items-center gap-2"
            onSubmit={(event) => {
              event.preventDefault();
              tags.submitSearch();
            }}
          >
            <Input
              value={tags.searchInput}
              placeholder={t('tags.searchPlaceholder')}
              className="h-8 max-w-xs"
              onChange={(event) => tags.setSearchInput(event.target.value)}
            />
            <Button type="submit" variant="outline" size="sm">
              <SearchIcon className="size-3.5" />
              {t('common.search')}
            </Button>
          </form>
        </div>
        <UserTagTable
          rows={tags.rows}
          loading={tags.loading}
          failed={tags.failed}
          onRetry={tags.reload}
          onEdit={tags.openEdit}
          onDelete={tags.requestDelete}
        />
        <UserTagPagination
          page={tags.page}
          pageSize={tags.pageSize}
          total={tags.total}
          totalPage={tags.totalPage}
          loading={tags.loading}
          onPageSizeChange={tags.changePageSize}
          onPrevious={tags.previousPage}
          onNext={tags.nextPage}
        />
      </Card>

      <UserTagDialog
        open={tags.dialogOpen}
        editing={tags.editing}
        form={tags.form}
        saving={tags.saving}
        onOpenChange={tags.changeDialogOpen}
        onFieldChange={tags.setField}
        onClose={tags.closeDialog}
        onSubmit={tags.handleSubmit}
      />

      <UserTagDeleteDialog
        target={tags.deleteTarget}
        deleting={tags.deleting}
        onOpenChange={tags.changeDeleteOpen}
        onConfirm={tags.confirmDelete}
      />
    </div>
  );
}
