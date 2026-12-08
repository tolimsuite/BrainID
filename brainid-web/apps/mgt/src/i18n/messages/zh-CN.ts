import type { MessageTree } from "@brainid/share-i18n";

export const zhCN = {
  app: {
    title: "BrainID 访问控制"
  },
  language: {
    switch: "切换语言"
  },
  console: {
    brandSubtitle: "统一身份与访问控制",
    breadcrumb: "访问控制",
    nav: {
      label: "控制台导航",
      groups: {
        dashboards: "看板",
        tenants: "租户",
        users: "用户",
        applications: "应用",
        analytics: "分析",
        oauth2: "OAuth2",
        integrations: "第三方",
        messages: "消息",
        verification: "验证码",
        sync: "同步",
        system: "系统"
      },
      items: {
        dataDashboards: "数据看板",
        dashboard: "仪表盘",
        securityDashboard: "安全看板",
        monitorDashboards: "监控看板",
        hostDashboard: "主机看板",
        redisDashboard: "Redis 看板",
        redisKeys: "Redis 键值",
        apiDashboard: "API 请求看板",
        apiMonitor: "API 请求监控",
        tenantList: "租户列表",
        tenantConfig: "租户配置",
        dataSourceConfig: "数据源配置",
        organizations: "组织",
        userList: "用户列表",
        userGroups: "用户组",
        userRecycleBin: "用户回收站",
        applicationList: "应用列表",
        accessControl: "访问控制",
        applicationRelationships: "应用关系",
        loginLogs: "登录日志",
        applicationLogs: "应用日志",
        accessLogs: "访问日志",
        exceptionLogs: "异常日志",
        securityLogs: "安全日志",
        systemLogs: "系统日志",
        syncLogs: "同步日志",
        oauthApps: "开发应用",
        oauthPermissions: "开发权限",
        oauthAuthorizations: "授权记录",
        oauthAudit: "调用审计",
        integrationPlatforms: "第三方平台配置",
        integrationBindings: "绑定记录",
        integrationAuthorizations: "授权记录",
        mgtMessages: "MGT 消息",
        tenantMessages: "Tenant 消息",
        userMessages: "User 消息",
        verificationSecurity: "验证码安全",
        smsVerification: "短信验证码配置",
        emailVerification: "邮箱验证码配置",
        verificationRecords: "验证码发送记录",
        inboundSync: "接收推送",
        outboundSync: "向外广播",
        systemInfo: "系统信息",
        systemParameters: "系统参数",
        globalParameters: "全局参数",
        sessionParameters: "会话参数",
        passwordParameters: "密码参数",
        captchaConfig: "滑块验证配置"
      }
    },
    sidebar: {
      collapse: "收起侧边栏",
      expand: "展开侧边栏"
    },
    search: {
      label: "搜索菜单",
      placeholder: "搜索…",
      empty: "没有匹配的菜单",
      navigate: "选择",
      open: "打开",
      close: "关闭"
    },
    signOut: "退出登录",
    mobile: {
      open: "打开导航",
      close: "关闭导航"
    },
    overview: {
      welcome: "欢迎回来，{name}",
      loading: "正在加载仪表盘数据",
      error: "仪表盘数据加载失败，请稍后重试。",
      retry: "重试",
      trend: {
        title: "登录趋势",
        description: "每日成功登录次数",
        rangeLabel: "时间范围",
        range7: "7 天",
        range30: "30 天",
        total: "登录总数"
      },
      stats: {
        accounts: "账号总数",
        tenants: "租户总数",
        applications: "应用总数",
        todayLogins: "今日登录",
        newInRange: "近 {days} 天新增 {count}",
        todayLoginsHint: "近 7 天趋势"
      },
      successRate: {
        title: "登录成功率",
        description: "区间内成功登录占比",
        summary: "成功 {successes} · 失败 {failures}"
      },
      dailyLogins: {
        title: "每日登录",
        description: "成功与失败次数",
        success: "成功",
        failure: "失败"
      },
      methods: {
        title: "登录方式",
        description: "按认证方式统计",
        empty: "暂无登录记录",
        password: "密码登录",
        emailCode: "邮箱验证码",
        smsCode: "短信验证码",
        verificationCode: "其他验证码",
        feishu: "飞书",
        dingtalk: "钉钉",
        external: "外部身份",
        other: "其他"
      },
      devices: {
        title: "设备分布",
        description: "按登录设备统计",
        empty: "设备信息尚未采集，待登录事件补充设备标识后展示。",
        desktop: "桌面端",
        mobile: "移动端",
        tablet: "平板"
      },
      applications: {
        title: "应用分布",
        description: "按应用授权用户数",
        empty: "暂无应用授权数据"
      },
      recent: {
        title: "最近登录",
        description: "最新 {count} 条记录",
        empty: "暂无登录记录"
      }
    },
    placeholder: {
      title: "功能建设中"
    },
    comingSoon: "功能建设中，后端接口接入后在这里提供。"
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
  error: {
    notFoundTitle: "页面不存在",
    notFoundDescription: "你访问的页面不存在或已被移动。",
    generalTitle: "页面出错了",
    generalDescription: "页面加载失败，请刷新后重试。",
    backHome: "返回首页"
  }
} satisfies MessageTree;