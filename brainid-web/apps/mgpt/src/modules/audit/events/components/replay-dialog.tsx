import type { Dispatch, FormEvent, SetStateAction } from 'react';

import {
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Field,
  FieldGroup,
  FieldLabel,
  Input
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { ReplayFormState } from '../model';

export function ReplayDialog({
  open,
  onOpenChange,
  form,
  setForm,
  replaying,
  onSubmit
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  form: ReplayFormState;
  setForm: Dispatch<SetStateAction<ReplayFormState>>;
  replaying: boolean;
  onSubmit: (event: FormEvent<HTMLFormElement>) => Promise<void>;
}) {
  const { t } = useI18n();

  return (
    <Dialog open={open} onOpenChange={(next) => !replaying && onOpenChange(next)}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t('audit.events.replayTitle')}</DialogTitle>
          <DialogDescription>{t('audit.events.replayDescription')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit}>
          <FieldGroup className="grid gap-4">
            <Field>
              <FieldLabel htmlFor="replay-event-ids">{t('audit.events.form.eventIds')}</FieldLabel>
              <Input
                id="replay-event-ids"
                value={form.eventIds}
                onChange={(event) =>
                  setForm((current) => ({ ...current, eventIds: event.target.value }))
                }
                placeholder="id1, id2"
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="replay-event-type">
                {t('audit.events.columns.eventType')}
              </FieldLabel>
              <Input
                id="replay-event-type"
                value={form.eventType}
                onChange={(event) =>
                  setForm((current) => ({ ...current, eventType: event.target.value }))
                }
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="replay-from">{t('audit.events.form.from')}</FieldLabel>
              <Input
                id="replay-from"
                type="datetime-local"
                value={form.from}
                onChange={(event) =>
                  setForm((current) => ({ ...current, from: event.target.value }))
                }
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="replay-to">{t('audit.events.form.to')}</FieldLabel>
              <Input
                id="replay-to"
                type="datetime-local"
                value={form.to}
                onChange={(event) => setForm((current) => ({ ...current, to: event.target.value }))}
              />
            </Field>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button
              type="button"
              variant="outline"
              disabled={replaying}
              onClick={() => onOpenChange(false)}
            >
              {t('common.cancel')}
            </Button>
            <Button type="submit" disabled={replaying}>
              {replaying ? t('common.saving') : t('common.save')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
