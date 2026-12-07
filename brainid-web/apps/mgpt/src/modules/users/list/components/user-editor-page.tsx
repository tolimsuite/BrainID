import { useMemo } from 'react';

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
import { useUserEditor } from '../hooks/use-user-editor';
import { buildOrganizationOptions } from '../user-form';
import { UserEditorAssociationsTab } from './user-editor-associations-tab';
import { UserEditorBasicTab } from './user-editor-basic-tab';
import { UserEditorOrganizationTab } from './user-editor-organization-tab';

const USER_TABS = ['basic', 'organization', 'associations'] as const;

type UserEditorPageProps = {
  userId?: string;
};

export function UserEditorPage({ userId }: UserEditorPageProps) {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const [tab, changeTab] = useHashTab('basic', USER_TABS);
  const editor = useUserEditor(userId);
  const { form } = editor;
  const organizationOptions = useMemo(
    () => buildOrganizationOptions(editor.treeNodes),
    [editor.treeNodes]
  );
  const title = userId
    ? form.displayName || t('users.form.editTitle')
    : t('users.form.createTitle');

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-start justify-between gap-3">
        <div className="flex items-start gap-2">
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            aria-label={t('users.editor.back')}
            render={<Link to="/users/list" />}
          >
            <ArrowLeftIcon className="size-4" />
          </Button>
          <h1 className="font-heading text-2xl font-semibold">{title}</h1>
        </div>
        <div className="flex items-center gap-2">
          <Button type="button" variant="outline" size="sm" render={<Link to="/users/list" />}>
            {t('users.form.cancel')}
          </Button>
          <Button
            type="button"
            size="sm"
            disabled={editor.saving || editor.loading || Boolean(editor.loadError)}
            onClick={() => void editor.save()}
          >
            {editor.saving ? t('users.form.saving') : t('users.form.submit')}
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
            <Button type="button" variant="ghost" size="sm" render={<Link to="/users/list" />}>
              {t('users.editor.back')}
            </Button>
          </div>
        </Card>
      ) : (
        <>
          {!userId ? (
            <div className="rounded-lg border border-dashed bg-muted/20 px-4 py-3 text-sm text-muted-foreground">
              {t('users.editor.noSelfSignup')}
            </div>
          ) : null}
          <Card className="gap-0 overflow-hidden p-0">
            <Tabs value={tab} onValueChange={changeTab}>
              <div className="border-b bg-muted/20 px-2 py-1.5">
                <TabsList
                  variant="line"
                  className="justify-start overflow-x-auto [&>button]:flex-none [&>button]:px-3"
                >
                  <TabsTrigger value="basic">{t('users.editor.tabs.basic')}</TabsTrigger>
                  <TabsTrigger value="organization">
                    {t('users.editor.tabs.organization')}
                  </TabsTrigger>
                  <TabsTrigger value="associations">
                    {t('users.editor.tabs.associations')}
                  </TabsTrigger>
                </TabsList>
              </div>

              <TabsContent value="basic" className="p-4 md:p-6">
                <UserEditorBasicTab
                  form={form}
                  editing={Boolean(userId)}
                  generatingPassword={editor.generatingPassword}
                  onFieldChange={editor.setField}
                  onGeneratePassword={() => void editor.generatePassword()}
                />
              </TabsContent>
              <TabsContent value="organization" className="p-4 md:p-6">
                <UserEditorOrganizationTab
                  form={form}
                  organizationOptions={organizationOptions}
                  onFieldChange={editor.setField}
                />
              </TabsContent>
              <TabsContent value="associations" className="p-4 md:p-6">
                <UserEditorAssociationsTab
                  form={form}
                  groups={editor.groups}
                  tags={editor.tags}
                  onFieldChange={editor.setField}
                />
              </TabsContent>
            </Tabs>
          </Card>
        </>
      )}
    </div>
  );
}
