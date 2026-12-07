import { useState } from 'react';

import {
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  Separator,
  StatusBadge
} from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import type { UcProfile } from '../../../utils/uc-api';
import type { ContactKind } from '../model';
import { ContactChangeDialog } from './contact-change-dialog';

type ProfileContactCardProps = {
  profile: UcProfile;
  onProfileChange: (profile: UcProfile) => void;
};

type ContactRowProps = {
  label: string;
  value: string | undefined;
  verified: boolean;
  actionLabel: string;
  onAction: () => void;
  disabled?: boolean;
  hint?: string;
};

function ContactRow({
  label,
  value,
  verified,
  actionLabel,
  onAction,
  disabled,
  hint
}: ContactRowProps) {
  const { t } = useI18n();

  return (
    <div className="flex flex-wrap items-center justify-between gap-3">
      <div className="min-w-0 space-y-1">
        <p className="text-xs text-muted-foreground">{label}</p>
        <div role="status" aria-live="polite" className="flex flex-wrap items-center gap-2">
          {value ? <span className="text-sm font-medium break-all">{value}</span> : null}
          <StatusBadge tone={verified ? 'success' : 'neutral'}>
            {verified ? t('profile.verified') : t('profile.unverified')}
          </StatusBadge>
        </div>
      </div>
      <div className="flex max-w-64 flex-col items-end gap-1">
        <Button type="button" variant="outline" size="sm" disabled={disabled} onClick={onAction}>
          {actionLabel}
        </Button>
        {disabled && hint ? (
          <p className="text-right text-xs text-muted-foreground">{hint}</p>
        ) : null}
      </div>
    </div>
  );
}

export function ProfileContactCard({ profile, onProfileChange }: ProfileContactCardProps) {
  const { t } = useI18n();
  const [openKind, setOpenKind] = useState<ContactKind | null>(null);

  return (
    <Card>
      <CardHeader>
        <h2 className="font-heading text-xl font-semibold">{t('profile.contactSection')}</h2>
        <CardDescription>{t('profile.contactDescription')}</CardDescription>
      </CardHeader>
      <CardContent className="space-y-4">
        <ContactRow
          label={t('profile.email')}
          value={profile.email}
          verified={profile.emailVerified === true}
          actionLabel={t('profile.changeEmail')}
          onAction={() => setOpenKind('email')}
        />
        <Separator />
        <ContactRow
          label={t('profile.mobile')}
          value={profile.mobile}
          verified={profile.mobileVerified === true}
          actionLabel={t('profile.changeMobile')}
          disabled={profile.smsAvailable === false}
          hint={t('profile.smsUnavailable')}
          onAction={() => setOpenKind('mobile')}
        />
      </CardContent>
      <ContactChangeDialog
        kind="email"
        open={openKind === 'email'}
        onOpenChange={(open) => setOpenKind(open ? 'email' : null)}
        onChanged={onProfileChange}
      />
      <ContactChangeDialog
        kind="mobile"
        open={openKind === 'mobile'}
        onOpenChange={(open) => setOpenKind(open ? 'mobile' : null)}
        onChanged={onProfileChange}
      />
    </Card>
  );
}
