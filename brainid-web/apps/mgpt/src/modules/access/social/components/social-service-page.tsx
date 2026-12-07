import { Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useSocialProviderDelete } from '../hooks/use-social-provider-delete';
import { useSocialProviderDialog } from '../hooks/use-social-provider-dialog';
import { useSocialProviders } from '../hooks/use-social-providers';
import { SocialProviderFormDialog } from './social-provider-form-dialog';
import { SocialServiceDeleteDialog } from './social-service-delete-dialog';
import { SocialServicesFilterBar, SocialServicesHeader } from './social-services-toolbar';
import { SocialServicesTable } from './social-services-table';

export function SocialServicePage() {
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const providers = useSocialProviders();
  const dialog = useSocialProviderDialog(providers.reload);
  const removal = useSocialProviderDelete({
    rowCount: providers.rows.length,
    page: providers.page,
    goToPreviousPage: providers.goToPreviousPage,
    reload: providers.reload
  });

  return (
    <div ref={scope} className="space-y-6">
      <SocialServicesHeader onRefresh={providers.reload} onCreate={dialog.openCreate} />

      <Card className="gap-0 overflow-hidden p-0">
        <SocialServicesFilterBar
          searchInput={providers.searchInput}
          providerFilter={providers.providerFilter}
          statusFilter={providers.statusFilter}
          onSearchInputChange={providers.setSearchInput}
          onSearch={providers.submitSearch}
          onProviderFilterChange={providers.changeProviderFilter}
          onStatusFilterChange={providers.changeStatusFilter}
        />

        <SocialServicesTable
          rows={providers.rows}
          loading={providers.loading}
          failed={providers.failed}
          page={providers.page}
          pageSize={providers.pageSize}
          total={providers.total}
          totalPage={providers.totalPage}
          onRetry={providers.reload}
          onEdit={dialog.openEdit}
          onDelete={removal.openDelete}
          onPrevious={providers.goToPreviousPage}
          onNext={providers.goToNextPage}
          onPageSizeChange={providers.changePageSize}
        />
      </Card>

      <SocialProviderFormDialog
        open={dialog.dialogOpen}
        editing={dialog.editing}
        form={dialog.form}
        saving={dialog.saving}
        detailLoading={dialog.detailLoading}
        onOpenChange={dialog.onOpenChange}
        onFieldChange={dialog.setField}
        onSubmit={(event) => void dialog.handleSubmit(event)}
        onCancel={dialog.close}
      />

      <SocialServiceDeleteDialog
        target={removal.deleteTarget}
        deleting={removal.deleting}
        onOpenChange={removal.onOpenChange}
        onConfirm={() => void removal.confirmDelete()}
      />
    </div>
  );
}
