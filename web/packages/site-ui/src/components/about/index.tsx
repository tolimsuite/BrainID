import { InfoCircleOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { Button, Image, Modal, Typography } from 'antd';
import { createStyles } from 'antd-style';
import { useState } from 'react';
import type { ReactElement } from 'react';

import { APP_VERSION } from '../../version';
import { useSystemConfig } from '../../system-config';

const { Text, Link } = Typography;

const useStyles = createStyles(({ token, css }) => ({
  main: css({
    display: 'flex',
    flexDirection: 'column',
    alignItems: 'center',
    gap: token.marginMD,
    padding: '8px 0 4px',
    textAlign: 'center'
  }),
  logo: css({
    display: 'block',
    width: 88,
    height: 88,
    objectFit: 'contain'
  }),
  info: css({
    display: 'flex',
    flexDirection: 'column',
    alignItems: 'center',
    gap: token.marginSM,
    maxWidth: 460
  })
}));

export interface AboutProps {
  projectName?: string;
  version?: string;
  copyrightHolder?: string;
  copyrightSince?: number;
  homeUrl?: string;
  logoSrc?: string;
}

export const About = ({
  projectName,
  version = APP_VERSION,
  copyrightHolder,
  copyrightSince = 2022,
  homeUrl,
  logoSrc
}: AboutProps): ReactElement => {
  const { styles } = useStyles();
  const t = useTranslation();
  const systemConfig = useSystemConfig();
  const resolvedProjectName = projectName ?? systemConfig.name;
  const resolvedLogoSrc = logoSrc ?? systemConfig.iconUrl;
  const resolvedCopyrightHolder = copyrightHolder ?? resolvedProjectName;
  const [open, setOpen] = useState(false);
  const currentYear = new Date().getFullYear();

  return (
    <>
      <Button
        type="text"
        shape="circle"
        icon={<InfoCircleOutlined />}
        aria-label={t('component.right_content.about.title')}
        onClick={() => setOpen(true)}
      />
      <Modal
        title={t('component.right_content.about.title')}
        open={open}
        centered
        footer={null}
        width={520}
        onCancel={() => setOpen(false)}
      >
        <div className={styles.main}>
          <Image
            className={styles.logo}
            src={resolvedLogoSrc}
            preview={false}
            width={88}
            height={88}
          />
          <div className={styles.info}>
            <Text>
              {t('component.right_content.about.project', { project: resolvedProjectName })}
            </Text>
            <Text>{t('component.right_content.about.version', { version })}</Text>
            <Text>
              {t('component.right_content.about.copyright', {
                holder: resolvedCopyrightHolder,
                startYear: copyrightSince,
                year: currentYear
              })}
            </Text>
            <Text>
              {t('component.right_content.about.description', {
                project: resolvedProjectName
              })}
            </Text>
            {homeUrl && (
              <Link href={homeUrl} target="_blank">
                {homeUrl}
              </Link>
            )}
          </div>
        </div>
      </Modal>
    </>
  );
};

export default About;
