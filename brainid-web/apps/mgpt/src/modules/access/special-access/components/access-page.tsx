import { Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../../i18n';
import { useAccessAddDialog } from '../hooks/use-access-add-dialog';
import { useAccessDelete } from '../hooks/use-access-delete';
import { useAccessQuery } from '../hooks/use-access-query';
import { useAccessSubjects } from '../hooks/use-access-subjects';
import { AccessDeleteDialog } from './access-delete-dialog';
import { AccessPagination } from './access-pagination';
import { AccessTable } from './access-table';
import { AccessToolbar } from './access-toolbar';
import { AddAccessDialog } from './add-access-dialog';

export function AccessPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const subjects = useAccessSubjects();
  const query = useAccessQuery({
    subjectType: subjects.subjectType,
    subjectId: subjects.subjectId,
    includeDescendants: subjects.includeDescendants
  });
  const add = useAccessAddDialog({
    subjectType: subjects.subjectType,
    subjectId: subjects.subjectId,
    includeDescendants: subjects.includeDescendants,
    onAdded: query.reload
  });
  const removal = useAccessDelete({ onDeleted: query.reload });

  function handleSubjectTypeChange(value: string) {
    subjects.changeSubjectType(value);
    query.resetPage();
  }

  function handleSubjectIdChange(value: string | null) {
    subjects.changeSubjectId(value);
    query.resetPage();
  }

  function handleIncludeDescendantsChange(checked: boolean) {
    subjects.changeIncludeDescendants(checked);
    query.resetPage();
  }

  return (
    <div ref={scope} className="flex flex-col gap-4">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('accessControl.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('accessControl.description')}</p>
      </header>
      <Card>
        <AccessToolbar
          subjectType={subjects.subjectType}
          subjectId={subjects.subjectId}
          includeDescendants={subjects.includeDescendants}
          options={subjects.options}
          searchInput={query.searchInput}
          onSubjectTypeChange={handleSubjectTypeChange}
          onSubjectIdChange={handleSubjectIdChange}
          onIncludeDescendantsChange={handleIncludeDescendantsChange}
          onSearchInputChange={query.setSearchInput}
          onSearch={query.submitSearch}
          onRefresh={query.reload}
          onAdd={add.openAddDialog}
        />
        <AccessTable
          rows={query.rows}
          loading={query.loading}
          subjectId={subjects.subjectId}
          options={subjects.options}
          selectedSubjectLabel={subjects.selectedSubjectLabel}
          onDelete={removal.openDelete}
        />
        <AccessPagination
          page={query.page}
          pageSize={query.pageSize}
          total={query.total}
          totalPage={query.totalPage}
          onPageSizeChange={query.changePageSize}
          onPrevious={query.previousPage}
          onNext={query.nextPage}
        />
      </Card>

      <AddAccessDialog
        open={add.addOpen}
        subjectLabel={subjects.selectedSubjectLabel}
        rows={add.rows}
        selected={add.selected}
        loading={add.loading}
        adding={add.adding}
        onOpenChange={add.setAddOpen}
        onToggle={add.toggle}
        onToggleAll={add.toggleAll}
        onConfirm={() => void add.confirm()}
      />

      <AccessDeleteDialog
        target={removal.deleteTarget}
        onClose={removal.closeDelete}
        onConfirm={() => void removal.confirmDelete()}
      />
    </div>
  );
}
