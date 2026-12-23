import { InfoCircleFilled } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { Button, Col, Image, Modal, Row, Space, Typography } from 'antd';
import { createStyles } from 'antd-style';
import { useState } from 'react';
import type { ReactElement } from 'react';

import { APP_VERSION } from '../../version';

const { Text, Link } = Typography;

const useStyles = createStyles({
  main: {
    padding: '10px 0'
  }
});

export interface AboutProps {
  projectName?: string;
  version?: string;
  copyrightHolder?: string;
  copyrightSince?: number;
  homeUrl?: string;
  logoSrc?: string;
}

export const About = ({
  projectName = 'BrainID',
  version = APP_VERSION,
  copyrightHolder = 'BrainID',
  copyrightSince = 2022,
  homeUrl,
  logoSrc = '/ui-assets/BrainID.svg'
}: AboutProps): ReactElement => {
  const { styles } = useStyles();
  const t = useTranslation();
  const [open, setOpen] = useState(false);
  const currentYear = new Date().getFullYear();

  return (
    <>
      <Button
        type="text"
        shape="circle"
        icon={<InfoCircleFilled />}
        aria-label={t('component.right_content.about.title')}
        onClick={() => setOpen(true)}
      />
      <Modal
        title={t('component.right_content.about.title')}
        open={open}
        centered
        footer={null}
        width={650}
        onCancel={() => setOpen(false)}
      >
        <div className={styles.main}>
          <Row gutter={16}>
            <Col span={6} style={{ borderRight: '3px solid #f0f2f5' }}>
              <Image src={logoSrc} preview={false} />
            </Col>
            <Col span={18}>
              <Space direction="vertical" size="middle">
                <Text>
                  {t('component.right_content.about.project', { project: projectName })}
                </Text>
                <Text>{t('component.right_content.about.version', { version })}</Text>
                <Text>
                  {t('component.right_content.about.copyright', {
                    holder: copyrightHolder,
                    startYear: copyrightSince,
                    year: currentYear
                  })}
                </Text>
                <Text>{t('component.right_content.about.description')}</Text>
                {homeUrl && (
                  <Link href={homeUrl} target="_blank">
                    {homeUrl}
                  </Link>
                )}
              </Space>
            </Col>
          </Row>
        </div>
      </Modal>
    </>
  );
};

export default About;
