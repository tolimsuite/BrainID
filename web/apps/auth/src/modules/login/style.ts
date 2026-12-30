import { createStyles } from 'antd-style';

export default createStyles(({ css }) => ({
  page: css({
    position: 'relative',
    display: 'flex',
    flexDirection: 'column',
    minHeight: '100dvh',
    padding: 'var(--brainid-space-6)',
    overflowX: 'hidden',
    backgroundColor: 'var(--brainid-bg)',
    '@media (max-width: 980px)': {
      padding: 'var(--brainid-space-4)'
    },
    '@media (max-width: 480px)': {
      padding: 'var(--brainid-space-3)'
    }
  }),
  shell: css({
    position: 'relative',
    display: 'grid',
    flex: '1 1 auto',
    gridTemplateColumns: 'minmax(0, 1.05fr) minmax(420px, 0.95fr)',
    width: '100%',
    maxWidth: 1600,
    minHeight: 640,
    margin: '0 auto',
    overflow: 'hidden',
    border: '1px solid var(--brainid-border-subtle)',
    borderRadius: 'var(--brainid-radius-xl)',
    backgroundColor: 'var(--brainid-surface)',
    boxShadow: 'var(--brainid-shadow-panel)',
    '@media (max-width: 980px)': {
      gridTemplateColumns: 'minmax(0, 1fr)',
      minHeight: 0
    }
  }),
  topbar: css({
    position: 'absolute',
    top: 'clamp(24px, 3vw, 44px)',
    right: 'clamp(24px, 3vw, 44px)',
    left: 'clamp(24px, 3vw, 44px)',
    zIndex: 3,
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 'var(--brainid-space-3)',
    pointerEvents: 'none',
    '& .brainid-auth-utility': {
      pointerEvents: 'auto'
    },
    '@media (max-width: 980px)': {
      top: 'var(--brainid-space-6)',
      right: 'var(--brainid-space-6)',
      left: 'var(--brainid-space-6)'
    },
    '@media (max-width: 480px)': {
      top: 'var(--brainid-space-4)',
      right: 'var(--brainid-space-4)',
      left: 'var(--brainid-space-4)'
    }
  }),
  brand: css({
    display: 'inline-flex',
    alignItems: 'center',
    height: 42,
    minWidth: 0,
    '& span': {
      color: 'var(--brainid-text-inverse)',
      whiteSpace: 'nowrap'
    },
    '& img': {
      filter:
        'drop-shadow(0 2px 6px color-mix(in srgb, var(--brainid-text-inverse) 22%, transparent))'
    }
  }),
  visual: css({
    position: 'relative',
    isolation: 'isolate',
    display: 'flex',
    flexDirection: 'column',
    justifyContent: 'flex-end',
    minWidth: 0,
    minHeight: 0,
    padding: 'clamp(24px, 3vw, 44px)',
    overflow: 'hidden',
    backgroundColor: 'var(--brainid-surface-sunken)',
    '&::after': {
      position: 'absolute',
      inset: 0,
      zIndex: 1,
      pointerEvents: 'none',
      background:
        'linear-gradient(180deg, color-mix(in srgb, var(--brainid-surface) 24%, transparent) 0%, transparent 24%, transparent 52%, color-mix(in srgb, var(--brainid-surface) 92%, transparent) 100%)',
      content: "''"
    },
    '@media (max-width: 980px)': {
      minHeight: 300,
      padding: 'var(--brainid-space-6)'
    },
    '@media (max-width: 480px)': {
      minHeight: 224,
      padding: 'var(--brainid-space-4)'
    }
  }),
  visualWarm: css({
    background:
      'linear-gradient(135deg, color-mix(in srgb, #ff7f16 55%, var(--brainid-surface)) 0%, var(--brainid-surface) 100%)'
  }),
  visualOcean: css({
    background:
      'linear-gradient(135deg, color-mix(in srgb, #1677ff 55%, var(--brainid-surface)) 0%, var(--brainid-surface) 100%)'
  }),
  visualForest: css({
    background:
      'linear-gradient(135deg, color-mix(in srgb, #2f9e77 55%, var(--brainid-surface)) 0%, var(--brainid-surface) 100%)'
  }),
  visualNight: css({
    background:
      'linear-gradient(135deg, color-mix(in srgb, #1f2937 45%, var(--brainid-surface)) 0%, var(--brainid-surface) 100%)'
  }),
  visualCustom: css({
    '&::after': {
      background:
        'linear-gradient(180deg, color-mix(in srgb, var(--brainid-surface) 18%, transparent) 0%, color-mix(in srgb, var(--brainid-surface) 24%, transparent) 38%, color-mix(in srgb, var(--brainid-surface) 90%, transparent) 100%)'
    }
  }),
  video: css({
    position: 'absolute',
    inset: 0,
    zIndex: 0,
    width: '100%',
    height: '100%',
    objectFit: 'cover',
    pointerEvents: 'none',
    '@media (prefers-reduced-motion: reduce)': {
      display: 'none'
    }
  }),
  poster: css({
    display: 'none',
    position: 'absolute',
    inset: 0,
    zIndex: 0,
    width: '100%',
    height: '100%',
    objectFit: 'cover',
    pointerEvents: 'none',
    '@media (prefers-reduced-motion: reduce)': {
      display: 'block'
    }
  }),
  heroTitle: css({
    position: 'relative',
    zIndex: 2,
    maxWidth: '8em',
    margin: 0,
    color: 'var(--brainid-text)',
    fontSize: 'clamp(38px, 4vw, 60px)',
    fontWeight: 600,
    letterSpacing: '-0.035em',
    lineHeight: 1.12,
    textWrap: 'balance',
    whiteSpace: 'pre-line',
    '@media (max-width: 980px)': {
      fontSize: 'clamp(34px, 6vw, 46px)'
    }
  }),
  footer: css({
    display: 'flex',
    flexWrap: 'wrap',
    justifyContent: 'center',
    gap: 'var(--brainid-space-2) var(--brainid-space-4)',
    padding: 'var(--brainid-space-4) var(--brainid-space-4) 0',
    color: 'var(--brainid-text-secondary)',
    fontSize: 12,
    lineHeight: 1.6
  }),
  authPanel: css({
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
    minWidth: 0,
    minHeight: 0,
    padding: 'clamp(32px, 4vw, 72px)',
    overflowY: 'auto',
    backgroundColor: 'var(--brainid-surface)',
    '@media (max-width: 980px)': {
      padding: 'var(--brainid-space-8) var(--brainid-space-6) 36px'
    },
    '@media (max-width: 480px)': {
      padding: 'var(--brainid-space-6) var(--brainid-space-4) var(--brainid-space-8)'
    }
  }),
  card: css({
    width: '100%',
    maxWidth: 388,
    minWidth: 0
  }),
  intro: css({
    marginBottom: 'var(--brainid-space-6)'
  }),
  introTitle: css({
    margin: 0,
    color: 'var(--brainid-text)',
    fontSize: 'clamp(30px, 2.4vw, 36px)',
    fontWeight: 600,
    letterSpacing: '-0.025em',
    lineHeight: 1.25
  }),
  introDescription: css({
    margin: 'var(--brainid-space-3) 0 0',
    color: 'var(--brainid-text-secondary)',
    fontSize: 14,
    lineHeight: 1.6
  }),
  main: css({
    width: '100%',
    minWidth: 0,
    '& .ant-tabs-nav': {
      margin: 0,
      marginBottom: 'var(--brainid-space-6)'
    },
    '& .ant-tabs-nav::before': {
      display: 'none'
    },
    '& .ant-tabs-nav-wrap': {
      width: '100%'
    },
    '& .ant-tabs-nav-list': {
      width: '100%',
      padding: 4,
      gap: 4,
      borderRadius: 'var(--brainid-radius-pill)',
      backgroundColor: 'var(--brainid-surface-sunken)'
    },
    '& .ant-tabs-tab': {
      flex: '1 1 0',
      justifyContent: 'center',
      margin: 0,
      padding: '9px var(--brainid-space-3)',
      borderRadius: 'var(--brainid-radius-pill)',
      color: 'var(--brainid-text-secondary)'
    },
    '& .ant-tabs-tab + .ant-tabs-tab': {
      marginInlineStart: 0
    },
    '& .ant-tabs-tab-active': {
      backgroundColor: 'var(--brainid-surface)',
      boxShadow: 'var(--brainid-shadow-sm)'
    },
    '& .ant-tabs-tab-active .ant-tabs-tab-btn': {
      color: 'var(--brainid-text)',
      textShadow: 'none'
    },
    '& .ant-tabs-tab-btn': {
      width: '100%',
      textAlign: 'center',
      fontSize: 14,
      fontWeight: 600
    },
    '& .ant-tabs-ink-bar': {
      display: 'none'
    },
    '& .ant-form-item': {
      marginBottom: 'var(--brainid-space-4)'
    },
    '& .ant-input-affix-wrapper': {
      height: 50,
      paddingInline: 'var(--brainid-space-4)',
      borderColor: 'var(--brainid-border)',
      borderRadius: 'var(--brainid-radius-pill)',
      backgroundColor: 'var(--brainid-surface)',
      boxShadow: 'none'
    },
    '& .ant-input-affix-wrapper:hover': {
      borderColor: 'var(--brainid-border-strong)'
    },
    '& .ant-input-affix-wrapper-focused': {
      borderColor: 'var(--brainid-accent)',
      boxShadow: '0 0 0 3px var(--brainid-accent-faint)'
    },
    '& .ant-input-affix-wrapper .ant-input': {
      borderRadius: 'inherit',
      backgroundColor: 'transparent',
      border: 0,
      boxShadow: 'none',
      fontSize: 14
    },
    '& .ant-input-affix-wrapper .ant-input-prefix': {
      marginInlineEnd: 10,
      color: 'var(--brainid-text-tertiary)'
    },
    '& .ant-input-affix-wrapper .ant-input::placeholder': {
      color: 'var(--brainid-text-secondary)'
    },
    '& .ant-btn-default': {
      height: 50,
      borderRadius: 'var(--brainid-radius-pill)',
      fontWeight: 600,
      boxShadow: 'none'
    },
    '& .ant-btn-primary': {
      height: 50,
      borderRadius: 'var(--brainid-radius-pill)',
      fontWeight: 600,
      boxShadow: 'none'
    }
  }),
  loading: css({
    display: 'flex',
    justifyContent: 'center',
    padding: '48px 0'
  }),
  other: css({
    display: 'flex',
    alignItems: 'center',
    gap: 12,
    marginTop: 'var(--brainid-space-6)',
    color: 'var(--brainid-text-secondary)',
    fontSize: 13,
    '&::before': {
      flex: 1,
      height: 1,
      background: 'var(--brainid-border)',
      content: "''"
    },
    '&::after': {
      flex: 1,
      height: 1,
      background: 'var(--brainid-border)',
      content: "''"
    }
  }),
  otherContent: css({
    display: 'flex',
    flexWrap: 'wrap',
    justifyContent: 'center',
    marginTop: 'var(--brainid-space-4)'
  }),
  otherAvatar: css({
    backgroundColor: 'var(--brainid-surface)',
    border: '1px solid var(--brainid-border)',
    color: 'var(--brainid-accent-text)',
    '> img': {
      display: 'block',
      width: '100%',
      height: '100%',
      objectFit: 'contain'
    },
    '& svg': {
      width: 28,
      height: 28,
      fill: 'currentColor'
    }
  })
}));
