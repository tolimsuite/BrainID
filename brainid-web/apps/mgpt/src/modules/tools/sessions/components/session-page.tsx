import { RefreshCwIcon } from 'lucide-react';

import { Button, Card } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../../i18n';
import { useSessions } from '../hooks/use-sessions';
import { SessionPagination } from './session-pagination';
import { SessionTable } from './session-table';
import { SessionToolbar } from './session-toolbar';
import { TerminateSessionDialog } from './terminate-session-dialog';

export function SessionPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const sessions = useSessions();

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('sessions.title')}</h1>
        <Button type="button" variant="outline" size="sm" onClick={sessions.reload}>
          <RefreshCwIcon className="size-3.5" />
          {t('sessions.refresh')}
        </Button>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <SessionToolbar
          searchInput={sessions.searchInput}
          loginTypeFilter={sessions.loginTypeFilter}
          loginTypeItems={sessions.loginTypeItems}
          onSearchInputChange={sessions.setSearchInput}
          onSearch={sessions.submitSearch}
          onLoginTypeChange={sessions.changeLoginType}
        />
        <SessionTable
          rows={sessions.rows}
          loading={sessions.loading}
          failed={sessions.failed}
          loginTypeItems={sessions.loginTypeItems}
          onRetry={sessions.reload}
          onTerminate={sessions.requestTerminate}
        />
        <SessionPagination
          page={sessions.page}
          totalPage={sessions.totalPage}
          total={sessions.total}
          pageSize={sessions.pageSize}
          loading={sessions.loading}
          onPrevious={sessions.goToPreviousPage}
          onNext={sessions.goToNextPage}
          onPageSizeChange={sessions.changePageSize}
        />
      </Card>

      <TerminateSessionDialog
        target={sessions.terminateTarget}
        terminating={sessions.terminating}
        onConfirm={() => void sessions.confirmTerminate()}
        onClose={sessions.closeTerminate}
      />
    </div>
  );
}
