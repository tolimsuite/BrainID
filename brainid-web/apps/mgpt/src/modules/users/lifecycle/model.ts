export const LOOKUP_TYPES = [
  'userById',
  'userByUsername',
  'organizationById',
  'groupById',
  'roleChain',
  'effectiveRoles',
  'groupMembersIn',
  'groupsWithoutMember',
  'roleMembersIn',
  'roleMemberCount',
  'rolesWithoutMember',
  'groupsInRole',
  'resourceTree',
  'groupTree',
  'sessionPolicy'
] as const;

export type LookupType = (typeof LOOKUP_TYPES)[number];

const LOOKUP_TYPES_WITHOUT_ID: readonly LookupType[] = [
  'resourceTree',
  'groupTree',
  'sessionPolicy'
];

export function lookupNeedsId(type: LookupType): boolean {
  return !LOOKUP_TYPES_WITHOUT_ID.includes(type);
}
