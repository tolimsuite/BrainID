import { useTranslation } from '@brainid/site-i18n/react';
import { Segmented } from 'antd';
import { useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { getTimeDistance } from '../time-range';
import type { RangeType } from '../time-range';

export interface TimeRangeProps {
  onChange: (startTime: string, endTime: string) => void;
  type?: RangeType;
}

const RANGE_TYPES: RangeType[] = ['today', 'week', 'month', 'year'];

export const TimeRange = ({ onChange, type = 'today' }: TimeRangeProps): ReactElement => {
  const t = useTranslation();
  const [value, setValue] = useState<RangeType>(type);
  const onChangeRef = useRef(onChange);
  onChangeRef.current = onChange;

  useEffect(() => {
    const [startTime, endTime] = getTimeDistance(value);
    onChangeRef.current(startTime, endTime);
  }, [value]);

  return (
    <Segmented<RangeType>
      size="small"
      value={value}
      onChange={(next) => setValue(next)}
      options={RANGE_TYPES.map((item) => ({
        value: item,
        label: t(`pages.dashboard.range.${item}`)
      }))}
    />
  );
};

export default TimeRange;
