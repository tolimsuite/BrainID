import { Title } from '@brainid/site-ui';
import { Typography } from 'antd';
import type { ReactElement } from 'react';

export default function HomePage(): ReactElement {
  return (
    <div style={{ padding: 24 }}>
      <Title title="BrainID Portal" />
      <Typography.Text type="secondary">Portal scaffold is ready.</Typography.Text>
    </div>
  );
}
