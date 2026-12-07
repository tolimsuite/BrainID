import { useState, type FormEvent } from 'react';

import { UploadIcon } from 'lucide-react';

import { Button, Card, Field, FieldGroup, FieldLabel, Input, toast } from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../../i18n';
import { uploadFile } from '../../../../services/files';
import { describeError } from '../../../../utils/errors';

export function FilesPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const [file, setFile] = useState<File | null>(null);
  const [uploading, setUploading] = useState(false);
  const [result, setResult] = useState('');

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!file || uploading) {
      return;
    }
    setUploading(true);
    try {
      const stored = await uploadFile(file);
      setResult(stored);
      toast.success(t('files.uploaded'), { id: 'file-upload' });
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), { id: 'file-upload' });
    } finally {
      setUploading(false);
    }
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="space-y-1">
        <h1 className="font-heading text-2xl font-semibold">{t('files.title')}</h1>
        <p className="text-sm text-muted-foreground">{t('files.description')}</p>
      </header>

      <Card className="max-w-xl p-5">
        <form onSubmit={submit}>
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor="file-upload">{t('files.selectFile')}</FieldLabel>
              <Input
                id="file-upload"
                type="file"
                onChange={(event) => setFile(event.target.files?.[0] ?? null)}
              />
            </Field>
          </FieldGroup>
          <div className="mt-4 flex justify-end">
            <Button type="submit" disabled={!file || uploading}>
              <UploadIcon className="size-4" />
              {uploading ? t('common.saving') : t('files.upload')}
            </Button>
          </div>
        </form>
      </Card>

      {result ? (
        <Card className="max-w-xl p-4">
          <p className="text-sm font-medium">{t('files.result')}</p>
          <p className="mt-2 break-all font-mono text-xs text-muted-foreground">{result}</p>
        </Card>
      ) : null}
    </div>
  );
}
