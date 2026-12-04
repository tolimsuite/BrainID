import type { MessageTree } from '@brainid/i18n';

export const messages: Record<string, MessageTree> = {
  'zh-CN': {
    app: {
      name: 'BrainID',
      subtitle: '统一身份认证'
    },
    common: {
      language: 'English',
      loading: '加载中…',
      retry: '重试'
    },
    login: {
      title: '登录',
      subtitle: '使用您的组织账号继续',
      username: '账号',
      password: '密码',
      captcha: '验证码',
      captchaRefresh: '点击刷新验证码',
      rememberMe: '记住我',
      submit: '登录',
      submitting: '登录中…',
      loading: '正在加载登录配置…',
      loadFailed: '无法加载登录配置，请稍后重试。',
      captchaFailed: '验证码加载失败，请重试。',
      failed: '登录失败，请检查账号或密码。',
      successTitle: '登录成功',
      successSubtitle: '您已通过 BrainID 身份认证。',
      logout: '退出登录',
      or: '或',
      orQr: '或使用扫码登录',
      qrTitle: '扫码登录',
      qrDesktopHint: '扫码登录请在电脑端使用。',
      qrHint: '使用企业微信、飞书或钉钉扫码',
      qrWaiting: '等待扫码…',
      qrScanned: '已扫码，请在手机端确认',
      qrExpired: '二维码已过期',
      qrRefresh: '刷新二维码',
      qrUnavailable: '当前机构未配置可用的扫码登录方式。',
      qrFailed: '扫码登录失败，请重试。',
      qrSuccessTitle: '登录成功',
      qrSuccessHint: '已在此设备完成验证，请返回电脑继续操作。',
      qrUnbound: '该企业账号尚未绑定，请先在电脑端登录并绑定。'
    },
    mfa: {
      title: '二次验证',
      subtitle: '请输入验证码完成登录',
      totp: '打开身份验证器应用，输入 6 位动态验证码。',
      email: '验证码已发送到您的邮箱。',
      sms: '验证码已发送到您的手机。',
      code: '验证码',
      submit: '验证',
      submitting: '验证中…',
      back: '返回登录',
      failed: '验证失败，请检查验证码后重试。'
    },
    trust: {
      processing: '正在完成登录…',
      failed: '登录票据无效或已过期，请重新登录。'
    },
    logout: {
      processing: '正在退出…',
      done: '您已安全退出。',
      failed: '已清除本地登录状态，但服务端退出请求失败。',
      back: '返回登录'
    },
    toastDemo: {
      title: 'Toast 类型',
      description: '点击按钮预览不同类型的通知。',
      default: '默认',
      success: '成功',
      info: '提示',
      warning: '警告',
      error: '错误',
      defaultTitle: '事件已创建',
      defaultDescription: '活动已成功创建。',
      successTitle: '操作成功',
      successDescription: '活动已成功创建。',
      infoTitle: '温馨提示',
      infoDescription: '请在活动开始前 10 分钟到达。',
      warningTitle: '注意',
      warningDescription: '活动不能在上午 8:00 前开始。',
      errorTitle: '创建失败',
      errorDescription: '活动未能创建，请稍后重试。'
    },
    error: {
      title: '出现错误',
      badRequest: '请求无效，请重试。',
      unauthorized: '登录状态已失效，请重新登录。',
      forbidden: '您没有访问该资源的权限。',
      notFound: '页面不存在。',
      server: '服务器出现异常，请稍后重试。',
      unavailable: '服务暂时不可用，请稍后重试。',
      unknown: '发生未知错误。',
      back: '返回登录'
    }
  },
  en: {
    app: {
      name: 'BrainID',
      subtitle: 'Identity and Access Platform'
    },
    common: {
      language: '中文',
      loading: 'Loading…',
      retry: 'Retry'
    },
    login: {
      title: 'Sign in',
      subtitle: 'Continue with your organization account',
      username: 'Username',
      password: 'Password',
      captcha: 'Captcha',
      captchaRefresh: 'Click to refresh the captcha',
      rememberMe: 'Remember me',
      submit: 'Sign in',
      submitting: 'Signing in…',
      loading: 'Loading sign-in configuration…',
      loadFailed: 'Unable to load the sign-in configuration. Try again later.',
      captchaFailed: 'Unable to load the captcha. Try again.',
      failed: 'Sign-in failed. Check your username and password.',
      successTitle: 'Signed in',
      successSubtitle: 'You are authenticated with BrainID.',
      logout: 'Sign out',
      or: 'or',
      orQr: 'or scan to sign in',
      qrTitle: 'Scan to sign in',
      qrDesktopHint: 'Use a desktop browser to scan the QR code.',
      qrHint: 'Scan with WeCom, Feishu, or DingTalk',
      qrWaiting: 'Waiting for scan…',
      qrScanned: 'Scanned. Confirm on your phone.',
      qrExpired: 'The QR code has expired',
      qrRefresh: 'Refresh QR code',
      qrUnavailable: 'No scan provider is configured for this organization.',
      qrFailed: 'Scan sign-in failed. Try again.',
      qrSuccessTitle: 'Signed in',
      qrSuccessHint: 'Verification is complete. Return to your computer.',
      qrUnbound:
        'This enterprise account is not bound yet. Sign in on your computer and bind it first.'
    },
    mfa: {
      title: 'Two-factor verification',
      subtitle: 'Enter the verification code to continue',
      totp: 'Open your authenticator app and enter the 6-digit code.',
      email: 'A verification code was sent to your email.',
      sms: 'A verification code was sent to your phone.',
      code: 'Verification code',
      submit: 'Verify',
      submitting: 'Verifying…',
      back: 'Back to sign in',
      failed: 'Verification failed. Check the code and try again.'
    },
    trust: {
      processing: 'Completing sign-in…',
      failed: 'The sign-in ticket is invalid or expired. Sign in again.'
    },
    logout: {
      processing: 'Signing out…',
      done: 'You have been signed out.',
      failed: 'Local sign-in state was cleared, but the server sign-out request failed.',
      back: 'Back to sign in'
    },
    toastDemo: {
      title: 'Toast types',
      description: 'Click a button to preview each notification type.',
      default: 'Default',
      success: 'Success',
      info: 'Info',
      warning: 'Warning',
      error: 'Error',
      defaultTitle: 'Event created',
      defaultDescription: 'The event has been created.',
      successTitle: 'Success',
      successDescription: 'The event has been created.',
      infoTitle: 'Heads up',
      infoDescription: 'Arrive 10 minutes before the event.',
      warningTitle: 'Warning',
      warningDescription: 'The event cannot start before 8:00 AM.',
      errorTitle: 'Could not create event',
      errorDescription: 'The event could not be created. Try again later.'
    },
    error: {
      title: 'Something went wrong',
      badRequest: 'The request was invalid. Try again.',
      unauthorized: 'Your session has expired. Sign in again.',
      forbidden: 'You do not have permission to access this resource.',
      notFound: 'The page does not exist.',
      server: 'The server encountered an error. Try again later.',
      unavailable: 'The service is temporarily unavailable. Try again later.',
      unknown: 'An unexpected error occurred.',
      back: 'Back to sign in'
    }
  }
};
