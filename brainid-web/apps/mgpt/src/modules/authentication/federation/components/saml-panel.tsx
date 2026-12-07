import { StatusBadge } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import { upstreamSamlIdps, type UpstreamSamlIdp } from '../../../../services/federation';
import { DEFAULT_SAML_NAME_ID_FORMAT } from '../model';

export function SamlPanel() {
  const { t } = useI18n();

  return (
    <CrudPage<UpstreamSamlIdp>
      embedded
      idPrefix="upstream-saml"
      title={t('federation.saml.title')}
      description={t('federation.saml.description')}
      columns={[
        { key: 'name', label: t('common.name') },
        { key: 'entityId', label: t('federation.saml.columns.entityId') },
        { key: 'oauthUrl', label: t('federation.saml.columns.oauthUrl') },
        {
          key: 'jitEnabled',
          label: t('federation.oidc.columns.jit'),
          render: (row) => (
            <StatusBadge tone={row.jitEnabled === 1 ? 'success' : 'neutral'}>
              {row.jitEnabled === 1 ? t('common.yes') : t('common.no')}
            </StatusBadge>
          )
        },
        {
          key: 'status',
          label: t('common.status'),
          render: (row) => (
            <StatusBadge tone={row.status === 1 ? 'success' : 'neutral'}>
              {row.status === 1 ? t('risk.status.active') : t('risk.status.disabled')}
            </StatusBadge>
          )
        }
      ]}
      fields={[
        { name: 'name', label: t('common.name'), required: true },
        { name: 'entityId', label: t('federation.saml.form.entityId'), required: true },
        { name: 'oauthUrl', label: t('federation.saml.form.oauthUrl'), required: true },
        { name: 'sloUrl', label: t('federation.saml.form.sloUrl') },
        {
          name: 'signingCert',
          label: t('federation.saml.form.signingCert'),
          type: 'textarea',
          rows: 5,
          required: true
        },
        {
          name: 'nameIdFormat',
          label: t('federation.saml.form.nameIdFormat'),
          required: true
        },
        { name: 'mappingUsername', label: t('federation.saml.form.mappingUsername') },
        { name: 'mappingEmail', label: t('federation.saml.form.mappingEmail') },
        { name: 'mappingDisplayName', label: t('federation.saml.form.mappingDisplayName') },
        { name: 'jitEnabled', label: t('federation.oidc.form.jit'), type: 'checkbox' },
        {
          name: 'status',
          label: t('common.status'),
          type: 'select',
          options: [
            { value: '1', label: t('risk.status.active') },
            { value: '0', label: t('risk.status.disabled') }
          ]
        }
      ]}
      fetchPage={(page, size) => upstreamSamlIdps.list({ page, size })}
      rowKey={(row) => row.id}
      createItem={(values) =>
        upstreamSamlIdps.create!({
          name: String(values.name ?? ''),
          entityId: String(values.entityId ?? ''),
          oauthUrl: String(values.oauthUrl ?? ''),
          sloUrl: String(values.sloUrl ?? '') || undefined,
          signingCert: String(values.signingCert ?? ''),
          nameIdFormat: String(values.nameIdFormat ?? ''),
          attributeMapping: {
            username: String(values.mappingUsername ?? '') || undefined,
            email: String(values.mappingEmail ?? '') || undefined,
            displayName: String(values.mappingDisplayName ?? '') || undefined
          },
          jitEnabled: values.jitEnabled ? 1 : 0,
          status: Number(values.status ?? 1)
        })
      }
      updateItem={(row, values) =>
        upstreamSamlIdps.update!(row.id, {
          name: String(values.name ?? ''),
          entityId: String(values.entityId ?? ''),
          oauthUrl: String(values.oauthUrl ?? ''),
          sloUrl: String(values.sloUrl ?? '') || undefined,
          signingCert: String(values.signingCert ?? ''),
          nameIdFormat: String(values.nameIdFormat ?? ''),
          attributeMapping: {
            username: String(values.mappingUsername ?? '') || undefined,
            email: String(values.mappingEmail ?? '') || undefined,
            displayName: String(values.mappingDisplayName ?? '') || undefined
          },
          jitEnabled: values.jitEnabled ? 1 : 0,
          status: Number(values.status ?? 1)
        })
      }
      deleteItem={(row) => upstreamSamlIdps.remove!(row.id)}
      toForm={(row) =>
        row
          ? {
              name: row.name,
              entityId: row.entityId,
              oauthUrl: row.oauthUrl,
              sloUrl: row.sloUrl,
              signingCert: row.signingCert,
              nameIdFormat: row.nameIdFormat,
              mappingUsername: row.attributeMapping?.username,
              mappingEmail: row.attributeMapping?.email,
              mappingDisplayName: row.attributeMapping?.displayName,
              jitEnabled: row.jitEnabled === 1,
              status: String(row.status)
            }
          : {
              jitEnabled: true,
              status: '1',
              nameIdFormat: DEFAULT_SAML_NAME_ID_FORMAT
            }
      }
    />
  );
}
