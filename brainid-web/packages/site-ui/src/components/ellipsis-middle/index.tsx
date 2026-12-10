import { Typography } from 'antd';
import type { ReactElement } from 'react';

const { Text } = Typography;

export interface EllipsisMiddleProps {
  suffixCount: number;
  text: string;
}

export const EllipsisMiddle = ({ suffixCount, text }: EllipsisMiddleProps): ReactElement => {
  const start = text.slice(0, text.length - suffixCount).trim();
  const suffix = text.slice(-suffixCount).trim();

  return (
    <Text style={{ maxWidth: '100%' }} ellipsis={{ suffix, tooltip: true }} copyable={!!start}>
      {start ? start : '-'}
    </Text>
  );
};

export default EllipsisMiddle;
