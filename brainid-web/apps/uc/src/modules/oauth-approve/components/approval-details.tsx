import { Button, Checkbox } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import type { OauthApproval } from '../../../utils/uc-api';
import { scopeLabel } from '../model';

type ApprovalDetailsProps = {
  approval: OauthApproval;
  selected: Set<string>;
  busy: boolean;
  onToggle: (scope: string, checked: boolean) => void;
  onApprove: () => void;
  onDeny: () => void;
};

export function ApprovalDetails({
  approval,
  selected,
  busy,
  onToggle,
  onApprove,
  onDeny
}: ApprovalDetailsProps) {
  const { t } = useI18n();

  return (
    <>
      <div>
        <p className="text-sm font-medium">{approval.appName}</p>
        <p className="font-mono text-xs text-muted-foreground">{approval.clientId}</p>
      </div>
      <section className="space-y-2">
        <h2 className="text-sm font-medium">{t('approval.scopes')}</h2>
        <ul className="space-y-2">
          {approval.scopes.map((scope) => (
            <li key={scope} className="flex items-center gap-2">
              <Checkbox
                id={`scope-${scope}`}
                checked={selected.has(scope)}
                onCheckedChange={(checked) => onToggle(scope, checked === true)}
              />
              <label htmlFor={`scope-${scope}`} className="text-sm">
                <span className="font-medium">{scopeLabel(scope, t)}</span>
                <span className="ml-2 font-mono text-xs text-muted-foreground">{scope}</span>
              </label>
            </li>
          ))}
        </ul>
      </section>
      <div className="flex gap-3">
        <Button type="button" variant="brand" disabled={busy} onClick={onApprove}>
          {t('approval.approve')}
        </Button>
        <Button type="button" variant="outline" disabled={busy} onClick={onDeny}>
          {t('approval.deny')}
        </Button>
      </div>
    </>
  );
}
