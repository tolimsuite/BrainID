import type { SelectProps } from 'antd';
import { Select, Spin } from 'antd';
import { useEffect, useState } from 'react';
import type { ReactElement } from 'react';

const { Option } = Select;

const PAGE_SIZE = 100;

export interface UserGroup {
  id: string;
  name?: string;
}

export interface UserGroupPage {
  data: UserGroup[];
  total?: number;
}

export interface UserGroupSelectProps<ValueType = UserGroup>
  extends Omit<SelectProps<ValueType | ValueType[]>, 'onSearch'> {
  fetchPage: (page: { current: number; pageSize: number }) => Promise<UserGroupPage>;
}

async function loadAllGroups(
  fetchPage: UserGroupSelectProps['fetchPage']
): Promise<UserGroup[]> {
  const all: UserGroup[] = [];
  let current = 1;
  for (;;) {
    const { data, total } = await fetchPage({ current, pageSize: PAGE_SIZE });
    if (data.length === 0) {
      break;
    }
    all.push(...data);
    if (total !== undefined && total <= PAGE_SIZE * current) {
      break;
    }
    current += 1;
  }
  return all;
}

export const UserGroupSelect = <ValueType = UserGroup,>({
  fetchPage,
  ...rest
}: UserGroupSelectProps<ValueType>): ReactElement => {
  const [groups, setGroups] = useState<UserGroup[]>([]);
  const [fetching, setFetching] = useState(false);

  useEffect(() => {
    let active = true;
    setFetching(true);
    void loadAllGroups(fetchPage)
      .then((data) => {
        if (active) {
          setGroups(data);
        }
      })
      .finally(() => {
        if (active) {
          setFetching(false);
        }
      });
    return () => {
      active = false;
    };
  }, [fetchPage]);

  return (
    <Select
      showSearch
      defaultActiveFirstOption={false}
      suffixIcon={null}
      allowClear
      filterOption={(input, option) =>
        ((option?.label as string | undefined) ?? '').toLowerCase().includes(input.toLowerCase())
      }
      notFoundContent={fetching ? <Spin size="small" /> : null}
      {...rest}
    >
      {groups.map((group) => (
        <Option key={group.id} value={group.id} label={group.name}>
          {group.name}
        </Option>
      ))}
    </Select>
  );
};

export default UserGroupSelect;
