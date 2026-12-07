import { describe, expect, it } from 'vitest';

import type { ApplicationDto } from '@brainid/api-client';

import {
  buildApplicationPayload,
  type ApplicationFormState
} from '../src/modules/authentication/applications/application-payload';

const editing: ApplicationDto = {
  id: 'app-1',
  appName: 'Old name',
  loginUrl: 'https://app.example.com',
  category: 'office',
  protocol: 'OAuth_v2.0',
  vendor: 'Example',
  vendorUrl: 'https://example.com',
  description: 'Existing description',
  status: 1,
  sortIndex: 42,
  logoutType: 2,
  isExtendAttr: 1,
  isSignature: 0,
  isAdapter: 1,
  visible: 0
};

function formOf(application: ApplicationDto): ApplicationFormState {
  return {
    id: application.id,
    appName: application.appName,
    loginUrl: application.loginUrl ?? '',
    category: application.category ?? '',
    protocol: application.protocol,
    vendor: application.vendor ?? '',
    vendorUrl: application.vendorUrl ?? '',
    description: application.description ?? '',
    status: String(application.status ?? 0)
  };
}

describe('buildApplicationPayload', () => {
  it('keeps server-managed fields when only the name is edited', () => {
    const form = { ...formOf(editing), appName: 'New name' };

    const payload = buildApplicationPayload({
      form,
      editing,
      createTemplate: null
    });

    expect(payload).toMatchObject({
      id: 'app-1',
      appName: 'New name',
      sortIndex: 42,
      logoutType: 2,
      isExtendAttr: 1,
      isSignature: 0,
      isAdapter: 1,
      visible: 0
    });
  });

  it('does not pick update fields from the create template', () => {
    const form = formOf(editing);

    const payload = buildApplicationPayload({
      form,
      editing,
      createTemplate: {
        id: 'template-1',
        appName: '',
        protocol: 'Basic',
        sortIndex: 9,
        logoutType: 9,
        isExtendAttr: 9,
        isSignature: 9,
        isAdapter: 9,
        visible: 9
      }
    });

    expect(payload.sortIndex).toBe(42);
    expect(payload.logoutType).toBe(2);
    expect(payload.isExtendAttr).toBe(1);
    expect(payload.isSignature).toBe(0);
    expect(payload.isAdapter).toBe(1);
    expect(payload.visible).toBe(0);
  });

  it('keeps the template defaults on the create path', () => {
    const form: ApplicationFormState = {
      appName: '  New application  ',
      loginUrl: ' https://new.example.com ',
      category: '',
      protocol: 'Basic',
      vendor: '',
      vendorUrl: '',
      description: '',
      status: '1'
    };

    const payload = buildApplicationPayload({
      form,
      editing: null,
      createTemplate: {
        id: 'template-2',
        appName: '',
        protocol: 'Basic',
        secret: 'generated-secret',
        sortIndex: 3,
        visible: 1
      }
    });

    expect(payload).toMatchObject({
      id: 'template-2',
      appName: 'New application',
      loginUrl: 'https://new.example.com',
      protocol: 'Basic',
      secret: 'generated-secret',
      sortIndex: 3,
      visible: 1
    });
  });
});
