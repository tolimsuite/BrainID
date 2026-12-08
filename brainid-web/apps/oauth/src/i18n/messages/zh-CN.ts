import type { MessageTree } from "@brainid/share-i18n";

export const zhCN = {
  app: {
    title: "BrainID 统一身份"
  },
  language: {
    switch: "切换语言"
  },
  login: {
    title: "登录",
    accountLabel: "账号",
    accountPlaceholder: "请输入您的邮箱或手机号",
    passwordLabel: "密码",
    passwordPlaceholder: "请输入您的密码",
    showPassword: "显示密码",
    hidePassword: "隐藏密码",
    feishu: {
      app: "飞书APP",
      scanSuffix: "扫码登录",
      qrLabel: "飞书登录二维码",
      iconLabel: "使用飞书登录"
    },
    dingtalk: {
      iconLabel: "使用钉钉登录"
    },
    otherMethods: "其他登录方式",
    methodUnavailable: "该登录方式暂未开放。",
    tabs: {
      label: "登录方式",
      phone: "手机号登录",
      account: "账号密码登录"
    },
    agreePrefix: "我已阅读并同意",
    terms: "服务条款",
    and: "和",
    privacy: "隐私政策",
    agreementRequired: "请先阅读并同意服务条款和隐私政策。",
    missingFields: "请输入账号和密码。",
    submit: "立即登录",
    submitting: "登录中...",
    forgot: "忘记密码?",
    emailCode: "邮箱验证码登录",
    phone: {
      label: "手机号",
      placeholder: "请输入您的手机号",
      codeLabel: "验证码",
      codePlaceholder: "请输入验证码",
      requestCode: "获取验证码",
      resendIn: "{seconds} 秒后重发",
      codeSent: "验证码已发送",
      requestFailed: "验证码发送失败",
      invalidPhone: "请输入有效的手机号",
      missingFields: "请输入手机号和验证码"
    },
    email: {
      label: "邮箱",
      placeholder: "请输入您的邮箱",
      codeLabel: "验证码",
      codePlaceholder: "请输入验证码",
      requestCode: "获取验证码",
      resendIn: "{seconds} 秒后重发",
      codeSent: "验证码已发送",
      requestFailed: "验证码发送失败",
      invalidEmail: "请输入有效的邮箱地址",
      missingFields: "请输入邮箱和验证码"
    }
  },
  forgot: {
    title: "重置密码",
    tabs: {
      label: "重置方式",
      phone: "手机验证重置",
      email: "邮件验证码重置"
    },
    phoneLabel: "手机号",
    phonePlaceholder: "请输入您的手机号",
    emailLabel: "邮箱",
    emailPlaceholder: "请输入您的邮箱",
    codeLabel: "验证码",
    codePlaceholder: "请输入验证码",
    requestCode: "获取验证码",
    resendIn: "{seconds} 秒后重发",
    codeSent: "验证码已发送",
    requestFailed: "验证码发送失败",
    invalidSubject: "请输入有效的手机号或邮箱",
    passwordLabel: "新密码",
    passwordPlaceholder: "请输入新密码（至少 12 位）",
    confirmLabel: "确认密码",
    confirmPlaceholder: "请再次输入新密码",
    mismatch: "两次输入的密码不一致",
    missingFields: "请填写完整信息",
    submit: "确认重置",
    submitting: "提交中...",
    success: "密码重置成功，请使用新密码登录",
    backToLogin: "返回登录"
  },
  consent: {
    title: "授权登录",
    subtitle: "该应用请求访问你的 BrainID 账号",
    currentAccount: "当前账号",
    requestHint: "请确认是否同意以下授权：",
    permissions: "请求的权限",
    signIn: "登录身份",
    openidHint: "确认你的身份",
    alreadyGranted: "已授权",
    approve: "同意授权",
    deny: "拒绝授权",
    loading: "正在加载授权信息...",
    invalidRequest: "授权请求无效或已过期，请重新发起登录。",
    loadFailed: "无法加载授权信息，请重新登录后再试。",
    deniedHint: "拒绝后，该应用不会获得你的任何信息。",
    scopes: {
      profile: "你的姓名、头像和基本资料",
      email: "你的邮箱地址",
      phone: "你的手机号",
      address: "你的地址信息",
      offline_access: "在你未使用应用时访问"
    }
  },
  error: {
    title: "出错了",
    description: "请求未能完成，请返回登录后重试。",
    notFoundTitle: "页面不存在",
    notFoundDescription: "你访问的页面不存在或已被移动。",
    generalTitle: "页面出错了",
    generalDescription: "页面加载失败，请刷新后重试。",
    backToLogin: "返回登录"
  },
  device: {
    title: "设备登录",
    subtitle: "请输入你设备上显示的验证码",
    codeLabel: "设备验证码",
    placeholder: "例如 ABCD-EFGH",
    invalid: "请输入有效的设备验证码",
    submit: "继续",
    backToLogin: "返回登录"
  },
  logout: {
    title: "已退出登录",
    signingOut: "正在安全退出...",
    subtitle: "你已成功退出 BrainID 统一身份。",
    failed: "退出请求未完全完成，但本地会话已清除。",
    backToLogin: "重新登录"
  },
  mfa: {
    title: "二次验证",
    subtitle: "请输入身份验证器中的 6 位动态验证码",
    codeLabel: "验证码",
    placeholder: "6 位验证码",
    invalid: "请输入 6 位数字验证码",
    submit: "验证",
    submitting: "验证中...",
    unavailable: "二次验证接口尚未接入。",
    backToLogin: "返回登录"
  },
  callback: {
    title: "OAuth 2.0 回调",
    missingCode: "授权响应中没有 code。",
    stateMismatch: "授权响应与当前浏览器会话不匹配。",
    exchanging: "正在完成登录...",
    exchanged: "授权成功，登录已完成。",
    exchangeFailed: "授权码交换失败，请重新登录。",
    backToLogin: "返回登录"
  }
} satisfies MessageTree;