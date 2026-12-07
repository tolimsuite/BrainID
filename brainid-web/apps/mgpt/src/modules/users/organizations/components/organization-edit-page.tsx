import { useParams } from '@tanstack/react-router';

import { OrganizationEditorPage } from './organization-editor-page';

export function OrganizationEditPage() {
  const params = useParams({ strict: false }) as { orgId?: string };
  return <OrganizationEditorPage organizationId={params.orgId} />;
}
