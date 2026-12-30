import { DeleteOutlined, PlusOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { OrgTreeSelect, PositionSelect } from '@brainid/site-ui';
import { Button, DatePicker, Flex, Input, InputNumber, Radio, Select, Typography } from 'antd';
import dayjs from 'dayjs';
import type { Dayjs } from 'dayjs';
import type { ReactElement } from 'react';

import {
  RULE_FIELD_KEYS,
  RULE_MAX_CONDITIONS,
  RULE_MAX_GROUP_DEPTH,
  STATUS_VALUES,
  changeConditionField,
  changeConditionOperator,
  countRuleConditions,
  createCondition,
  createRule,
  createSubGroup,
  isRuleGroup,
  operatorLabelKey,
  operatorsForField,
  valueKind
} from '../../rule';
import type { RuleCondition, RuleGroup, RuleNode } from '../../rule';
import {
  fetchRuleOrganizationChildren,
  fetchRuleOrganizationRoot,
  fetchRulePositionOptions
} from '../../service';
import type { RuleUserGroupOption } from '../../service';
import useStyles from './style';
import { useUserGroupOptions } from './use-user-group-options';

export interface RuleEditorProps {
  value?: RuleGroup;
  onChange?: (value: RuleGroup) => void;
}

interface RuleGroupEditorProps {
  group: RuleGroup;
  onChange: (value: RuleGroup) => void;
  depth: number;
  totalConditions: number;
  userGroupOptions: RuleUserGroupOption[];
  onRemove?: () => void;
}

function replaceCondition(conditions: RuleNode[], index: number, next: RuleNode): RuleNode[] {
  return conditions.map((condition, current) => (current === index ? next : condition));
}

function ConditionValueEditor({
  condition,
  onChange,
  userGroupOptions
}: {
  condition: RuleCondition;
  onChange: (value: RuleCondition) => void;
  userGroupOptions: RuleUserGroupOption[];
}): ReactElement | null {
  const t = useTranslation();
  const { styles } = useStyles();
  const kind = valueKind(condition.field, condition.operator);
  const updateValue = (value: unknown): void => {
    onChange({ ...condition, value });
  };

  if (kind === 'none') {
    return (
      <Typography.Text type="secondary">
        {t('pages.account.user_group_rule.editor.value.none')}
      </Typography.Text>
    );
  }
  if (kind === 'text') {
    return (
      <Input
        className={styles.valueControl}
        value={typeof condition.value === 'string' ? condition.value : ''}
        onChange={(event) => updateValue(event.target.value)}
        placeholder={t('pages.account.user_group_rule.editor.value.placeholder')}
      />
    );
  }
  if (kind === 'number' || kind === 'days') {
    return (
      <InputNumber
        className={styles.valueControl}
        min={kind === 'days' ? 0 : undefined}
        precision={kind === 'days' ? 0 : undefined}
        value={typeof condition.value === 'number' ? condition.value : undefined}
        onChange={(value) => updateValue(value ?? undefined)}
        placeholder={
          kind === 'days'
            ? t('pages.account.user_group_rule.editor.value.days.placeholder')
            : t('pages.account.user_group_rule.editor.value.placeholder')
        }
      />
    );
  }
  if (kind === 'status') {
    const selected = Array.isArray(condition.value) ? condition.value.map(String) : [];
    return (
      <Select
        className={styles.valueControl}
        mode="multiple"
        value={selected}
        options={STATUS_VALUES.map((status) => ({
          value: status,
          label: t(`pages.account.user_group_rule.status.${status}`)
        }))}
        onChange={(values: string[]) => updateValue(values)}
        placeholder={t('pages.account.user_group_rule.editor.value.status.placeholder')}
      />
    );
  }
  if (kind === 'boolean') {
    return (
      <Select
        className={styles.valueControl}
        value={condition.value === true ? 'true' : condition.value === false ? 'false' : undefined}
        options={[
          { value: 'true', label: t('pages.account.user_group_rule.editor.boolean.true') },
          { value: 'false', label: t('pages.account.user_group_rule.editor.boolean.false') }
        ]}
        onChange={(value: string) => updateValue(value === 'true')}
        placeholder={t('pages.account.user_group_rule.editor.value.boolean.placeholder')}
      />
    );
  }
  if (kind === 'date' || kind === 'datetime') {
    const value = condition.value ? dayjs(String(condition.value)) : null;
    return (
      <DatePicker
        className={styles.valueControl}
        showTime={kind === 'datetime'}
        value={value}
        onChange={(date: Dayjs | null) =>
          updateValue(
            date ? (kind === 'datetime' ? date.toISOString() : date.format('YYYY-MM-DD')) : undefined
          )
        }
      />
    );
  }
  if (kind === 'userGroup') {
    const selected = Array.isArray(condition.value) ? condition.value.map(String) : [];
    return (
      <Select
        className={styles.valueControl}
        mode="multiple"
        value={selected}
        options={userGroupOptions.map((group) => ({ value: group.id, label: group.name }))}
        onChange={(values: string[]) => updateValue(values)}
        placeholder={t('pages.account.user_group_rule.editor.value.user_group.placeholder')}
      />
    );
  }
  if (kind === 'position') {
    const selected = Array.isArray(condition.value) ? condition.value.map(String) : [];
    return (
      <PositionSelect
        className={styles.valueControl}
        mode="multiple"
        value={selected}
        fetchPositions={fetchRulePositionOptions}
        onChange={(values) => updateValue(Array.isArray(values) ? values : [])}
        placeholder={t('pages.account.user_group_rule.editor.value.position.placeholder')}
      />
    );
  }
  if (kind !== 'organization') {
    return null;
  }
  const selected = Array.isArray(condition.value) ? condition.value.map(String) : [];
  return (
    <OrgTreeSelect
      className={styles.valueControl}
      value={selected}
      fetchRoot={fetchRuleOrganizationRoot}
      fetchChildren={fetchRuleOrganizationChildren}
      checkable
      treeCheckStrictly={false}
      onChange={(value: unknown) => updateValue(Array.isArray(value) ? value : [])}
      placeholder={t('pages.account.user_group_rule.editor.value.organization.placeholder')}
    />
  );
}

function ConditionRow({
  condition,
  onChange,
  onRemove,
  userGroupOptions
}: {
  condition: RuleCondition;
  onChange: (value: RuleCondition) => void;
  onRemove?: () => void;
  userGroupOptions: RuleUserGroupOption[];
}): ReactElement {
  const t = useTranslation();
  const { styles } = useStyles();
  return (
    <div className={styles.row}>
      <Select
        className={styles.fieldSelect}
        value={condition.field}
        options={RULE_FIELD_KEYS.map((field) => ({
          value: field,
          label: t(`pages.account.user_group_rule.field.${field}`)
        }))}
        onChange={(field: string) => onChange(changeConditionField(condition, field))}
        placeholder={t('pages.account.user_group_rule.editor.field.placeholder')}
      />
      <Select
        className={styles.operatorSelect}
        value={condition.operator}
        options={operatorsForField(condition.field).map((operator) => ({
          value: operator,
          label: t(operatorLabelKey(condition.field, operator))
        }))}
        onChange={(operator: string) => onChange(changeConditionOperator(condition, operator))}
        placeholder={t('pages.account.user_group_rule.editor.operator.placeholder')}
      />
      {condition.field === 'customField' && (
        <Input
          className={styles.keyInput}
          value={condition.key ?? ''}
          maxLength={200}
          onChange={(event) => onChange({ ...condition, key: event.target.value })}
          placeholder={t('pages.account.user_group_rule.editor.key.placeholder')}
        />
      )}
      <ConditionValueEditor
        condition={condition}
        onChange={onChange}
        userGroupOptions={userGroupOptions}
      />
      {onRemove && (
        <Button
          type="text"
          danger
          icon={<DeleteOutlined />}
          aria-label={t('pages.account.user_group_rule.editor.remove_condition')}
          onClick={onRemove}
        />
      )}
    </div>
  );
}

function RuleGroupEditor({
  group,
  onChange,
  depth,
  totalConditions,
  userGroupOptions,
  onRemove
}: RuleGroupEditorProps): ReactElement {
  const t = useTranslation();
  const { styles } = useStyles();
  const atLimit = totalConditions >= RULE_MAX_CONDITIONS;
  const canAddGroup = depth + 1 < RULE_MAX_GROUP_DEPTH;
  const canRemoveChild = group.conditions.length > 1;

  const addNode = (node: RuleNode): void => {
    onChange({ ...group, conditions: [...group.conditions, node] });
  };

  return (
    <div className={`${styles.group} ${depth > 0 ? styles.nested : ''}`}>
      <div className={styles.header}>
        <Flex align="center" gap={8} wrap="wrap">
          <Typography.Text type="secondary">
            {t('pages.account.user_group_rule.editor.match')}
          </Typography.Text>
          <Radio.Group
            size="small"
            optionType="button"
            buttonStyle="solid"
            value={group.match}
            options={[
              { value: 'all', label: t('pages.account.user_group_rule.editor.match.all') },
              { value: 'any', label: t('pages.account.user_group_rule.editor.match.any') }
            ]}
            onChange={(event) => onChange({ ...group, match: event.target.value as RuleGroup['match'] })}
          />
        </Flex>
        <Flex gap={4} wrap="wrap">
          <Button
            size="small"
            icon={<PlusOutlined />}
            disabled={atLimit}
            onClick={() => addNode(createCondition())}
          >
            {t('pages.account.user_group_rule.editor.add_condition')}
          </Button>
          {canAddGroup && (
            <Button size="small" disabled={atLimit} onClick={() => addNode(createSubGroup())}>
              {t('pages.account.user_group_rule.editor.add_group')}
            </Button>
          )}
          {onRemove && (
            <Button size="small" danger onClick={onRemove}>
              {t('pages.account.user_group_rule.editor.remove_group')}
            </Button>
          )}
        </Flex>
      </div>
      {group.conditions.map((node, index) => {
        if (isRuleGroup(node)) {
          return (
            <RuleGroupEditor
              key={index}
              group={node}
              depth={depth + 1}
              totalConditions={totalConditions}
              userGroupOptions={userGroupOptions}
              onChange={(next) =>
                onChange({ ...group, conditions: replaceCondition(group.conditions, index, next) })
              }
              onRemove={
                canRemoveChild
                  ? () =>
                      onChange({
                        ...group,
                        conditions: group.conditions.filter((_, current) => current !== index)
                      })
                  : undefined
              }
            />
          );
        }
        return (
          <ConditionRow
            key={index}
            condition={node}
            userGroupOptions={userGroupOptions}
            onChange={(next) =>
              onChange({ ...group, conditions: replaceCondition(group.conditions, index, next) })
            }
            onRemove={
              canRemoveChild
                ? () =>
                    onChange({
                      ...group,
                      conditions: group.conditions.filter((_, current) => current !== index)
                    })
                : undefined
            }
          />
        );
      })}
    </div>
  );
}

export const RuleEditor = ({ value, onChange }: RuleEditorProps): ReactElement => {
  const group = value ?? createRule();
  const userGroupOptions = useUserGroupOptions();
  return (
    <RuleGroupEditor
      group={group}
      onChange={(next) => {
        onChange?.(next);
      }}
      depth={0}
      totalConditions={countRuleConditions(group)}
      userGroupOptions={userGroupOptions}
    />
  );
};

export default RuleEditor;
