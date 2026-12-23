import { createI18n } from '@brainid/site-i18n';
import type { I18n } from '@brainid/site-i18n';
import { I18nProvider } from '@brainid/site-i18n/react';
import { ProForm } from '@ant-design/pro-components';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import { FormPhoneAreaCodeSelect } from '../src/components/form-phone-area-code-select';
import { siteUiLocales } from '../src/locales';

function createTestI18n(locale = 'zh-CN'): I18n {
  return createI18n({ defaultLocale: locale, fallbackLocale: 'zh-CN', messages: siteUiLocales });
}

function renderField(i18n: I18n = createTestI18n()) {
  return render(
    <I18nProvider i18n={i18n}>
      <ProForm>
        <FormPhoneAreaCodeSelect name="areaCode" />
      </ProForm>
    </I18nProvider>
  );
}

afterEach(cleanup);

describe('FormPhoneAreaCodeSelect', () => {
  it('defaults to the +86 option with the localized label', async () => {
    renderField();

    await waitFor(() => {
      expect(screen.getAllByText('+86 中国').length).toBeGreaterThan(0);
    });
  });

  it('localizes the country name for the en-US locale', async () => {
    renderField(createTestI18n('en-US'));

    await waitFor(() => {
      expect(screen.getAllByText('+86 China').length).toBeGreaterThan(0);
    });
  });

  it('renders nothing selectable beyond the +86 option', async () => {
    renderField();

    await waitFor(() => {
      expect(screen.getAllByText('+86 中国').length).toBeGreaterThan(0);
    });
    expect(screen.queryByText('+1')).toBeNull();
  });
});
