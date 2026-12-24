import { useTranslation } from '@brainid/site-i18n/react';
import { useDebounceFn } from 'ahooks';
import type { SelectProps } from 'antd';
import { Button, Select, Spin } from 'antd';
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

type UserLoadRequest =
  | { kind: 'search'; keyword?: string }
  | { kind: 'ids'; ids: string[] };

function mergeUsers(current: UserData[], incoming: UserData[]): UserData[] {
  const seen = new Set(current.map((user) => user.id));
  const merged = [...current];
  for (const user of incoming) {
    if (!seen.has(user.id)) {
      seen.add(user.id);
      merged.push(user);
    }
  }
  return merged;
}

export const UserSelect = ({
  searchUsers,
  fetchUsersByIds,
  value,
  ...rest
}: UserSelectProps): ReactElement => {
  const { wrapSSR, hashId } = useStyle(prefixCls);
  const t = useTranslation();

  const [data, setData] = useState<UserData[]>([]);
  const [fetching, setFetching] = useState(false);
  const [failed, setFailed] = useState(false);
  const fetchRef = useRef(0);
  const lastRequestRef = useRef<UserLoadRequest | null>(null);

  const executeLoad = (request: UserLoadRequest): void => {
    fetchRef.current += 1;
    const fetchId = fetchRef.current;
    lastRequestRef.current = request;
    if (request.kind === 'search') {
      setData([]);
    }
    setFetching(true);
    setFailed(false);

    const pending =
      request.kind === 'search'
        ? searchUsers(request.keyword)
        : fetchUsersByIds(request.ids);
    void pending
      .then((result) => {
        if (fetchId !== fetchRef.current) {
          return;
        }
        setData((current) =>
          request.kind === 'search' ? result : mergeUsers(current, result)
        );
        setFetching(false);
      })
      .catch(() => {
        if (fetchId !== fetchRef.current) {
          return;
        }
        if (request.kind === 'search') {
          setData([]);
        }
        setFetching(false);
        setFailed(true);
      });
  };

  const searchUserList = (search?: string): void => {
    executeLoad({ kind: 'search', keyword: search });
  };

  const { run: debounceFetcher } = useDebounceFn(searchUserList, { wait: 600 });

  const handleSearch = (search: string): void => {
    if (search) {
      debounceFetcher(search);
      return;
    }
    fetchRef.current += 1;
    setFetching(false);
    setFailed(false);
  };

  useEffect(() => {
    const ids = value === null || value === undefined ? [] : Array.isArray(value) ? value : [value];
    const stringIds = ids.map(String).filter((id) => id !== '');
    if (stringIds.length === 0) {
      return undefined;
    }
    executeLoad({ kind: 'ids', ids: stringIds });
    return () => {
      fetchRef.current += 1;
    };
  }, [fetchUsersByIds, value]);

  const retry = (): void => {
    if (lastRequestRef.current !== null) {
      executeLoad(lastRequestRef.current);
    }
  };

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

  const notFoundContent = fetching ? (
    <Spin size="small" />
  ) : failed ? (
    <div>
      <span>{t('component.user_select.load_failed')}</span>
      <Button type="link" size="small" onClick={retry}>
        {t('component.user_select.retry')}
      </Button>
    </div>
  ) : null;

  return wrapSSR(
    <Select
      showSearch
      defaultActiveFirstOption={false}
      suffixIcon={null}
      filterOption={false}
      onSearch={handleSearch}
      optionLabelProp="fullName"
      allowClear
      notFoundContent={notFoundContent}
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
