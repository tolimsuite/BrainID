import { createI18n } from "@brainid/share-i18n";

export const i18n = createI18n({
  defaultLocale: "en-US",
  fallbackLocale: "zh-CN",
  messages: {
    "en-US": {
      login: {
        title: "Sign in",
        subtitle: "Use your BrainID account",
        loginName: "Login name",
        password: "Password",
        submit: "Sign in",
        submitting: "Signing in...",
        oauth: "Continue with OAuth 2.0",
        missingFields: "Enter your login name and password."
      },
      home: {
        title: "Signed in",
        subtitle: "Your BrainID session is active.",
        logout: "Sign out",
        loading: "Checking your session...",
        anonymous: "No active session."
      },
      callback: {
        title: "OAuth 2.0 callback",
        missingCode: "The authorization response did not include a code.",
        stateMismatch: "The authorization response did not match this browser session.",
        received: "Authorization code received. Token exchange is not wired yet."
      }
    },
    "zh-CN": {
      login: {
        title: "登录",
        subtitle: "使用 BrainID 账户",
        loginName: "登录名",
        password: "密码",
        submit: "登录",
        submitting: "登录中...",
        oauth: "使用 OAuth 2.0 继续",
        missingFields: "请输入登录名和密码。"
      },
      home: {
        title: "已登录",
        subtitle: "BrainID 会话有效。",
        logout: "退出登录",
        loading: "正在检查会话...",
        anonymous: "当前没有有效会话。"
      },
      callback: {
        title: "OAuth 2.0 回调",
        missingCode: "授权响应中没有 code。",
        stateMismatch: "授权响应与当前浏览器会话不匹配。",
        received: "已收到授权码，token 交换尚未接入。"
      }
    }
  }
});