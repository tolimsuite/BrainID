import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, render, screen } from '@testing-library/react';
import type { ReactNode } from 'react';
import { afterEach, describe, expect, it } from 'vitest';

import RuleSummary from '../src/modules/account/user-group-rule/components/rule-summary';
import {
  areRulesEqual,
  changeConditionField,
  changeConditionOperator,
  collectOrganizationIds,
  collectPositionIds,
  collectUserGroupIds,
  countRuleConditions,
  createCondition,
  fieldType,
  operatorsForField,
  summarizeRule,
  toRule,
  valueKind
} from '../src/modules/account/user-group-rule';
import type { RuleGroup, RuleTranslator } from '../src/modules/account/user-group-rule';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

function createTestI18n(locale: 'zh-CN' | 'en-US' = 'zh-CN') {
  return createI18n({
    defaultLocale: locale,
    fallbackLocale: locale === 'zh-CN' ? 'en-US' : 'zh-CN',
    messages: { 'zh-CN': zhCN, 'en-US': enUS }
  });
}

function translator(locale: 'zh-CN' | 'en-US' = 'zh-CN'): RuleTranslator {
  const i18n = createTestI18n(locale);
  return (key, params) => i18n.t(key, params);
}

function renderWithProviders(node: ReactNode) {
  return render(<I18nProvider i18n={createTestI18n()}>{node}</I18nProvider>);
}

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
});

describe('summarizeRule', () => {
  it('builds a natural language summary for status, organization and date conditions', () => {
    const rule: RuleGroup = {
      match: 'all',
      conditions: [
        { field: 'status', operator: 'in', value: ['enabled'] },
        { field: 'organization', operator: 'in_subtree', value: ['org-1'] },
        { field: 'lastAuthTime', operator: 'within_days', value: 30 }
      ]
    };

    expect(summarizeRule(rule, translator(), { 'org-1': '市场部' })).toBe(
      '账号状态 是 启用 且 属于 市场部（含子部门） 且 最近登录时间 在最近 30 天内'
    );
  });

  it('summarizes nested any groups and boolean values', () => {
    const rule: RuleGroup = {
      match: 'all',
      conditions: [
        { field: 'username', operator: 'eq', value: 'alice' },
        {
          match: 'any',
          conditions: [
            { field: 'emailVerified', operator: 'eq', value: true },
            { field: 'lastAuthTime', operator: 'is_empty' }
          ]
        }
      ]
    };

    expect(summarizeRule(rule, translator())).toBe(
      '用户名 等于 alice 且 （邮箱已验证 为 是 或 最近登录时间 为空）'
    );
  });

  it('formats multiple status values and negated operators', () => {
    const rule: RuleGroup = {
      match: 'all',
      conditions: [
        { field: 'status', operator: 'not_in', value: ['disabled', 'locked'] },
        { field: 'emailVerified', operator: 'eq', value: false }
      ]
    };

    expect(summarizeRule(rule, translator())).toBe('账号状态 不是 禁用、锁定 且 邮箱已验证 为 否');
  });

  it('renders an English summary', () => {
    const rule: RuleGroup = {
      match: 'all',
      conditions: [
        { field: 'status', operator: 'in', value: ['enabled'] },
        { field: 'organization', operator: 'in_subtree', value: ['org-1'] },
        { field: 'lastAuthTime', operator: 'within_days', value: 30 }
      ]
    };

    expect(summarizeRule(rule, translator('en-US'), { 'org-1': 'Marketing' })).toBe(
      'Account Status is Enabled and belongs to Marketing (including subdepartments) and Last Sign-in is within the last 30 days'
    );
  });

  it('summarizes not_in_subtree as including subdepartments', () => {
    const rule: RuleGroup = {
      match: 'all',
      conditions: [{ field: 'organization', operator: 'not_in_subtree', value: ['org-1'] }]
    };

    expect(summarizeRule(rule, translator(), { 'org-1': '市场部' })).toBe(
      '不属于 市场部（含子部门）'
    );
    expect(summarizeRule(rule, translator('en-US'), { 'org-1': 'Marketing' })).toBe(
      'does not belong to Marketing (including subdepartments)'
    );
  });
});

describe('rule helpers', () => {
  it('resets the operator and value when the field changes', () => {
    const condition = createCondition('status');
    expect(condition).toEqual({ field: 'status', operator: 'in', value: ['enabled'] });
    expect(changeConditionField(condition, 'email')).toEqual({
      field: 'email',
      operator: 'eq',
      value: ''
    });
    expect(changeConditionField(condition, 'authTotal')).toEqual({
      field: 'authTotal',
      operator: 'eq',
      value: undefined
    });
  });

  it('resets the value to the new operator input kind', () => {
    expect(
      changeConditionOperator({ field: 'email', operator: 'eq', value: 'alice' }, 'is_empty')
    ).toEqual({ field: 'email', operator: 'is_empty', value: undefined });
    expect(changeConditionOperator(createCondition('status'), 'not_in')).toEqual({
      field: 'status',
      operator: 'not_in',
      value: ['enabled']
    });
    expect(changeConditionOperator({ field: 'organization', operator: 'in', value: [] }, 'in_subtree')).toEqual({
      field: 'organization',
      operator: 'in_subtree',
      value: []
    });
  });

  it('counts nested conditions and collects organization ids', () => {
    const rule: RuleGroup = {
      match: 'all',
      conditions: [
        { field: 'email', operator: 'contains', value: '@example.com' },
        {
          match: 'any',
          conditions: [
            { field: 'organization', operator: 'in', value: ['org-1', 'org-2'] },
            { field: 'organization', operator: 'not_in', value: ['org-2', 'org-3'] },
            { field: 'status', operator: 'in', value: ['enabled'] }
          ]
        }
      ]
    };

    expect(countRuleConditions(rule)).toBe(4);
    expect(collectOrganizationIds(rule)).toEqual(['org-1', 'org-2', 'org-3']);
  });

  it('falls back to a default rule when the stored rule is missing', () => {
    expect(toRule(null)).toEqual({
      match: 'all',
      conditions: [{ field: 'status', operator: 'in', value: ['enabled'] }]
    });
  });

  it('compares rules regardless of object key order', () => {
    const left: RuleGroup = {
      match: 'all',
      conditions: [{ field: 'username', operator: 'eq', value: 'alice' }]
    };
    const right = {
      conditions: [{ value: 'alice', operator: 'eq', field: 'username' }],
      match: 'all'
    } as unknown as RuleGroup;

    expect(areRulesEqual(left, right)).toBe(true);
    expect(
      areRulesEqual(left, {
        match: 'all',
        conditions: [{ field: 'username', operator: 'eq', value: 'bob' }]
      })
    ).toBe(false);
  });

  it('provides identityBound as a boolean eq field', () => {
    expect(fieldType('identityBound')).toBe('boolean');
    expect(operatorsForField('identityBound')).toEqual(['eq']);
    expect(valueKind('identityBound', 'eq')).toBe('boolean');
    expect(
      summarizeRule(
        {
          match: 'all',
          conditions: [{ field: 'identityBound', operator: 'eq', value: true }]
        },
        translator()
      )
    ).toBe('是否已绑定第三方身份 为 是');
  });

  it('supports userGroup conditions and summarizes resolved group names', () => {
    const rule: RuleGroup = {
      match: 'all',
      conditions: [
        { field: 'userGroup', operator: 'in', value: ['group-1', 'group-2'] },
        { field: 'userGroup', operator: 'not_in', value: ['group-3'] }
      ]
    };
    expect(fieldType('userGroup')).toBe('userGroup');
    expect(operatorsForField('userGroup')).toEqual(['in', 'not_in']);
    expect(valueKind('userGroup', 'in')).toBe('userGroup');
    expect(createCondition('userGroup')).toEqual({
      field: 'userGroup',
      operator: 'in',
      value: []
    });
    expect(collectUserGroupIds(rule)).toEqual(['group-1', 'group-2', 'group-3']);
    expect(
      summarizeRule(rule, translator(), {}, {
        'group-1': '研发组',
        'group-2': '测试组',
        'group-3': '外部组'
      })
    ).toBe('属于用户组 研发组、测试组 且 不属于用户组 外部组');
  });

  it('supports position conditions with array ids and resolved summary names', () => {
    const rule: RuleGroup = {
      match: 'all',
      conditions: [
        { field: 'position', operator: 'in', value: ['position-1', 'position-2'] },
        { field: 'position', operator: 'not_in', value: ['position-3'] }
      ]
    };

    expect(fieldType('position')).toBe('position');
    expect(operatorsForField('position')).toEqual(['in', 'not_in']);
    expect(valueKind('position', 'in')).toBe('position');
    expect(createCondition('position')).toEqual({
      field: 'position',
      operator: 'in',
      value: []
    });
    expect(changeConditionField(createCondition('status'), 'position')).toEqual({
      field: 'position',
      operator: 'in',
      value: []
    });
    expect(changeConditionOperator(createCondition('position'), 'not_in')).toEqual({
      field: 'position',
      operator: 'not_in',
      value: []
    });
    expect(collectPositionIds(rule)).toEqual(['position-1', 'position-2', 'position-3']);
    expect(
      summarizeRule(rule, translator(), {}, {}, {
        'position-1': '研发工程师',
        'position-2': '产品经理',
        'position-3': '外部顾问'
      })
    ).toBe('属于岗位 研发工程师、产品经理 且 不属于岗位 外部顾问');
    expect(
      summarizeRule(rule, translator('en-US'), {}, {}, {
        'position-1': 'Software Engineer',
        'position-2': 'Product Manager',
        'position-3': 'External Consultant'
      })
    ).toBe(
      'belongs to position Software Engineer, Product Manager and does not belong to position External Consultant'
    );
  });

  it('supports customField with a key that survives operator changes', () => {
    expect(fieldType('customField')).toBe('text');
    expect(operatorsForField('customField')).toContain('contains');
    expect(createCondition('customField')).toEqual({
      field: 'customField',
      operator: 'eq',
      value: '',
      key: ''
    });

    const condition = {
      field: 'customField',
      operator: 'eq',
      value: 'abc',
      key: 'department.code'
    };
    expect(changeConditionOperator(condition, 'contains')).toEqual({
      field: 'customField',
      operator: 'contains',
      value: '',
      key: 'department.code'
    });
    expect(summarizeRule({ match: 'all', conditions: [condition] }, translator())).toBe(
      '自定义字段 department.code 等于 abc'
    );
  });
});

describe('RuleSummary', () => {
  it('renders the localized rule summary', async () => {
    const rule: RuleGroup = {
      match: 'all',
      conditions: [{ field: 'username', operator: 'contains', value: 'ali' }]
    };
    renderWithProviders(<RuleSummary rule={rule} />);
    expect(await screen.findByText('用户名 包含 ali')).toBeDefined();
  });
});
