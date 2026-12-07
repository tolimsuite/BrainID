import { useParams } from '@tanstack/react-router';

import { UserEditorPage } from './user-editor-page';

export function UserEditPage() {
  const params = useParams({ strict: false }) as { userId?: string };
  return <UserEditorPage userId={params.userId} />;
}
