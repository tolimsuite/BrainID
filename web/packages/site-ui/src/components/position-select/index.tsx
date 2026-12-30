import type { SelectProps } from 'antd';
import { Select, Spin } from 'antd';
import { useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';

const { Option } = Select;

export interface PositionOption {
  id: string;
  name: string;
  code?: string;
}

export interface PositionSelectProps extends Omit<SelectProps, 'onSearch'> {
  fetchPositions: () => Promise<PositionOption[]>;
}

export const PositionSelect = ({
  fetchPositions,
  filterOption,
  notFoundContent,
  onOpenChange,
  ...rest
}: PositionSelectProps): ReactElement => {
  const [positions, setPositions] = useState<PositionOption[]>([]);
  const [loading, setLoading] = useState(false);
  const loadedRef = useRef(false);
  const requestRef = useRef(0);

  const load = (): void => {
    requestRef.current += 1;
    const requestId = requestRef.current;
    setLoading(true);
    void fetchPositions()
      .then((result) => {
        if (requestId !== requestRef.current) {
          return;
        }
        loadedRef.current = true;
        setPositions(result);
      })
      .catch(() => {
        if (requestId !== requestRef.current) {
          return;
        }
        loadedRef.current = false;
      })
      .finally(() => {
        if (requestId === requestRef.current) {
          setLoading(false);
        }
      });
  };

  useEffect(() => {
    load();
    return () => {
      requestRef.current += 1;
    };
  }, [fetchPositions]);

  const defaultFilterOption = (input: string, option?: { label?: unknown; value?: unknown }) => {
    const query = input.toLowerCase();
    const label = String(option?.label ?? option?.value ?? '').toLowerCase();
    const code =
      positions.find((position) => position.id === option?.value)?.code?.toLowerCase() ?? '';
    return label.includes(query) || code.includes(query);
  };

  return (
    <Select
      showSearch
      allowClear
      defaultActiveFirstOption={false}
      suffixIcon={null}
      filterOption={filterOption ?? defaultFilterOption}
      notFoundContent={loading ? <Spin size="small" /> : (notFoundContent ?? null)}
      onOpenChange={(open) => {
        if (open && !loadedRef.current && !loading) {
          load();
        }
        onOpenChange?.(open);
      }}
      {...rest}
    >
      {positions.map((position) => (
        <Option key={position.id} value={position.id} label={position.name}>
          {position.name}
        </Option>
      ))}
    </Select>
  );
};

export default PositionSelect;
