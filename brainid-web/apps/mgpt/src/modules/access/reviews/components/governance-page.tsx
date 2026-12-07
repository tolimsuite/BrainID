import { Tabs, TabsContent, TabsList, TabsTrigger } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useHashTab } from '../../../../hooks/use-hash-tab';
import { useI18n } from '../../../../i18n';
import { useAccessReviewItems } from '../hooks/use-access-review-items';
import { useAccessReviews } from '../hooks/use-access-reviews';
import { GOVERNANCE_TABS } from '../model';
import { AccessReviewsTab } from './access-reviews-tab';
import { ReviewItemsDialog } from './review-items-dialog';
import { SodRulesTab } from './sod-rules-tab';
import { SodViolationsTab } from './sod-violations-tab';

export function GovernancePage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const [tab, setTab] = useHashTab('reviews', GOVERNANCE_TABS);
  const reviews = useAccessReviews();
  const reviewItems = useAccessReviewItems();

  return (
    <div ref={scope} className="space-y-6">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('governance.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('governance.description')}</p>
      </header>

      <Tabs value={tab} onValueChange={setTab}>
        <TabsList>
          <TabsTrigger value="reviews">{t('governance.tabs.reviews')}</TabsTrigger>
          <TabsTrigger value="sod-rules">{t('governance.tabs.sodRules')}</TabsTrigger>
          <TabsTrigger value="sod-violations">{t('governance.tabs.sodViolations')}</TabsTrigger>
        </TabsList>

        <TabsContent value="reviews" className="mt-4">
          <AccessReviewsTab
            refreshKey={reviews.refreshKey}
            onOpenItems={reviewItems.openItems}
            onCloseReview={(review) => void reviews.close(review)}
          />
        </TabsContent>

        <TabsContent value="sod-rules" className="mt-4">
          <SodRulesTab />
        </TabsContent>

        <TabsContent value="sod-violations" className="mt-4">
          <SodViolationsTab />
        </TabsContent>
      </Tabs>

      <ReviewItemsDialog
        review={reviewItems.review}
        items={reviewItems.items}
        loading={reviewItems.loading}
        decidingId={reviewItems.decidingId}
        onDecide={(item, decision) => void reviewItems.decide(item, decision)}
        onClose={reviewItems.closeItems}
      />
    </div>
  );
}
