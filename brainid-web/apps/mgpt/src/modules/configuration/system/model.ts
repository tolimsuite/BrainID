import type { InstitutionView } from '@brainid/api-client';

export type InstitutionForm = {
  id?: string;
  name: string;
  fullName: string;
  division: string;
  description: string;
  contact: string;
  email: string;
  phone: string;
  fax: string;
  country: string;
  region: string;
  locality: string;
  street: string;
  postalCode: string;
  address: string;
  logo: string;
  domain: string;
  frontTitle: string;
  consoleDomain: string;
  consoleTitle: string;
  defaultUri: string;
};

export type InstitutionFormChange = <K extends keyof InstitutionForm>(
  key: K,
  value: InstitutionForm[K]
) => void;

export function emptyInstitutionForm(): InstitutionForm {
  return {
    name: '',
    fullName: '',
    division: '',
    description: '',
    contact: '',
    email: '',
    phone: '',
    fax: '',
    country: '',
    region: '',
    locality: '',
    street: '',
    postalCode: '',
    address: '',
    logo: '',
    domain: '',
    frontTitle: '',
    consoleDomain: '',
    consoleTitle: '',
    defaultUri: ''
  };
}

export function toInstitutionForm(institution: InstitutionView): InstitutionForm {
  return {
    id: institution.id,
    name: institution.name ?? '',
    fullName: institution.fullName ?? '',
    division: institution.division ?? '',
    description: institution.description ?? '',
    contact: institution.contact ?? '',
    email: institution.email ?? '',
    phone: institution.phone ?? '',
    fax: institution.fax ?? '',
    country: institution.country ?? '',
    region: institution.region ?? '',
    locality: institution.locality ?? '',
    street: institution.street ?? '',
    postalCode: institution.postalCode ?? '',
    address: institution.address ?? '',
    logo: institution.logo ?? '',
    domain: institution.domain ?? '',
    frontTitle: institution.frontTitle ?? '',
    consoleDomain: institution.consoleDomain ?? '',
    consoleTitle: institution.consoleTitle ?? '',
    defaultUri: institution.defaultUri ?? ''
  };
}

export function toInstitutionPayload(form: InstitutionForm): InstitutionView {
  return {
    id: form.id,
    name: form.name.trim(),
    fullName: form.fullName.trim() || undefined,
    division: form.division.trim() || undefined,
    description: form.description.trim() || undefined,
    contact: form.contact.trim() || undefined,
    email: form.email.trim() || undefined,
    phone: form.phone.trim() || undefined,
    fax: form.fax.trim() || undefined,
    country: form.country.trim() || undefined,
    region: form.region.trim() || undefined,
    locality: form.locality.trim() || undefined,
    street: form.street.trim() || undefined,
    postalCode: form.postalCode.trim() || undefined,
    address: form.address.trim() || undefined,
    logo: form.logo.trim() || undefined,
    domain: form.domain.trim() || undefined,
    frontTitle: form.frontTitle.trim() || undefined,
    consoleDomain: form.consoleDomain.trim() || undefined,
    consoleTitle: form.consoleTitle.trim() || undefined,
    defaultUri: form.defaultUri.trim() || undefined
  };
}
