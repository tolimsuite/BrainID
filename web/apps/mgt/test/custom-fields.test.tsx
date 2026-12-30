import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { App, Button, Form } from 'antd';
import dayjs from 'dayjs';
import { afterEach, describe, expect, it, vi } from 'vitest';

import {
  CustomFieldFormItems,
  CustomFieldsView,
  customFieldsToFormValues,
  normalizeCustomFieldsForSubmit,
  normalizeCustomFieldsForUpdate
} from '../src/components/custom-fields';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

vi.mock('@brainid/api-client', () => ({
  apiClient: {
    customField: {
      mgtCustomFieldGetCustomFieldList: vi.fn()
    }
  }
}));

const definitions = [
  {
    id: 'name',
    scope: 'USER' as const,
    key: 'employee_no',
    label: '工号',
    fieldType: 'TEXT' as const,
    required: true,
    options: [],
    enabled: true,
    sort: 100
  },
  {
    id: 'level',
    scope: 'USER' as const,
    key: 'level',
    label: '级别',
    fieldType: 'NUMBER' as const,
    required: false,
    options: [],
    enabled: true,
    sort: 110
  },
  {
    id: 'hired',
    scope: 'USER' as const,
    key: 'hired_on',
    label: '入职日期',
    fieldType: 'DATE' as const,
    required: false,
    options: [],
    enabled: true,
    sort: 120
  },
  {
    id: 'active',
    scope: 'USER' as const,
    key: 'active',
    label: '在职',
    fieldType: 'BOOLEAN' as const,
    required: true,
    options: [],
    enabled: true,
    sort: 130
  },
  {
    id: 'grade',
    scope: 'USER' as const,
    key: 'grade',
    label: '等级',
    fieldType: 'SELECT' as const,
    required: true,
    options: ['A', 'B'],
    enabled: true,
    sort: 140
  },
  {
    id: 'org-region',
    scope: 'ORGANIZATION' as const,
    key: 'region',
    label: '区域',
    fieldType: 'TEXT' as const,
    required: false,
    options: [],
    enabled: true,
    sort: 150
  },
  {
    id: 'disabled',
    scope: 'USER' as const,
    key: 'legacy',
    label: '旧字段',
    fieldType: 'TEXT' as const,
    required: false,
    options: [],
    enabled: false,
    sort: 160
  }
];

function createTestI18n() {
  return createI18n({
    defaultLocale: 'zh-CN',
    fallbackLocale: 'en-US',
    messages: { 'zh-CN': zhCN, 'en-US': enUS }
  });
}

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
});

describe('custom field value helpers', () => {
  it('normalizes dates, numbers, booleans and drops empty and unknown keys', () => {
    const result = normalizeCustomFieldsForSubmit(
      {
        employee_no: ' E-001 ',
        level: '3',
        hired_on: dayjs('2026-12-30'),
        active: true,
        grade: 'A',
        legacy: 'old',
        unknown: 'value',
        empty: ''
      },
      definitions
    );

    expect(result).toEqual({
      employee_no: ' E-001 ',
      level: 3,
      hired_on: '2026-12-30',
      active: true,
      grade: 'A'
    });
  });

  it('keeps zero and false values and drops null and undefined', () => {
    const result = normalizeCustomFieldsForSubmit(
      {
        level: 0,
        active: false,
        employee_no: null,
        grade: undefined
      },
      definitions
    );

    expect(result).toEqual({ level: 0, active: false });
  });

  it('marks cleared optional fields for removal while preserving remaining values', () => {
    const result = normalizeCustomFieldsForUpdate(
      { employee_no: 'E-001', level: undefined },
      { employee_no: 'E-002', level: 3 },
      definitions
    );

    expect(result).toEqual({ employee_no: 'E-001', level: null });
  });

  it('maps stored date strings to dayjs and preserves typed values', () => {
    const result = customFieldsToFormValues(
      {
        employee_no: 'E-001',
        level: 3,
        hired_on: '2026-12-30',
        active: false,
        grade: 'B',
        unknown: 'value'
      },
      definitions
    );

    expect(result.employee_no).toBe('E-001');
    expect(result.level).toBe(3);
    expect(dayjs.isDayjs(result.hired_on)).toBe(true);
    expect((result.hired_on as dayjs.Dayjs).format('YYYY-MM-DD')).toBe('2026-12-30');
    expect(result.active).toBe(false);
    expect(result.grade).toBe('B');
    expect(result).not.toHaveProperty('unknown');
  });
});

describe('CustomFieldFormItems', () => {
  it('renders scoped fields and enforces required non-boolean fields', async () => {
    const onFinish = vi.fn();
    render(
      <I18nProvider i18n={createTestI18n()}>
        <App>
          <Form onFinish={onFinish}>
            <CustomFieldFormItems definitions={definitions} scope="USER" />
            <Button htmlType="submit">提交</Button>
          </Form>
        </App>
      </I18nProvider>
    );

    expect(screen.getByLabelText('工号')).toBeDefined();
    expect(screen.getByLabelText('级别')).toBeDefined();
    expect(screen.getByLabelText('入职日期')).toBeDefined();
    expect(screen.getByLabelText('在职')).toBeDefined();
    expect(screen.getByLabelText('等级')).toBeDefined();
    expect(screen.queryByLabelText('区域')).toBeNull();

    fireEvent.click(screen.getByRole('button', { name: /提\s*交/ }));

    expect(await screen.findByText('工号为必填项')).toBeDefined();
    expect(screen.getByText('等级为必填项')).toBeDefined();
    expect(onFinish).not.toHaveBeenCalled();
  });

  it('submits typed values including default false for a required boolean', async () => {
    const onFinish = vi.fn();
    render(
      <I18nProvider i18n={createTestI18n()}>
        <App>
          <Form onFinish={onFinish}>
            <CustomFieldFormItems definitions={definitions} scope="USER" />
            <Button htmlType="submit">提交</Button>
          </Form>
        </App>
      </I18nProvider>
    );

    fireEvent.change(screen.getByLabelText('工号'), { target: { value: 'E-001' } });
    fireEvent.change(screen.getByLabelText('级别'), { target: { value: '3' } });
    fireEvent.mouseDown(screen.getByLabelText('等级'));
    fireEvent.focus(screen.getByLabelText('等级'));
    const option = screen
      .getAllByText('A')
      .find((element) => element.closest('.ant-select-item-option') !== null);
    fireEvent.click(option!.closest('.ant-select-item-option') as Element);
    fireEvent.click(screen.getByRole('button', { name: /提\s*交/ }));

    await vi.waitFor(() => expect(onFinish).toHaveBeenCalled());
    const values = (onFinish.mock.calls[0]?.[0] as { customFields?: Record<string, unknown> })
      ?.customFields;
    expect(values?.employee_no).toBe('E-001');
    expect(values?.level).toBe(3);
    expect(values?.active).toBe(false);
    expect(values?.grade).toBe('A');
  });
});

describe('CustomFieldsView', () => {
  it('renders labels and values with boolean text and empty placeholders', () => {
    render(
      <I18nProvider i18n={createTestI18n()}>
        <App>
          <CustomFieldsView
            definitions={definitions}
            scope="USER"
            values={{ employee_no: 'E-001', level: 3, active: false, grade: 'A' }}
          />
        </App>
      </I18nProvider>
    );

    expect(screen.getByText('工号')).toBeDefined();
    expect(screen.getByText('E-001')).toBeDefined();
    expect(screen.getByText('否')).toBeDefined();
    expect(screen.getByText('A')).toBeDefined();
    expect(screen.getAllByText('-').length).toBe(2);
  });
});
