import type { TreeNodeView, UserView } from '@brainid/api-client';

export const STATUS_ACTIVE = 1;
export const STATUS_DISABLED = 4;

export type UserEditorForm = {
  id?: string;
  username: string;
  displayName: string;
  nickName: string;
  email: string;
  mobile: string;
  employeeNumber: string;
  orgId: string;
  userType: string;
  jobTitle: string;
  jobLevel: string;
  manager: string;
  entryDate: string;
  quitDate: string;
  workEmail: string;
  workPhoneNumber: string;
  status: string;
  password: string;
  description: string;
  groupIds: string[];
  tagIds: string[];
};

export type OrganizationOption = {
  value: string;
  label: string;
  depth: number;
};

export function emptyUserEditorForm(): UserEditorForm {
  return {
    username: '',
    displayName: '',
    nickName: '',
    email: '',
    mobile: '',
    employeeNumber: '',
    orgId: '',
    userType: '',
    jobTitle: '',
    jobLevel: '',
    manager: '',
    entryDate: '',
    quitDate: '',
    workEmail: '',
    workPhoneNumber: '',
    status: String(STATUS_ACTIVE),
    password: '',
    description: '',
    groupIds: [],
    tagIds: []
  };
}

export function toUserEditorForm(user: UserView): UserEditorForm {
  return {
    id: user.id,
    username: user.username ?? '',
    displayName: user.displayName ?? '',
    nickName: user.nickName ?? '',
    email: user.email ?? '',
    mobile: user.mobile ?? '',
    employeeNumber: user.employeeNumber ?? '',
    orgId: user.orgId ?? '',
    userType: user.userType ?? '',
    jobTitle: user.jobTitle ?? '',
    jobLevel: user.jobLevel ?? '',
    manager: user.manager ?? '',
    entryDate: user.entryDate ?? '',
    quitDate: user.quitDate ?? '',
    workEmail: user.workEmail ?? '',
    workPhoneNumber: user.workPhoneNumber ?? '',
    status: String(user.status ?? STATUS_ACTIVE),
    password: '',
    description: user.description ?? '',
    groupIds: [],
    tagIds: []
  };
}

export function buildUserPayload(form: UserEditorForm): UserView {
  return {
    id: form.id,
    username: form.username.trim(),
    displayName: form.displayName.trim(),
    nickName: form.nickName.trim() || undefined,
    email: form.email.trim() || undefined,
    mobile: form.mobile.trim() || undefined,
    employeeNumber: form.employeeNumber.trim() || undefined,
    orgId: form.orgId,
    userType: form.userType.trim() || undefined,
    jobTitle: form.jobTitle.trim() || undefined,
    jobLevel: form.jobLevel.trim() || undefined,
    manager: form.manager.trim() || undefined,
    entryDate: form.entryDate.trim() || undefined,
    quitDate: form.quitDate.trim() || undefined,
    workEmail: form.workEmail.trim() || undefined,
    workPhoneNumber: form.workPhoneNumber.trim() || undefined,
    status: Number(form.status),
    password: form.password || undefined,
    description: form.description.trim() || undefined
  };
}

export function buildOrganizationOptions(treeNodes: TreeNodeView[]): OrganizationOption[] {
  const nodesByParent = new Map<string, TreeNodeView[]>();
  const keys = new Set(
    treeNodes.filter((node) => Boolean(node.key)).map((node) => node.key as string)
  );

  for (const node of treeNodes) {
    if (!node.key) {
      continue;
    }
    const parentKey =
      node.parentKey && node.parentKey !== node.key && keys.has(node.parentKey)
        ? node.parentKey
        : '';
    const children = nodesByParent.get(parentKey) ?? [];
    children.push(node);
    nodesByParent.set(parentKey, children);
  }

  const options: OrganizationOption[] = [];
  const visited = new Set<string>();

  function visit(parentKey: string, depth: number) {
    const children = [...(nodesByParent.get(parentKey) ?? [])].sort((left, right) =>
      (left.codePath ?? left.title ?? '').localeCompare(right.codePath ?? right.title ?? '')
    );
    for (const node of children) {
      if (!node.key || visited.has(node.key)) {
        continue;
      }
      visited.add(node.key);
      options.push({
        value: node.key,
        label: node.title ?? node.key,
        depth
      });
      visit(node.key, depth + 1);
    }
  }

  visit('', 0);
  return options;
}

export function organizationNameOf(user: UserView): string | undefined {
  return user.depts?.[0]?.orgName ?? undefined;
}
