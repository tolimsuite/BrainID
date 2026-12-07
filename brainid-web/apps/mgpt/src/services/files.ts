import { authClient } from '../utils/client';
import { API_PREFIX, unwrapPayload } from './http';

export async function uploadFile(file: File): Promise<string> {
  const form = new FormData();
  form.append('uploadFile', file);
  const response = await authClient.http.post<unknown>(`${API_PREFIX}/file/upload`, form);
  return unwrapPayload<string>(response.data);
}
