import { createI18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { App } from 'antd';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import CustomFieldPage from '../src/modules/account/custom-field';
import enUS from '../src/locales/en-US/en-US';
import zhCN from '../src/locales/zh-CN/zh-CN';

const mocks = vi.hoisted(() => ({
  mgtCustomFieldGetCustomFieldList: vi.fn(),
  mgtCustomFieldGetCustomField: vi.fn(),
  mgtCustomFieldCreateCustomField: vi.fn(),
  mgtCustomFieldUpdateCustomField: vi.fn(),
  mgtCustomFieldDeleteCustomField: vi.fn(),
  mgtCustomFieldEnableCustomField: vi.fn(),
  mgtCustomFieldDisableCustomField: vi.fn()
}));

vi.mock('@brainid/api-client', () => ({
  apiClient: {
    customField: {
      mgtCustomFieldGetCustomFieldList: mocks.mgtCustomFieldGetCustomFieldList,
      mgtCustomFieldGetCustomField: mocks.mgtCustomFieldGetCustomField,
      mgtCustomFieldCreateCustomField: mocks.mgtCustomFieldCreateCustomField,
      mgtCustomFieldUpdateCustomField: mocks.mgtCustomFieldUpdateCustomField,
      mgtCustomFieldDeleteCustomField: mocks.mgtCustomFieldDeleteCustomField,
      mgtCustomFieldEnableCustomField: mocks.mgtCustomFieldEnableCustomField,
      mgtCustomFieldDisableCustomField: mocks.mgtCustomFieldDisableCustomField
    }
  }
}));

const records = [
  {
    id: 'field-1',
    scope: 'USER',
    key: 'employee_no',
    label: '工号',
    fieldType: 'TEXT',
    required: true,
    options: [],
    enabled: true,
    sort: 100,
    remark: '员工工号',
    createTime: '2026-12-30 10:00:00'
  },
  {
    id: 'field-2',
    scope: 'ORGANIZATION',
    key: 'grade',
    label: '等级',
    fieldType: 'SELECT',
    required: false,
    options: ['A', 'B'],
    enabled: false,
    sort: 200,
    remark: '组织等级',
    createTime: '2026-12-30 11:00:00'
  }
];

function createTestI18n() {
  return createI18n({
    defaultLocale: 'zh-CN',
    fallbackLocale: 'en-US',
    messages: { 'zh-CN': zhCN, 'en-US': enUS }
  });
}

function renderPage() {
  return render(
    <I18nProvider i18n={createTestI18n()}>
      <App>
        <CustomFieldPage />
      </App>
    </I18nProvider>
  );
}

async function selectOption(combobox: HTMLElement, label: string): Promise<void> {
  fireEvent.mouseDown(combobox);
  fireEvent.focus(combobox);
  const option = await waitFor(() => {
    const found = Array.from(document.querySelectorAll('.ant-select-item-option')).find(
      (element) => element.textContent?.trim() === label
    );
    if (!found) {
      throw new Error(`option ${label} not found`);
    }
    return found;
  });
  fireEvent.click(option);
}

beforeEach(() => {
  mocks.mgtCustomFieldGetCustomFieldList.mockResolvedValue({
    data: {
      success: true,
      result: { list: records, pagination: { total: records.length } }
    }
  });
  mocks.mgtCustomFieldCreateCustomField.mockResolvedValue({
    data: { success: true, result: records[0] }
  });
  mocks.mgtCustomFieldUpdateCustomField.mockResolvedValue({
    data: { success: true, result: records[0] }
  });
  mocks.mgtCustomFieldDeleteCustomField.mockResolvedValue({
    data: { success: true, result: true }
  });
  mocks.mgtCustomFieldEnableCustomField.mockResolvedValue({
    data: { success: true, result: true }
  });
  mocks.mgtCustomFieldDisableCustomField.mockResolvedValue({
    data: { success: true, result: true }
  });
});

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
  vi.clearAllMocks();
});

describe('CustomFieldPage', () => {
  it('renders custom field definitions with scope, type, options and status', async () => {
    renderPage();

    expect(await screen.findByText('工号')).toBeDefined();
    expect(screen.getByText('员工工号')).toBeDefined();
    expect(screen.getByText('等级')).toBeDefined();
    expect(screen.getByText('A')).toBeDefined();
    expect(screen.getByText('B')).toBeDefined();
    expect(screen.getByText('下拉选择')).toBeDefined();
    expect(screen.getAllByText('启用').length).toBeGreaterThan(0);
    expect(screen.getAllByText('停用').length).toBeGreaterThan(0);
    await waitFor(() => {
      expect(mocks.mgtCustomFieldGetCustomFieldList).toHaveBeenCalledWith(
        expect.objectContaining({ current: 1, pageSize: 10 })
      );
    });
  });

  it('validates unique non-empty select options before creating a field', async () => {
    renderPage();
    await screen.findByText('工号');

    fireEvent.click(screen.getByRole('button', { name: /新建扩展字段/ }));
    const dialog = await screen.findByRole('dialog');

    fireEvent.change(within(dialog).getByPlaceholderText('请输入标识'), {
      target: { value: 'grade' }
    });
    fireEvent.change(within(dialog).getByPlaceholderText('请输入名称'), {
      target: { value: '等级' }
    });
    await selectOption(within(dialog).getByLabelText('类型'), '下拉选择');

    const optionInputs = await within(dialog).findAllByPlaceholderText('请输入选项值');
    expect(optionInputs.length).toBeGreaterThan(0);
    fireEvent.click(within(dialog).getByRole('button', { name: /保\s*存/ }));

    expect(await screen.findByText('选项值不能为空')).toBeDefined();
    expect(mocks.mgtCustomFieldCreateCustomField).not.toHaveBeenCalled();

    fireEvent.change(within(dialog).getAllByPlaceholderText('请输入选项值')[0], {
      target: { value: 'A' }
    });
    fireEvent.click(within(dialog).getByRole('button', { name: /添加选项/ }));
    const inputs = within(dialog).getAllByPlaceholderText('请输入选项值');
    fireEvent.change(inputs[inputs.length - 1], { target: { value: 'A' } });
    fireEvent.click(within(dialog).getByRole('button', { name: /保\s*存/ }));

    expect(await screen.findByText('选项值不能重复')).toBeDefined();
    expect(mocks.mgtCustomFieldCreateCustomField).not.toHaveBeenCalled();

    fireEvent.change(within(dialog).getAllByPlaceholderText('请输入选项值')[1], {
      target: { value: 'B' }
    });
    fireEvent.click(within(dialog).getByRole('button', { name: /保\s*存/ }));

    await waitFor(() => {
      expect(mocks.mgtCustomFieldCreateCustomField).toHaveBeenCalledWith({
        customFieldCreateParam: {
          scope: 'USER',
          key: 'grade',
          label: '等级',
          fieldType: 'SELECT',
          required: false,
          options: ['A', 'B'],
          enabled: true,
          sort: 100,
          remark: undefined
        }
      });
    });
  });

  it('edits a field with scope and key locked and submits the update', async () => {
    renderPage();
    const row = (await screen.findByText('工号')).closest('tr');
    expect(row).not.toBeNull();
    fireEvent.click(within(row as HTMLElement).getByText('编辑'));

    const dialog = await screen.findByRole('dialog');
    const keyInput = within(dialog).getByDisplayValue('employee_no') as HTMLInputElement;
    expect(keyInput.disabled).toBe(true);
    const scopeSelect = within(dialog).getByLabelText('作用范围') as HTMLInputElement;
    expect(scopeSelect.disabled).toBe(true);

    fireEvent.change(within(dialog).getByDisplayValue('工号'), {
      target: { value: '员工编号' }
    });
    fireEvent.click(within(dialog).getByRole('button', { name: /保\s*存/ }));

    await waitFor(() => {
      expect(mocks.mgtCustomFieldUpdateCustomField).toHaveBeenCalledWith({
        customFieldUpdateParam: {
          id: 'field-1',
          label: '员工编号',
          fieldType: 'TEXT',
          required: true,
          options: [],
          enabled: true,
          sort: 100,
          remark: '员工工号'
        }
      });
    });
  });

  it('toggles enabled status and deletes a field after confirmation', async () => {
    renderPage();
    const row = (await screen.findByText('工号')).closest('tr');
    expect(row).not.toBeNull();

    fireEvent.click(within(row as HTMLElement).getByText('停用'));
    await waitFor(() => {
      expect(mocks.mgtCustomFieldDisableCustomField).toHaveBeenCalledWith({ id: 'field-1' });
    });

    fireEvent.click(within(row as HTMLElement).getByText('删除'));
    fireEvent.click(await screen.findByRole('button', { name: /确\s*认/ }));
    await waitFor(() => {
      expect(mocks.mgtCustomFieldDeleteCustomField).toHaveBeenCalledWith({ id: 'field-1' });
    });
  });
});
