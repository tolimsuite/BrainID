import { renderHook, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { useCustomFieldDefinitions } from '../src/components/custom-fields/use-custom-field-definitions';

const listMock = vi.hoisted(() => vi.fn());

vi.mock('@brainid/api-client', () => ({
  apiClient: {
    customField: {
      mgtCustomFieldGetCustomFieldList: listMock
    }
  }
}));

beforeEach(() => {
  listMock.mockReset();
  listMock.mockResolvedValue({
    data: { success: true, result: { list: [{ id: 'f1', key: 'code' }] } }
  });
});

describe('useCustomFieldDefinitions', () => {
  it('does not fetch definitions until enabled by the caller permission', async () => {
    const { result, rerender } = renderHook(
      ({ enabled }: { enabled: boolean }) =>
        useCustomFieldDefinitions('USER', true, enabled),
      { initialProps: { enabled: false } }
    );

    expect(listMock).not.toHaveBeenCalled();
    expect(result.current.definitions).toEqual([]);
    expect(result.current.loading).toBe(false);

    rerender({ enabled: true });

    await waitFor(() => {
      expect(result.current.definitions).toEqual([{ id: 'f1', key: 'code' }]);
    });
    expect(listMock).toHaveBeenCalledTimes(1);
  });
});
