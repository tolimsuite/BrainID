import { CheckCircle2Icon, RefreshCwIcon } from 'lucide-react';

import { Button, StatusBadge } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import {
  deleteSigningKey,
  fetchSigningKeys,
  generateSigningKey,
  type SigningKey
} from '../../../../services/signing-keys';
import { formatDate } from '../../../../utils/date';
import { KEY_ALGORITHMS, KEY_PURPOSES, signingKeyStatusTone } from '../model';
import { SigningKeysToolbar } from './signing-keys-toolbar';

interface SigningKeysTableProps {
  refreshKey: number;
  onRotate: () => void;
  onShowJwks: () => void;
  onActivate: (row: SigningKey) => void;
  onRetire: (row: SigningKey) => void;
}

export function SigningKeysTable({
  refreshKey,
  onRotate,
  onShowJwks,
  onActivate,
  onRetire
}: SigningKeysTableProps) {
  const { t, locale } = useI18n();

  return (
    <CrudPage<SigningKey>
      idPrefix="signing-keys"
      refreshKey={refreshKey}
      title={t('signingKeys.title')}
      description={t('signingKeys.description')}
      toolbar={<SigningKeysToolbar onRotate={onRotate} onShowJwks={onShowJwks} />}
      columns={[
        { key: 'name', label: t('common.name') },
        {
          key: 'purpose',
          label: t('signingKeys.columns.purpose'),
          render: (row) => <StatusBadge tone="info">{row.purpose}</StatusBadge>
        },
        { key: 'algorithm', label: t('signingKeys.columns.algorithm') },
        {
          key: 'status',
          label: t('common.status'),
          render: (row) => (
            <StatusBadge tone={signingKeyStatusTone(row.status)}>{row.status}</StatusBadge>
          )
        },
        {
          key: 'fingerprint',
          label: t('signingKeys.columns.fingerprint'),
          render: (row) => <span className="font-mono text-xs">{row.fingerprint || '—'}</span>
        },
        {
          key: 'createdDate',
          label: t('common.createdDate'),
          render: (row) => formatDate(row.createdDate, locale)
        }
      ]}
      fields={[
        { name: 'name', label: t('common.name'), required: true },
        {
          name: 'purpose',
          label: t('signingKeys.form.purpose'),
          type: 'select',
          required: true,
          options: KEY_PURPOSES.map((purpose) => ({ value: purpose, label: purpose }))
        },
        {
          name: 'algorithm',
          label: t('signingKeys.form.algorithm'),
          type: 'select',
          required: true,
          options: KEY_ALGORITHMS.map((algorithm) => ({ value: algorithm, label: algorithm }))
        }
      ]}
      fetchPage={(page, size) => fetchSigningKeys(page, size)}
      rowKey={(row) => row.id}
      createItem={(values) =>
        generateSigningKey({
          name: String(values.name ?? ''),
          purpose: String(values.purpose ?? ''),
          algorithm: String(values.algorithm ?? '')
        })
      }
      deleteItem={(row) => deleteSigningKey(row.id)}
      toForm={() => ({ purpose: 'oauth', algorithm: 'RS256' })}
      extraRowActions={(row) => (
        <>
          {row.status !== 'ACTIVE' ? (
            <Button
              type="button"
              variant="ghost"
              size="icon-sm"
              aria-label={t('signingKeys.activate')}
              onClick={() => onActivate(row)}
            >
              <CheckCircle2Icon className="size-4" />
            </Button>
          ) : (
            <Button
              type="button"
              variant="ghost"
              size="icon-sm"
              aria-label={t('signingKeys.retire')}
              onClick={() => onRetire(row)}
            >
              <RefreshCwIcon className="size-4" />
            </Button>
          )}
        </>
      )}
    />
  );
}
