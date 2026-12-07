import type { UserView } from '@brainid/api-client';

export const STATUS_ACTIVE = 1;
export const STATUS_DISABLED = 4;

export type FormState = {
  id?: string;
  username: string;
  displayName: string;
  email: string;
  mobile: string;
  employeeNumber: string;
  department: string;
  userType: string;
  status: string;
  password: string;
  description: string;
};

export function emptyForm(): FormState {
  return {
    username: '',
    displayName: '',
    email: '',
    mobile: '',
    employeeNumber: '',
    department: '',
    userType: '',
    status: String(STATUS_ACTIVE),
    password: '',
    description: ''
  };
}

export function toForm(user: UserView): FormState {
  return {
    id: user.id,
    username: user.username ?? '',
    displayName: user.displayName ?? '',
    email: user.email ?? '',
    mobile: user.mobile ?? '',
    employeeNumber: user.employeeNumber ?? '',
    department: user.department ?? '',
    userType: user.userType ?? '',
    status: String(user.status ?? STATUS_ACTIVE),
    password: '',
    description: user.description ?? ''
  };
}

export function buildUserPayload(form: FormState): UserView {
  return {
    id: form.id,
    username: form.username.trim(),
    displayName: form.displayName.trim(),
    email: form.email.trim() || undefined,
    mobile: form.mobile.trim() || undefined,
    employeeNumber: form.employeeNumber.trim() || undefined,
    department: form.department.trim() || undefined,
    userType: form.userType.trim() || undefined,
    status: Number(form.status),
    password: form.password || undefined,
    description: form.description.trim() || undefined
  };
}
