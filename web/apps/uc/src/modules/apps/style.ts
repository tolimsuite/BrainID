import { createStyles } from 'antd-style';

export default createStyles(({ css }) => ({
  page: css({
    display: 'flex',
    flexDirection: 'column',
    minHeight: '100vh',
    backgroundColor: 'var(--brainid-bg)'
  }),
  shell: css({
    width: '100%',
    maxWidth: 1120,
    margin: '0 auto',
    padding: '40px 24px 64px',
    '@media (max-width: 767px)': {
      padding: '28px 16px 48px'
    }
  }),
  heading: css({
    marginBottom: 24
  }),
  title: css({
    margin: 0,
    color: 'var(--brainid-text)',
    fontSize: 30,
    fontWeight: 600,
    letterSpacing: '-0.02em',
    lineHeight: 1.25
  }),
  description: css({
    margin: '8px 0 0',
    color: 'var(--brainid-text-secondary)',
    fontSize: 14,
    lineHeight: 1.6
  }),
  view: css({
    display: 'flex',
    flexDirection: 'column',
    width: '100%'
  }),
  toolbar: css({
    display: 'flex',
    flexWrap: 'wrap',
    alignItems: 'center',
    gap: 12,
    marginBottom: 24
  }),
  segmentedWrap: css({
    flex: '0 1 auto'
  }),
  segmented: css({
    '@media (max-width: 767px)': {
      width: '100%'
    }
  }),
  search: css({
    flex: '1 1 220px',
    minWidth: 180,
    maxWidth: 360,
    '@media (max-width: 767px)': {
      flexBasis: '100%',
      maxWidth: '100%'
    }
  }),
  groupSelect: css({
    width: 200,
    '@media (max-width: 767px)': {
      width: '100%'
    }
  }),
  grid: css({
    display: 'grid',
    gridTemplateColumns: 'repeat(auto-fill, minmax(280px, 1fr))',
    gap: 20,
    alignItems: 'stretch',
    '@media (max-width: 767px)': {
      gridTemplateColumns: '1fr',
      gap: 16
    }
  }),
  gridItem: css({
    display: 'flex',
    flexDirection: 'column',
    height: '100%'
  }),
  skeletonCard: css({
    minHeight: 220,
    padding: 24,
    border: '1px solid var(--brainid-border-subtle)',
    borderRadius: 'var(--brainid-radius-lg)',
    backgroundColor: 'var(--brainid-surface)',
    boxShadow: 'var(--brainid-shadow-sm)',
    '@media (max-width: 767px)': {
      padding: 20
    }
  }),
  statePanel: css({
    padding: '48px 24px',
    border: '1px solid var(--brainid-border-subtle)',
    borderRadius: 'var(--brainid-radius-xl)',
    backgroundColor: 'var(--brainid-surface)',
    boxShadow: 'var(--brainid-shadow-sm)'
  }),
  pagination: css({
    display: 'flex',
    justifyContent: 'center',
    marginTop: 32
  })
}));
