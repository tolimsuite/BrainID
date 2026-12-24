import axios, { type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios';
import { describe, expect, it } from 'vitest';

import { StorageFilesApi, StorageFilesApiAxiosParamCreator } from '../src/api/storage-files-api';

describe('StorageFilesApi upload', () => {
  it('sends the file as a multipart form field instead of a query parameter', async () => {
    const file = new File(['image-bytes'], 'logo.png', { type: 'image/png' });
    const { url, options } = await StorageFilesApiAxiosParamCreator().communalStorageFileUploadFile(file);
    expect(url).toBe('/apis/brainid.tolim.cn/v1/storage/upload');
    expect(url).not.toContain('?');
    expect(options.method).toBe('POST');
    expect(options.data).toBeInstanceOf(FormData);
    const uploaded = (options.data as FormData).get('file');
    expect(uploaded).toBeInstanceOf(File);
    expect((uploaded as File).name).toBe('logo.png');
    expect((uploaded as File).type).toBe('image/png');
    const headers = options.headers as Record<string, string>;
    expect(headers['Content-Type']).toBeUndefined();
  });

  it('delivers the FormData through the axios client without corrupting the file', async () => {
    const file = new File(['image-bytes'], 'logo.png', { type: 'image/png' });
    const requests: InternalAxiosRequestConfig[] = [];
    const adapter: AxiosAdapter = async (config) => {
      requests.push(config);
      return { data: null, status: 200, statusText: 'OK', headers: {}, config };
    };
    const instance = axios.create({ adapter });
    const api = new StorageFilesApi(undefined, '', instance);
    await api.communalStorageFileUploadFile({ file });
    expect(requests).toHaveLength(1);
    expect(requests[0]!.url).toBe('/apis/brainid.tolim.cn/v1/storage/upload');
    expect(requests[0]!.data).toBeInstanceOf(FormData);
    const uploaded = (requests[0]!.data as FormData).get('file');
    expect((uploaded as File).name).toBe('logo.png');
    expect(String(requests[0]!.headers.get('Content-Type') ?? '')).not.toContain('boundary=');
  });
});
