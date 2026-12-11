import { useDebounceFn } from 'ahooks';
import type { SelectProps } from 'antd';
import { Select, Spin } from 'antd';
import classNames from 'classnames';
import { useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import UserAvatar from '../user-avatar';
import useStyle from './style';

const prefixCls = 'brainid-user-select';

export interface UserData {
  id: string;
  username: string;
  fullName: string;
  avatar?: string;
  orgDisplayPath?: string;
}

export interface UserSelectProps
  extends Omit<SelectProps, 'onSearch' | 'options' | 'popupClassName'> {
  searchUsers: (keyword?: string) => Promise<UserData[]>;
  fetchUsersByIds: (ids: string[]) => Promise<UserData[]>;
}

export const UserSelect = ({
  searchUsers,
  fetchUsersByIds,
  value,
  ...rest
}: UserSelectProps): ReactElement => {
  const { wrapSSR, hashId } = useStyle(prefixCls);

  const [data, setData] = useState<UserData[]>([]);
  const [fetching, setFetching] = useState(false);
  const fetchRef = useRef(0);

  const searchUserList = (search?: string): void => {
    fetchRef.current += 1;
    const fetchId = fetchRef.current;
    setData([]);
    setFetching(true);

    void searchUsers(search).then((result) => {
      if (fetchId !== fetchRef.current) {
        return;
      }
      setData(result);
      setFetching(false);
    });
  };

  const { run: debounceFetcher } = useDebounceFn(searchUserList, { wait: 600 });

  const handleSearch = (search: string): void => {
    if (search) {
      debounceFetcher(search);
    } else {
      setData([]);
    }
  };

  useEffect(() => {
    const ids = value === null || value === undefined ? [] : Array.isArray(value) ? value : [value];
    const stringIds = ids.map(String).filter((id) => id !== '');
    if (stringIds.length === 0) {
      return;
    }
    let active = true;
    void fetchUsersByIds(stringIds).then((users) => {
      if (active) {
        setData(users);
      }
    });
    return () => {
      active = false;
    };
  }, [fetchUsersByIds, value]);

  const options = data.map((user) => ({
    fullName: user.fullName,
    label: (
      <div style={{ display: 'inline-flex', alignItems: 'center' }}>
        <div style={{ marginRight: '0.5rem' }}>
          <UserAvatar avatar={user.avatar} username={user.fullName} size="default" />
        </div>
        <div style={{ display: 'block' }}>
          <span>{user.fullName}</span>
          <br />
          <span>{user.username}</span>
        </div>
      </div>
    ),
    value: user.id
  }));

  return wrapSSR(
    <Select
      showSearch
      defaultActiveFirstOption={false}
      suffixIcon={null}
      filterOption={false}
      onSearch={handleSearch}
      optionLabelProp="fullName"
      allowClear
      notFoundContent={fetching ? <Spin size="small" /> : null}
      options={options}
      value={value}
      onFocus={() => searchUserList()}
      onBlur={() => setData([])}
      {...rest}
      popupClassName={classNames(`${prefixCls}-popup`, hashId)}
    />
  );
};

export default UserSelect;
