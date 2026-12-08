import type { MessageTree } from "@brainid/share-i18n";

export const enUS = {
  app: {
    title: "BrainID Access Control"
  },
  language: {
    switch: "Switch language"
  },
  console: {
    brandSubtitle: "Identity & access control",
    breadcrumb: "Access control",
    nav: {
      label: "Console navigation",
      groups: {
        dashboards: "Dashboards",
        tenants: "Tenants",
        users: "Users",
        applications: "Applications",
        analytics: "Analytics",
        oauth2: "OAuth2",
        integrations: "Integrations",
        messages: "Messages",
        verification: "Verification",
        sync: "Sync",
        system: "System"
      },
      items: {
        dataDashboards: "Data dashboards",
        dashboard: "Dashboard",
        securityDashboard: "Security dashboard",
        monitorDashboards: "Monitoring",
        hostDashboard: "Hosts",
        redisDashboard: "Redis",
        redisKeys: "Redis keys",
        apiDashboard: "API requests",
        apiMonitor: "API monitoring",
        tenantList: "Tenants",
        tenantConfig: "Tenant settings",
        dataSourceConfig: "Data sources",
        organizations: "Organizations",
        userList: "Users",
        userGroups: "User groups",
        userRecycleBin: "Recycle bin",
        applicationList: "Applications",
        accessControl: "Access control",
        applicationRelationships: "Application relationships",
        loginLogs: "Sign-in log",
        applicationLogs: "Application log",
        accessLogs: "Access log",
        exceptionLogs: "Exception log",
        securityLogs: "Security log",
        systemLogs: "System log",
        syncLogs: "Sync log",
        oauthApps: "Developer apps",
        oauthPermissions: "Developer permissions",
        oauthAuthorizations: "Authorizations",
        oauthAudit: "Call audit",
        integrationPlatforms: "Platform settings",
        integrationBindings: "Bindings",
        integrationAuthorizations: "Authorizations",
        mgtMessages: "MGT messages",
        tenantMessages: "Tenant messages",
        userMessages: "User messages",
        verificationSecurity: "Verification security",
        smsVerification: "SMS codes",
        emailVerification: "Email codes",
        verificationRecords: "Send records",
        inboundSync: "Inbound sync",
        outboundSync: "Outbound sync",
        systemInfo: "System info",
        systemParameters: "Parameters",
        globalParameters: "Global parameters",
        sessionParameters: "Session parameters",
        passwordParameters: "Password parameters",
        captchaConfig: "Captcha settings"
      }
    },
    sidebar: {
      collapse: "Collapse sidebar",
      expand: "Expand sidebar"
    },
    search: {
      label: "Search menu",
      placeholder: "Search…",
      empty: "No matching menu",
      navigate: "to navigate",
      open: "to open",
      close: "to close"
    },
    signOut: "Sign out",
    mobile: {
      open: "Open navigation",
      close: "Close navigation"
    },
    overview: {
      welcome: "Welcome back, {name}",
      loading: "Loading dashboard data",
      error: "The dashboard data could not be loaded. Try again later.",
      retry: "Retry",
      trend: {
        title: "Sign-in trend",
        description: "Successful sign-ins per day",
        rangeLabel: "Time range",
        range7: "7 days",
        range30: "30 days",
        total: "Total sign-ins"
      },
      stats: {
        accounts: "Accounts",
        tenants: "Tenants",
        applications: "Applications",
        todayLogins: "Sign-ins today",
        newInRange: "{count} new in the last {days} days",
        todayLoginsHint: "Last 7 days"
      },
      successRate: {
        title: "Sign-in success rate",
        description: "Successful sign-ins within the range",
        summary: "{successes} succeeded · {failures} failed"
      },
      dailyLogins: {
        title: "Daily sign-ins",
        description: "Succeeded and failed attempts",
        success: "Succeeded",
        failure: "Failed"
      },
      methods: {
        title: "Sign-in methods",
        description: "By authentication method",
        empty: "No sign-in records yet",
        password: "Password",
        emailCode: "Email code",
        smsCode: "SMS code",
        verificationCode: "Verification code",
        feishu: "Feishu",
        dingtalk: "DingTalk",
        external: "External identity",
        other: "Other"
      },
      devices: {
        title: "Devices",
        description: "By sign-in device",
        empty: "Device information is not collected yet; it will appear once sign-in events carry a device identifier.",
        desktop: "Desktop",
        mobile: "Mobile",
        tablet: "Tablet"
      },
      applications: {
        title: "Application distribution",
        description: "Authorized users per application",
        empty: "No application authorizations yet"
      },
      recent: {
        title: "Recent sign-ins",
        description: "Latest {count} records",
        empty: "No sign-in records yet"
      }
    },
    placeholder: {
      title: "Under construction"
    },
    comingSoon: "This section is under construction and will appear once the backend APIs are connected."
  },
  login: {
    title: "Sign in",
    accountLabel: "Account",
    accountPlaceholder: "Enter your email or phone number",
    passwordLabel: "Password",
    passwordPlaceholder: "Enter your password",
    showPassword: "Show password",
    hidePassword: "Hide password",
    feishu: {
      app: "Feishu app",
      scanSuffix: " scan to sign in",
      qrLabel: "Feishu sign-in QR code",
      iconLabel: "Sign in with Feishu"
    },
    dingtalk: {
      iconLabel: "Sign in with DingTalk"
    },
    otherMethods: "Other sign-in methods",
    methodUnavailable: "This sign-in method is not available yet.",
    tabs: {
      label: "Sign-in method",
      phone: "Phone sign-in",
      account: "Account sign-in"
    },
    agreePrefix: "I have read and agree to the",
    terms: "Terms of Service",
    and: "and",
    privacy: "Privacy Policy",
    agreementRequired: "Accept the Terms of Service and Privacy Policy to continue.",
    missingFields: "Enter your account and password.",
    submit: "Sign in",
    submitting: "Signing in...",
    forgot: "Forgot password?",
    emailCode: "Email code sign-in",
    phone: {
      label: "Phone number",
      placeholder: "Enter your phone number",
      codeLabel: "Verification code",
      codePlaceholder: "Enter the code",
      requestCode: "Get code",
      resendIn: "Resend in {seconds}s",
      codeSent: "Verification code sent",
      requestFailed: "Failed to send the verification code",
      invalidPhone: "Enter a valid phone number",
      missingFields: "Enter your phone number and the verification code"
    },
    email: {
      label: "Email",
      placeholder: "Enter your email",
      codeLabel: "Verification code",
      codePlaceholder: "Enter the code",
      requestCode: "Get code",
      resendIn: "Resend in {seconds}s",
      codeSent: "Verification code sent",
      requestFailed: "Failed to send the verification code",
      invalidEmail: "Enter a valid email address",
      missingFields: "Enter your email and the verification code"
    }
  },
  forgot: {
    title: "Reset password",
    tabs: {
      label: "Reset method",
      phone: "Reset by phone",
      email: "Reset by email"
    },
    phoneLabel: "Phone number",
    phonePlaceholder: "Enter your phone number",
    emailLabel: "Email",
    emailPlaceholder: "Enter your email",
    codeLabel: "Verification code",
    codePlaceholder: "Enter the code",
    requestCode: "Get code",
    resendIn: "Resend in {seconds}s",
    codeSent: "Verification code sent",
    requestFailed: "Failed to send the verification code",
    invalidSubject: "Enter a valid phone number or email address",
    passwordLabel: "New password",
    passwordPlaceholder: "Enter a new password (at least 12 characters)",
    confirmLabel: "Confirm password",
    confirmPlaceholder: "Enter the new password again",
    mismatch: "The passwords do not match",
    missingFields: "Fill in every field",
    submit: "Reset password",
    submitting: "Resetting...",
    success: "Password reset. Sign in with the new password.",
    backToLogin: "Back to sign in"
  },
  error: {
    notFoundTitle: "Page not found",
    notFoundDescription: "The page you are looking for does not exist or has moved.",
    generalTitle: "Something went wrong",
    generalDescription: "The page failed to load. Refresh and try again.",
    backHome: "Back to home"
  }
} satisfies MessageTree;