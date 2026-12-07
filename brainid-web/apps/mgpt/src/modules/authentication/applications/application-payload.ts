import type { ApplicationDto } from '@brainid/api-client';

export type ApplicationFormState = {
  id?: string;
  appName: string;
  loginUrl: string;
  category: string;
  protocol: string;
  vendor: string;
  vendorUrl: string;
  description: string;
  status: string;
};

type ApplicationPayloadInput = {
  form: ApplicationFormState;
  editing: ApplicationDto | null;
  createTemplate: ApplicationDto | null;
};

export function buildApplicationPayload({
  form,
  editing,
  createTemplate
}: ApplicationPayloadInput): ApplicationDto {
  const fields: Omit<ApplicationDto, 'id'> = {
    appName: form.appName.trim(),
    loginUrl: form.loginUrl.trim() || undefined,
    category: form.category.trim() || undefined,
    protocol: form.protocol,
    vendor: form.vendor.trim() || undefined,
    vendorUrl: form.vendorUrl.trim() || undefined,
    description: form.description.trim() || undefined,
    status: Number(form.status)
  };

  if (editing) {
    return {
      ...fields,
      id: form.id ?? editing.id ?? '',
      sortIndex: editing.sortIndex,
      logoutType: editing.logoutType,
      isExtendAttr: editing.isExtendAttr,
      isSignature: editing.isSignature,
      isAdapter: editing.isAdapter,
      visible: editing.visible
    };
  }

  return {
    ...(createTemplate ?? {}),
    ...fields,
    id: form.id ?? createTemplate?.id ?? '',
    visible: createTemplate?.visible ?? 1
  };
}
