import { useState, type FormEvent } from 'react';

import { SearchIcon } from 'lucide-react';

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
  Input,
  StatusBadge,
  Textarea
} from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import {
  discoverOidc,
  upstreamOidcIdps,
  type UpstreamOidcIdp
} from '../../../../services/federation';
import { describeError } from '../../../../utils/errors';

export function OidcPanel() {
  const { t } = useI18n();
  const [discoverOpen, setDiscoverOpen] = useState(false);
  const [discoverIssuer, setDiscoverIssuer] = useState('');
  const [discoverResult, setDiscoverResult] = useState('');
  const [discovering, setDiscovering] = useState(false);

  async function discover(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (discovering) {
      return;
    }
    setDiscovering(true);
    try {
      const result = await discoverOidc(discoverIssuer.trim());
      setDiscoverResult(JSON.stringify(result, null, 2));
    } catch (error) {
      setDiscoverResult(describeError(error, t('common.loadFailed')));
    } finally {
      setDiscovering(false);
    }
  }

  return (
    <>
      <CrudPage<UpstreamOidcIdp>
        embedded
        idPrefix="upstream-oidc"
        title={t('federation.oidc.title')}
        description={t('federation.oidc.description')}
        toolbar={
          <Button type="button" variant="outline" size="sm" onClick={() => setDiscoverOpen(true)}>
            <SearchIcon className="size-3.5" />
            {t('federation.oidc.discover')}
          </Button>
        }
        columns={[
          { key: 'name', label: t('common.name') },
          { key: 'issuer', label: t('federation.oidc.columns.issuer') },
          { key: 'clientId', label: t('federation.oidc.columns.clientId') },
          {
            key: 'jitEnabled',
            label: t('federation.oidc.columns.jit'),
            render: (row) => (
              <StatusBadge tone={row.jitEnabled ? 'success' : 'neutral'}>
                {row.jitEnabled ? t('common.yes') : t('common.no')}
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
          { name: 'issuer', label: t('federation.oidc.form.issuer'), required: true },
          { name: 'clientId', label: t('federation.oidc.form.clientId'), required: true },
          {
            name: 'clientSecret',
            label: t('federation.oidc.form.clientSecret'),
            type: 'password'
          },
          { name: 'scopes', label: t('federation.oidc.form.scopes') },
          {
            name: 'authorizationEndpoint',
            label: t('federation.oidc.form.authorizationEndpoint')
          },
          { name: 'tokenEndpoint', label: t('federation.oidc.form.tokenEndpoint') },
          { name: 'userinfoEndpoint', label: t('federation.oidc.form.userinfoEndpoint') },
          { name: 'jwksUri', label: t('federation.oidc.form.jwksUri') },
          {
            name: 'attributeMapping',
            label: t('federation.oidc.form.attributeMapping'),
            type: 'textarea',
            rows: 5,
            help: t('federation.oidc.form.attributeMappingHelp')
          },
          { name: 'jitEnabled', label: t('federation.oidc.form.jit'), type: 'checkbox' },
          {
            name: 'status',
            label: t('common.status'),
            type: 'select',
            options: [
              { value: '1', label: t('risk.status.active') },
              { value: '2', label: t('risk.status.disabled') }
            ]
          }
        ]}
        fetchPage={(page, size) => upstreamOidcIdps.list({ page, size })}
        rowKey={(row) => row.id}
        createItem={(values) =>
          upstreamOidcIdps.create!({
            name: String(values.name ?? ''),
            issuer: String(values.issuer ?? ''),
            clientId: String(values.clientId ?? ''),
            clientSecret: String(values.clientSecret ?? '') || undefined,
            scopes: String(values.scopes ?? '') || undefined,
            authorizationEndpoint: String(values.authorizationEndpoint ?? '') || undefined,
            tokenEndpoint: String(values.tokenEndpoint ?? '') || undefined,
            userinfoEndpoint: String(values.userinfoEndpoint ?? '') || undefined,
            jwksUri: String(values.jwksUri ?? '') || undefined,
            attributeMapping: String(values.attributeMapping ?? '') || undefined,
            jitEnabled: Boolean(values.jitEnabled),
            status: Number(values.status ?? 1)
          })
        }
        updateItem={(row, values) =>
          upstreamOidcIdps.update!(row.id, {
            name: String(values.name ?? ''),
            issuer: String(values.issuer ?? ''),
            clientId: String(values.clientId ?? ''),
            clientSecret: String(values.clientSecret ?? '') || undefined,
            scopes: String(values.scopes ?? '') || undefined,
            authorizationEndpoint: String(values.authorizationEndpoint ?? '') || undefined,
            tokenEndpoint: String(values.tokenEndpoint ?? '') || undefined,
            userinfoEndpoint: String(values.userinfoEndpoint ?? '') || undefined,
            jwksUri: String(values.jwksUri ?? '') || undefined,
            attributeMapping: String(values.attributeMapping ?? '') || undefined,
            jitEnabled: Boolean(values.jitEnabled),
            status: Number(values.status ?? 1)
          })
        }
        deleteItem={(row) => upstreamOidcIdps.remove!(row.id)}
        toForm={(row) =>
          row
            ? {
                name: row.name,
                issuer: row.issuer,
                clientId: row.clientId,
                scopes: row.scopes,
                authorizationEndpoint: row.authorizationEndpoint,
                tokenEndpoint: row.tokenEndpoint,
                userinfoEndpoint: row.userinfoEndpoint,
                jwksUri: row.jwksUri,
                attributeMapping: row.attributeMapping,
                jitEnabled: row.jitEnabled,
                status: String(row.status)
              }
            : { jitEnabled: true, status: '1' }
        }
      />

      <Dialog open={discoverOpen} onOpenChange={(open) => !discovering && setDiscoverOpen(open)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{t('federation.oidc.discoverTitle')}</DialogTitle>
            <DialogDescription>{t('federation.oidc.discoverDescription')}</DialogDescription>
          </DialogHeader>
          <form onSubmit={discover}>
            <FieldGroup>
              <Field>
                <FieldLabel htmlFor="discover-issuer">
                  {t('federation.oidc.form.issuer')}
                </FieldLabel>
                <Input
                  id="discover-issuer"
                  value={discoverIssuer}
                  onChange={(event) => setDiscoverIssuer(event.target.value)}
                  required
                />
              </Field>
            </FieldGroup>
            <Textarea readOnly rows={8} className="mt-4 font-mono text-xs" value={discoverResult} />
            <DialogFooter className="mt-4">
              <Button type="button" variant="outline" onClick={() => setDiscoverOpen(false)}>
                {t('common.close')}
              </Button>
              <Button type="submit" disabled={discovering}>
                {discovering ? t('common.loading') : t('federation.oidc.discover')}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>
    </>
  );
}
