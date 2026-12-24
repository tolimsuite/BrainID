export type TableSortOrder = 'ascend' | 'descend' | null;

export function jsonToUrlParams(params: Record<string, string | number | boolean>): string {
  return Object.keys(params)
    .map((key) => `${encodeURIComponent(key)}=${encodeURIComponent(params[key])}`)
    .join('&');
}

export function sortParamConverter(
  value?: Record<string, TableSortOrder>
): Record<string, string | boolean> {
  const param: Record<string, string | boolean> = {};
  Object.entries(value ?? {}).forEach(([key, order], index) => {
    param[`sorts[${index}].sorter`] = key;
    param[`sorts[${index}].asc`] = order === 'ascend';
  });
  return param;
}

export function filterParamConverter(
  value?: Record<string, (string | number)[] | null>
): Record<string, string> {
  const param: Record<string, string> = {};
  Object.keys(value ?? {}).forEach((key, index) => {
    param[`filters[${index}].sorter`] = key;
    const values = value?.[key];
    if (values && values.length > 0) {
      param[`filters[${index}].value`] = values.map(String).join(',');
    }
  });
  return param;
}
