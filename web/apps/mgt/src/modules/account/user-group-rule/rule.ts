import type { MessageParams } from '@brainid/site-i18n';

export type RuleMatch = 'all' | 'any';

export interface RuleCondition {
  field: string;
  operator: string;
  value?: unknown;
  key?: string;
}

export interface RuleGroup {
  match: RuleMatch;
  conditions: RuleNode[];
}

export type RuleNode = RuleGroup | RuleCondition;

export function isRuleGroup(node: RuleNode): node is RuleGroup {
  return 'conditions' in node;
}

export type RuleFieldType =
  | 'text'
  | 'status'
  | 'boolean'
  | 'number'
  | 'date'
  | 'datetime'
  | 'organization'
  | 'userGroup'
  | 'position';

export type RuleValueKind =
  | 'text'
  | 'number'
  | 'days'
  | 'status'
  | 'boolean'
  | 'date'
  | 'datetime'
  | 'organization'
  | 'userGroup'
  | 'position'
  | 'none';

interface RuleFieldDefinition {
  type: RuleFieldType;
  operators: readonly string[];
}

export const RULE_MAX_GROUP_DEPTH = 5;
export const RULE_MAX_CONDITIONS = 50;

const TEXT_OPERATORS = [
  'eq',
  'ne',
  'contains',
  'not_contains',
  'starts_with',
  'ends_with',
  'is_empty',
  'is_not_empty'
] as const;

const DATE_OPERATORS = [
  'after',
  'before',
  'within_days',
  'not_within_days',
  'is_empty',
  'is_not_empty'
] as const;

const ORGANIZATION_OPERATORS = ['in', 'not_in', 'in_subtree', 'not_in_subtree'] as const;

const RULE_FIELD_DEFINITIONS: Record<string, RuleFieldDefinition> = {
  username: { type: 'text', operators: TEXT_OPERATORS },
  fullName: { type: 'text', operators: TEXT_OPERATORS },
  nickName: { type: 'text', operators: TEXT_OPERATORS },
  email: { type: 'text', operators: TEXT_OPERATORS },
  phone: { type: 'text', operators: TEXT_OPERATORS },
  dataOrigin: { type: 'text', operators: TEXT_OPERATORS },
  identitySourceId: { type: 'text', operators: TEXT_OPERATORS },
  identityBound: { type: 'boolean', operators: ['eq'] },
  status: { type: 'status', operators: ['in', 'not_in'] },
  emailVerified: { type: 'boolean', operators: ['eq'] },
  phoneVerified: { type: 'boolean', operators: ['eq'] },
  authTotal: { type: 'number', operators: ['eq', 'gt', 'gte', 'lt', 'lte'] },
  createTime: { type: 'datetime', operators: DATE_OPERATORS },
  lastAuthTime: { type: 'datetime', operators: DATE_OPERATORS },
  expireDate: { type: 'date', operators: DATE_OPERATORS },
  organization: { type: 'organization', operators: ORGANIZATION_OPERATORS },
  userGroup: { type: 'userGroup', operators: ['in', 'not_in'] },
  position: { type: 'position', operators: ['in', 'not_in'] },
  customField: { type: 'text', operators: TEXT_OPERATORS }
};

export const RULE_FIELD_KEYS = Object.keys(RULE_FIELD_DEFINITIONS);

export const STATUS_VALUES = [
  'enabled',
  'disabled',
  'locked',
  'expired_locked',
  'password_expired_locked'
] as const;

export function fieldType(field: string): RuleFieldType {
  return RULE_FIELD_DEFINITIONS[field]?.type ?? 'text';
}

export function operatorsForField(field: string): readonly string[] {
  return RULE_FIELD_DEFINITIONS[field]?.operators ?? TEXT_OPERATORS;
}

export function operatorLabelKey(field: string, operator: string): string {
  const type = fieldType(field);
  if (type === 'status') {
    return `pages.account.user_group_rule.operator.status.${operator}`;
  }
  if (type === 'organization') {
    return `pages.account.user_group_rule.operator.organization.${operator}`;
  }
  if (type === 'userGroup') {
    return `pages.account.user_group_rule.operator.userGroup.${operator}`;
  }
  if (type === 'position') {
    return `pages.account.user_group_rule.operator.position.${operator}`;
  }
  return `pages.account.user_group_rule.operator.${operator}`;
}

export function valueKind(field: string, operator: string): RuleValueKind {
  if (operator === 'is_empty' || operator === 'is_not_empty') {
    return 'none';
  }
  const type = fieldType(field);
  switch (type) {
    case 'text':
      return 'text';
    case 'status':
      return 'status';
    case 'boolean':
      return 'boolean';
    case 'number':
      return 'number';
    case 'organization':
      return 'organization';
    case 'userGroup':
      return 'userGroup';
    case 'position':
      return 'position';
    case 'date':
    case 'datetime':
      return operator === 'within_days' || operator === 'not_within_days' ? 'days' : type;
  }
}

function initialValue(field: string, operator: string): unknown {
  switch (valueKind(field, operator)) {
    case 'status':
      return ['enabled'];
    case 'boolean':
      return true;
    case 'text':
      return '';
    case 'organization':
      return [];
    case 'userGroup':
      return [];
    case 'position':
      return [];
    default:
      return undefined;
  }
}

export function createCondition(field = 'status'): RuleCondition {
  const operator = operatorsForField(field)[0] ?? 'eq';
  const condition: RuleCondition = { field, operator, value: initialValue(field, operator) };
  if (field === 'customField') {
    condition.key = '';
  }
  return condition;
}

export function createRule(): RuleGroup {
  return { match: 'all', conditions: [createCondition()] };
}

export function createSubGroup(): RuleGroup {
  return { match: 'any', conditions: [createCondition()] };
}

export function changeConditionField(condition: RuleCondition, field: string): RuleCondition {
  if (condition.field === field) {
    return condition;
  }
  return createCondition(field);
}

export function changeConditionOperator(
  condition: RuleCondition,
  operator: string
): RuleCondition {
  const next: RuleCondition = {
    field: condition.field,
    operator,
    value: initialValue(condition.field, operator)
  };
  if (condition.field === 'customField') {
    next.key = condition.key ?? '';
  }
  return next;
}

export function countRuleConditions(node: RuleNode): number {
  if (!isRuleGroup(node)) {
    return 1;
  }
  return node.conditions.reduce((total, child) => total + countRuleConditions(child), 0);
}

export function isRuleGroupValue(value: unknown): value is RuleGroup {
  if (typeof value !== 'object' || value === null) {
    return false;
  }
  const candidate = value as { match?: unknown; conditions?: unknown };
  return (candidate.match === 'all' || candidate.match === 'any') && Array.isArray(candidate.conditions);
}

export function toRule(value: Record<string, unknown> | null | undefined): RuleGroup {
  return value && isRuleGroupValue(value) ? value : createRule();
}

function normalizeJsonValue(value: unknown): unknown {
  if (Array.isArray(value)) {
    return value.map(normalizeJsonValue);
  }
  if (value !== null && typeof value === 'object') {
    return Object.fromEntries(
      Object.entries(value as Record<string, unknown>)
        .sort(([left], [right]) => (left < right ? -1 : left > right ? 1 : 0))
        .map(([key, entry]) => [key, normalizeJsonValue(entry)])
    );
  }
  return value;
}

export function areRulesEqual(left: RuleGroup, right: RuleGroup): boolean {
  return JSON.stringify(normalizeJsonValue(left)) === JSON.stringify(normalizeJsonValue(right));
}

export function collectOrganizationIds(node: RuleNode): string[] {
  if (!isRuleGroup(node)) {
    return node.field === 'organization' && Array.isArray(node.value)
      ? node.value.map(String)
      : [];
  }
  return Array.from(new Set(node.conditions.flatMap(collectOrganizationIds)));
}

export function collectUserGroupIds(node: RuleNode): string[] {
  if (!isRuleGroup(node)) {
    return node.field === 'userGroup' && Array.isArray(node.value)
      ? node.value.map(String)
      : [];
  }
  return Array.from(new Set(node.conditions.flatMap(collectUserGroupIds)));
}

export function collectPositionIds(node: RuleNode): string[] {
  if (!isRuleGroup(node)) {
    return node.field === 'position' && Array.isArray(node.value)
      ? node.value.map(String)
      : [];
  }
  return Array.from(new Set(node.conditions.flatMap(collectPositionIds)));
}

export type RuleTranslator = (key: string, params?: MessageParams) => string;

function summarizeNode(
  node: RuleNode,
  t: RuleTranslator,
  organizationNames: Record<string, string>,
  userGroupNames: Record<string, string>,
  positionNames: Record<string, string>,
  isRoot: boolean
): string {
  if (!isRuleGroup(node)) {
    return summarizeCondition(node, t, organizationNames, userGroupNames, positionNames);
  }
  const parts = node.conditions.map((child) =>
    summarizeNode(child, t, organizationNames, userGroupNames, positionNames, false)
  );
  if (parts.length === 0) {
    return t('pages.account.user_group_rule.summary.empty');
  }
  if (parts.length === 1) {
    return isRoot
      ? parts[0]
      : t('pages.account.user_group_rule.summary.group', { content: parts[0] });
  }
  const joiner =
    node.match === 'all'
      ? t('pages.account.user_group_rule.summary.and')
      : t('pages.account.user_group_rule.summary.or');
  const joined = parts.join(` ${joiner} `);
  return isRoot
    ? joined
    : t('pages.account.user_group_rule.summary.group', { content: joined });
}

function summarizeCondition(
  condition: RuleCondition,
  t: RuleTranslator,
  organizationNames: Record<string, string>,
  userGroupNames: Record<string, string>,
  positionNames: Record<string, string>
): string {
  const field =
    condition.field === 'customField'
      ? t('pages.account.user_group_rule.summary.custom_field', { key: condition.key ?? '' })
      : t(`pages.account.user_group_rule.field.${condition.field}`);
  const value = formatConditionValue(
    condition,
    t,
    organizationNames,
    userGroupNames,
    positionNames
  );
  const type = fieldType(condition.field);
  if (type === 'status') {
    return t(`pages.account.user_group_rule.summary.status.${condition.operator}`, {
      field,
      value
    });
  }
  if (type === 'organization') {
    return t(`pages.account.user_group_rule.summary.organization.${condition.operator}`, {
      field,
      value
    });
  }
  if (type === 'userGroup') {
    return t(`pages.account.user_group_rule.summary.user_group.${condition.operator}`, {
      field,
      value
    });
  }
  if (type === 'position') {
    return t(`pages.account.user_group_rule.summary.position.${condition.operator}`, {
      field,
      value
    });
  }
  if (type === 'boolean') {
    return t('pages.account.user_group_rule.summary.boolean', { field, value });
  }
  return t(`pages.account.user_group_rule.summary.${condition.operator}`, { field, value });
}

function formatConditionValue(
  condition: RuleCondition,
  t: RuleTranslator,
  organizationNames: Record<string, string>,
  userGroupNames: Record<string, string>,
  positionNames: Record<string, string>
): string {
  const kind = valueKind(condition.field, condition.operator);
  const value = condition.value;
  if (kind === 'none') {
    return '';
  }
  if (kind === 'status') {
    const values = Array.isArray(value) ? value.map(String) : [];
    return values
      .map((entry) => t(`pages.account.user_group_rule.status.${entry}`))
      .join(t('pages.account.user_group_rule.summary.separator'));
  }
  if (kind === 'organization') {
    const values = Array.isArray(value) ? value.map(String) : [];
    return values
      .map((entry) => organizationNames[entry] ?? entry)
      .join(t('pages.account.user_group_rule.summary.separator'));
  }
  if (kind === 'userGroup') {
    const values = Array.isArray(value) ? value.map(String) : [];
    return values
      .map((entry) => userGroupNames[entry] ?? entry)
      .join(t('pages.account.user_group_rule.summary.separator'));
  }
  if (kind === 'position') {
    const values = Array.isArray(value) ? value.map(String) : [];
    return values
      .map((entry) => positionNames[entry] ?? entry)
      .join(t('pages.account.user_group_rule.summary.separator'));
  }
  if (kind === 'boolean') {
    return value === true
      ? t('pages.account.user_group_rule.summary.boolean.true')
      : t('pages.account.user_group_rule.summary.boolean.false');
  }
  return value === undefined || value === null ? '' : String(value);
}

export function summarizeRule(
  rule: RuleGroup,
  t: RuleTranslator,
  organizationNames: Record<string, string> = {},
  userGroupNames: Record<string, string> = {},
  positionNames: Record<string, string> = {}
): string {
  return summarizeNode(rule, t, organizationNames, userGroupNames, positionNames, true);
}
