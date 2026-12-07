import type { UserTagRequest, UserTagView } from '../../../services/user-tags';

export const PAGE_SIZES = [10, 20, 50];

export const PAGE_SIZE_OPTIONS = PAGE_SIZES.map((size) => ({
  value: String(size),
  label: String(size)
}));

export const STATUS_ACTIVE = 1;
export const STATUS_DISABLED = 0;
export const COLOR_PATTERN = /^#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{6})$/;

export type TagForm = {
  id?: string;
  name: string;
  color: string;
  status: string;
};

export type TagFormChange = <K extends keyof TagForm>(key: K, value: TagForm[K]) => void;

export function emptyTagForm(): TagForm {
  return {
    name: '',
    color: '',
    status: String(STATUS_ACTIVE)
  };
}

export function toTagForm(tag: UserTagView): TagForm {
  return {
    id: tag.id,
    name: tag.name ?? '',
    color: tag.color ?? '',
    status: String(tag.status ?? STATUS_ACTIVE)
  };
}

export function toTagPayload(form: TagForm): UserTagRequest {
  return {
    name: form.name.trim(),
    color: form.color.trim() || undefined,
    status: Number(form.status)
  };
}
