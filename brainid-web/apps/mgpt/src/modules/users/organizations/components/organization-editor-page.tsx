import { Link } from '@tanstack/react-router';

import { ArrowLeftIcon } from 'lucide-react';

import {
  Button,
  Card,
  Skeleton,
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger
} from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useHashTab } from '../../../../hooks/use-hash-tab';
import { useI18n } from '../../../../i18n';
import { useOrganizationEditor } from '../hooks/use-organization-editor';
import { ORGANIZATION_TAB_IDS } from '../model';
import { OrganizationAccountTab } from './organization-account-tab';
import { OrganizationAdvancedTab } from './organization-advanced-tab';
import { OrganizationBasicTab } from './organization-basic-tab';
import { OrganizationComplianceTab } from './organization-compliance-tab';
import { OrganizationPasswordTab } from './organization-password-tab';
import { OrganizationSecurityTab } from './organization-security-tab';

type OrganizationEditorPageProps = {
  organizationId?: string;
};

export function OrganizationEditorPage({ organizationId }: OrganizationEditorPageProps) {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const [tab, changeTab] = useHashTab('basic', ORGANIZATION_TAB_IDS);
  const editor = useOrganizationEditor(organizationId);
  const { form } = editor;
  const title = organizationId
    ? form.orgName || t('organizations.form.editTitle')
    : t('organizations.form.createTitle');

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-start justify-between gap-3">
        <div className="flex items-start gap-2">
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            aria-label={t('organizations.editor.back')}
            render={<Link to="/users/organizations" />}
          >
            <ArrowLeftIcon className="size-4" />
          </Button>
          <h1 className="font-heading text-2xl font-semibold">{title}</h1>
        </div>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            render={<Link to="/users/organizations" />}
          >
            {t('organizations.form.cancel')}
          </Button>
          <Button
            type="button"
            size="sm"
            disabled={editor.saving || editor.loading || Boolean(editor.loadError)}
            onClick={() => void editor.save()}
          >
            {editor.saving ? t('organizations.form.saving') : t('organizations.form.submit')}
          </Button>
        </div>
      </header>

      {editor.loading ? (
        <Card className="space-y-4 p-6">
          <Skeleton className="h-8 w-56" />
          <Skeleton className="h-40 w-full" />
          <Skeleton className="h-40 w-full" />
        </Card>
      ) : editor.loadError ? (
        <Card className="flex min-h-52 flex-col items-center justify-center gap-3 px-6 text-center">
          <p className="text-sm text-muted-foreground">{editor.loadError}</p>
          <div className="flex items-center gap-2">
            <Button type="button" variant="outline" size="sm" onClick={editor.retry}>
              {t('common.retry')}
            </Button>
            <Button
              type="button"
              variant="ghost"
              size="sm"
              render={<Link to="/users/organizations" />}
            >
              {t('organizations.editor.back')}
            </Button>
          </div>
        </Card>
      ) : (
        <Card className="gap-0 overflow-hidden p-0">
          <Tabs value={tab} onValueChange={changeTab}>
            <div className="border-b bg-muted/20 px-2 py-1.5">
              <TabsList
                variant="line"
                className="justify-start overflow-x-auto [&>button]:flex-none [&>button]:px-3"
              >
                {ORGANIZATION_TAB_IDS.map((id) => (
                  <TabsTrigger key={id} value={id}>
                    {t(`organizations.tabs.${id}`)}
                  </TabsTrigger>
                ))}
              </TabsList>
            </div>

            <TabsContent value="basic" className="p-4 md:p-6">
              <OrganizationBasicTab
                form={form}
                treeNodes={editor.treeNodes}
                onFieldChange={editor.setField}
                onProfileChange={editor.setBasicProfileField}
              />
            </TabsContent>
            <TabsContent value="password" className="p-4 md:p-6">
              <OrganizationPasswordTab
                value={form.passwordPolicy}
                onChange={editor.setPasswordPolicyField}
              />
            </TabsContent>
            <TabsContent value="account" className="p-4 md:p-6">
              <OrganizationAccountTab items={form.accountItems} onChange={editor.setAccountItems} />
            </TabsContent>
            <TabsContent value="security" className="p-4 md:p-6">
              <OrganizationSecurityTab
                value={form.securityPolicy}
                onChange={editor.setSecurityPolicyField}
              />
            </TabsContent>
            <TabsContent value="compliance" className="p-4 md:p-6">
              <OrganizationComplianceTab
                value={form.enterprisePolicy}
                onChange={editor.setEnterprisePolicyField}
              />
            </TabsContent>
            <TabsContent value="advanced" className="p-4 md:p-6">
              <OrganizationAdvancedTab
                value={form.advancedPolicy}
                onChange={editor.setAdvancedPolicyField}
              />
            </TabsContent>
          </Tabs>
        </Card>
      )}
    </div>
  );
}
