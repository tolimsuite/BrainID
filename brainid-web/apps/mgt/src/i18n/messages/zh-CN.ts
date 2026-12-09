import type { MessageTree } from "@brainid/share-i18n";

export const zhCN = {
  app: {
    title: "BrainID 访问控制"
  },
  language: {
    switch: "切换语言"
  },
  console: {
    common: {
      close: "关闭",
      pagination: {
        total: "共 {count} 条",
        sizeLabel: "每页条数",
        size: "每页 {size} 条",
        previous: "上一页",
        next: "下一页",
        page: "第 {page} / {pages} 页"
      },
      units: {
        days: "天",
        hours: "小时",
        minutes: "分钟"
      },
      liveUsage: "实时使用率"
    },
    brandSubtitle: "统一身份与访问控制",
    breadcrumb: "访问控制",
    nav: {
      label: "控制台导航",
      groups: {
        dashboards: "看板",
        users: "用户",
        applications: "应用",
        analytics: "分析",
        oauth2: "OAuth2",
        integrations: "第三方",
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
        oauthApps: "开放应用配置",
        oauthAuthorizations: "授权记录",
        oauthAudit: "调用审计",
        integrationPlatforms: "第三方平台配置",
        integrationBindings: "绑定记录",
        integrationAuthorizations: "授权记录",
        verificationSecurity: "验证码安全",
        smsVerification: "短信验证码配置",
        emailVerification: "邮箱验证码配置",
        verificationRecords: "验证码发送记录",
        verificationTemplates: "信息模板配置",
        inboundSync: "接收推送",
        outboundSync: "向外广播",
        systemParameters: "系统参数",
        globalParameters: "全局参数",
        sessionParameters: "会话参数",
        passwordParameters: "密码参数",
        captchaConfig: "滑块验证配置"
      }
    },
    refresh: {
      label: "刷新频率",
      off: "不刷新"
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
      title: "仪表盘",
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
    security: {
      title: "安全看板",
      loading: "正在加载安全数据",
      error: "安全看板数据加载失败，请稍后重试。",
      retry: "重试",
      stats: {
        failures: "失败登录",
        todayFailures: "今日失败"
      },
      trend: {
        title: "失败登录趋势",
        description: "每日登录失败次数",
        rangeLabel: "时间范围",
        range7: "7 天",
        range30: "30 天",
        total: "失败总数"
      },
      reasons: {
        title: "失败原因分布",
        description: "按失败原因统计",
        empty: "暂无失败记录"
      },
      events: {
        title: "安全事件",
        description: "密码重置、账号停用、权限变更等",
        empty: "暂无安全事件"
      },
      recent: {
        title: "最近失败记录",
        description: "最新 {count} 条记录",
        empty: "暂无失败记录",
        unknownAccount: "未知账号"
      },
      topAccounts: {
        title: "失败账号 Top 5",
        description: "按失败次数排序",
        empty: "暂无失败账号"
      },
      reasonLabels: {
        invalidCredentials: "凭证错误",
        accountDisabled: "账号已停用",
        unlinked: "未绑定身份",
        codeSubjectNotBound: "验证码主体未绑定",
        absent: "验证码缺失",
        expired: "验证码已过期",
        mismatch: "验证码错误",
        attemptsExhausted: "验证码尝试次数耗尽",
        subjectNotBound: "主体未绑定",
        other: "其他原因"
      },
      eventLabels: {
        passwordResetSucceeded: "密码重置成功",
        passwordResetFailed: "密码重置失败",
        accountDisabled: "账号停用",
        permissionChanged: "权限变更",
        identityLinked: "身份绑定",
        tokenRevoked: "令牌撤销"
      }
    },
    host: {
      title: "主机看板",
      loading: "正在加载主机数据",
      error: "主机数据加载失败，请稍后重试。",
      retry: "重试",
      metrics: {
        processUptime: "进程已运行",
        systemProcesses: "系统进程",
        availableMemory: "可用内存",
        availableDisk: "可用磁盘",
        diskReadWrite: "磁盘读写",
        networkTraffic: "进出流量"
      },
      gauge: {
        current: "实时使用率"
      },
      cpu: {
        title: "CPU",
        summary: "用户 {user} · 系统 {system} · 等待 {wait} · 进程 {process}"
      },
      memory: {
        title: "内存",
        used: "已用 {used} / {total}"
      },
      disk: {
        title: "主磁盘",
        used: "已用 {used} / {total}"
      },
      jvmHeap: {
        title: "JVM 堆",
        used: "已用 {used} / {max}"
      },
      info: {
        title: "主机信息",
        hostname: "主机名",
        os: "操作系统",
        kernel: "系统版本",
        arch: "系统架构",
        cpuModel: "CPU 型号",
        logicalCores: "逻辑核",
        physicalCores: "物理核",
        physicalMemory: "物理内存",
        usedMemory: "已用内存",
        swapTotal: "交换总量",
        swapUsed: "交换已用",
        diskUsed: "磁盘已用",
        database: "数据库",
        databaseValue: "活跃 {active} · 空闲 {idle} · 最大 {max}",
        javaVersion: "Java 版本",
        vmName: "虚拟机",
        jvmStartTime: "JVM 启动时间",
        heapUsed: "堆已用",
        heapMax: "堆最大",
        nonHeapUsed: "非堆已用",
        metaspace: "元空间",
        threads: "当前线程",
        daemonThreads: "守护线程",
        gcCount: "GC 次数",
        gcTime: "GC 耗时",
        loadedClasses: "已加载类",
        redisMemory: "Redis 内存",
        redisHitRate: "缓存命中率",
        unknown: "—"
      },
      trends: {
        empty: "暂无采样数据",
        minutes: "近 60 分钟",
        cpu: "CPU 使用率",
        memory: "内存使用率",
        network: "进出流量",
        inbound: "入站",
        outbound: "出站"
      }
    },
    redis: {
      title: "Redis 看板",
      loading: "正在加载 Redis 数据",
      error: "Redis 数据加载失败，请稍后重试。",
      retry: "重试",
      metrics: {
        uptime: "启动时间",
        keys: "键值总数",
        hits: "命中次数",
        peakMemory: "内存峰值",
        datasetPercent: "数据内存占比",
        totalConnections: "累计连接数"
      },
      memory: {
        title: "内存",
        unlimited: "内存·未限制",
        caption: "总可用内存 {total}",
        captionLimited: "已用 {used} / 最大 {max}"
      },
      frag: {
        title: "碎片率",
        caption: "已用 {used} · 峰值 {peak} · RSS {rss}"
      },
      hitRate: {
        title: "命中率",
        caption: "累计查询 {lookups} · 命中 {hits}"
      },
      connections: {
        title: "连接数",
        caption: "最大连接数 {max}"
      },
      commands: {
        title: "命令统计",
        description: "按调用次数",
        center: "调用",
        total: "总调用次数 {count}",
        empty: "暂无命令数据",
        other: "其他"
      },
      trends: {
        empty: "暂无采样数据",
        hours: "近 3 小时",
        qps: "平均 QPS",
        lookups: "查找次数",
        network: "进出流量",
        inbound: "入站",
        outbound: "出站"
      }
    },
    redisKeys: {
      title: "Redis 键值",
      properties: {
        title: "Redis 属性",
        refresh: "刷新",
        version: "版本",
        role: "角色",
        mode: "运行模式",
        uptime: "启动时间",
        keys: "键值总数",
        hits: "命中次数",
        misses: "未命中次数",
        expired: "累计过期键",
        usedMemory: "已用内存",
        peakMemory: "内存峰值",
        maxMemory: "最大内存",
        unlimited: "未限制",
        fragmentation: "碎片率",
        policy: "内存策略",
        clients: "连接数",
        rdb: "RDB",
        aof: "AOF",
        aofOn: "开启",
        aofOff: "关闭",
        aofStatus: "{state} · 上次写入 {status}"
      },
      warning: "错误修改 Redis 键值有造成系统不可用的风险，请只在十分必要时再进行修改操作",
      search: {
        label: "搜索键值",
        fuzzyPlaceholder: "手输：模糊搜索",
        exactPlaceholder: "手输：精确键名",
        submit: "查询",
        add: "添加",
        batchDelete: "批量删除",
        toExact: "切换为精确搜索",
        toFuzzy: "切换为模糊搜索"
      },
      columns: {
        select: "选择",
        key: "键",
        type: "类型",
        value: "值",
        ttl: "TTL（秒）",
        actions: "操作"
      },
      load: "点击加载",
      loadingValue: "加载中…",
      actions: {
        query: "查询",
        editValue: "修改值",
        editTtl: "修改TTL",
        delete: "删除"
      },
      ttl: {
        permanent: "永久",
        missing: "已过期"
      },
      types: {
        string: "字符串",
        hash: "哈希",
        list: "列表",
        set: "集合",
        zset: "有序集合",
        none: "不存在",
        other: "其他"
      },
      loading: "正在查询…",
      error: "键值查询失败，请稍后重试。",
      empty: "没有匹配的键，试试调整匹配模式。",
      loadMore: "加载更多",
      resultCount: "共 {count} 个键",
      dialogs: {
        addTitle: "添加键值",
        valueTitle: "修改值",
        ttlTitle: "修改 TTL",
        deleteTitle: "删除键",
        batchDeleteTitle: "批量删除",
        keyLabel: "键名",
        keyPlaceholder: "输入键名",
        valueLabel: "值",
        valuePlaceholder: "输入字符串值",
        ttlLabel: "TTL（秒，留空或 -1 为永久）",
        ttlPlaceholder: "例如 3600",
        keyRequired: "请输入键名",
        ttlInvalid: "请输入有效的 TTL 秒数",
        deleteMessage: "确定删除键「{key}」吗？该操作不可恢复。",
        batchDeleteMessage: "确定删除选中的 {count} 个键吗？该操作不可恢复。",
        confirm: "确定",
        cancel: "取消",
        emptyValue: "（空值）"
      },
      messages: {
        created: "键已创建",
        valueUpdated: "值已更新",
        ttlUpdated: "TTL 已更新",
        deleted: "键已删除",
        batchDeleted: "已删除 {count} 个键",
        failure: "操作失败，请稍后重试。"
      }
    },
    apiRequests: {
      title: "API 请求看板",
      loading: "正在加载 API 请求数据",
      error: "API 请求数据加载失败，请稍后重试。",
      retry: "重试",
      units: {
        requests: "次",
        seconds: "秒",
        millis: "毫秒",
        count: "个"
      },
      metrics: {
        today: "今日请求",
        month: "本月请求",
        total: "总计请求",
        totalDuration: "总耗时",
        averageDuration: "平均耗时",
        slow: "慢请求"
      },
      ranges: {
        label: "时间范围",
        today: "今天",
        "7d": "近7天",
        "30d": "近30天",
        "1y": "近1年",
        all: "全部"
      },
      map: {
        title: "访问来源",
        scopeLabel: "地图范围",
        china: "国内地图",
        world: "全球地图",
        ariaLabel: "API 请求来源地图",
        southSea: "南海诸岛"
      },
      ranking: {
        provinceTitle: "省排行榜",
        countryTitle: "国家排行榜",
        description: "按请求次数排序",
        empty: "暂无请求记录",
        unlocated: "未定位",
        overseas: "境外"
      },
      trend: {
        title: "API 访问走势图",
        empty: "暂无请求记录",
        descriptions: {
          hour: "按小时统计请求量",
          day: "按天统计请求量",
          month: "按月统计请求量"
        }
      },
      topPaths: {
        title: "高频调用 top 10",
        description: "按请求次数排序",
        empty: "暂无接口调用"
      },
      duration: {
        title: "耗时分布对比",
        description: "按请求耗时统计",
        center: "请求",
        empty: "暂无耗时数据",
        buckets: {
          lt100: "<100ms",
          "100to500": "100–500ms",
          "500to1000": "500–1000ms",
          gte1000: "≥1000ms"
        }
      }
    },
    apiRequestMonitor: {
      title: "API 请求监控",
      loading: "正在加载请求记录",
      error: "请求记录加载失败，请稍后重试。",
      retry: "重试",
      search: {
        title: "检索参数",
        requestId: "请求 ID",
        requestIdPlaceholder: "精确定位",
        ip: "请求 IP",
        ipPlaceholder: "IP 筛选",
        path: "请求 API",
        pathPlaceholder: "API 接口筛选",
        token: "携带Token",
        tokenPlaceholder: "定向跟踪 Token",
        userId: "UserId",
        userIdPlaceholder: "定向跟踪用户",
        adminId: "AdminId",
        adminIdPlaceholder: "定向跟踪用户",
        time: "请求时间",
        from: "开始日期",
        to: "至",
        toDate: "结束日期",
        status: "Res状态码",
        statusPlaceholder: "状态码筛选",
        sort: "综合排序",
        sort_default: "默认",
        sort_time: "请求时间",
        sort_duration: "请求耗时",
        submit: "查询"
      },
      actions: {
        copyAll: "复制全部",
        batchDelete: "批量删除",
        rangeDelete: "范围删除",
        export: "导出",
        statistics: "统计数据",
        reset: "重置",
        detail: "详情",
        copy: "复制",
        delete: "删除"
      },
      table: {
        caption: "请求记录",
        selectAll: "全选",
        select: "选择",
        requestId: "请求 ID",
        request: "请求接口",
        response: "请求返回",
        account: "请求账号",
        address: "请求 IP / 归属地",
        time: "请求时间",
        actions: "操作",
        ip: "IP地址",
        region: "归属地",
        start: "开始",
        end: "结束",
        empty: "没有匹配的请求记录",
        loading: "正在加载请求记录",
        total: "共 {count} 条",
        selected: "已选 {count} 条"
      },
      status: {
        preflight: "OPTIONS 预检请求，不做处理"
      },
      detail: {
        title: "请求详情",
        requestBody: "请求参数",
        responseBody: "返回结果",
        durationLabel: "耗时",
        duration: "{value} 毫秒",
        copy: "复制"
      },
      confirm: {
        deleteTitle: "删除请求记录",
        deleteMessage: "确定删除选中的 {count} 条请求记录吗？该操作不可恢复。",
        rangeTitle: "按条件删除",
        rangeMessage: "确定按当前筛选条件删除请求记录吗？该操作不可恢复。",
        confirm: "确定删除",
        cancel: "取消"
      },
      pagination: {
        total: "共 {count} 条",
        sizeLabel: "每页条数",
        size: "每页 {size} 条",
        previous: "上一页",
        next: "下一页",
        page: "第 {page} / {pages} 页"
      },
      messages: {
        copied: "已复制 {count} 条记录",
        copyFailed: "复制失败，请检查浏览器剪贴板权限。",
        deleted: "已删除 {count} 条请求记录",
        deleteFailed: "删除失败，请稍后重试。",
        exportFailed: "导出失败，请稍后重试。",
        invalidRequestId: "请求 ID 必须为数字",
        invalidStatus: "状态码必须为 100-599 的数字",
        invalidRange: "开始日期不能晚于结束日期",
        rangeFilterRequired: "请先设置至少一个筛选条件"
      }
    },
    thirdParty: {
      platforms: {
        loadFailed: "第三方平台配置加载失败，请稍后重试。"
      },
      pageTitle: "第三方平台配置",
      tabs: {
        label: "第三方平台",
        overview: "全局速览",
        feishu: "飞书",
        dingtalk: "钉钉"
      },
      purpose: {
        label: "配置类型",
        login: "登录",
        sync: "通讯录同步"
      },
      header: {
        feishu: {
          description: "填写在飞书开放平台创建的企业自建应用参数（App ID / App Secret）。用户通过飞书授权后，将在平台中心完成登录或账号绑定。",
          syncDescription: "配置飞书通讯录同步凭据、根部门与同步周期。"
        },
        dingtalk: {
          description: "填写在钉钉开放平台创建的企业内部应用参数（Client ID / Client Secret）。用户通过钉钉授权后，将在平台中心完成登录或账号绑定。",
          syncDescription: "配置钉钉通讯录同步凭据、根部门与同步周期。"
        }
      },
      open: {
        feishu: "开放飞书登录",
        dingtalk: "开放钉钉登录",
        hint: "平台中心登录页将",
        suffixLogin: "登录入口",
        suffixSync: "通讯录同步",
        yes: "开放",
        no: "不开放"
      },
      fields: {
        authEndpoint: "授权端点",
        authEndpointHint: "此授权地址由平台官方提供，不可自定义",
        appId: "App ID",
        appIdHint: "应用 ID：飞书开放平台 → [你的应用] → 基础信息 → 凭证与基础信息 → 应用凭证 → App ID",
        clientId: "Client ID",
        clientIdHint: "应用 ID：钉钉开放平台 → 应用开发 → [你的应用] → 基础信息 → 凭证与基础信息（页面亦标注原 AppKey / SuiteKey）",
        secret: "App Secret",
        secretSaved: "已配置，留空保持不变",
        secretHint: "应用密钥：飞书开放平台 → [你的应用] → 基础信息 → 凭证与基础信息 → 应用凭证 → App Secret",
        clientSecret: "Client Secret",
        clientSecretHint: "应用密钥：钉钉开放平台 → 应用开发 → [你的应用] → 基础信息 → 凭证与基础信息（页面亦标注原 AppSecret / SuiteSecret）",
        corpId: "CorpId",
        agentId: "AgentId",
        redirects: "授权重定向地址",
        redirectsHintFeishu: "请在飞书开发者后台该应用的「安全设置 → 重定向 URL」中完整添加上述地址；否则将可能无法完成授权重定向流程。",
        redirectsHintDingtalk: "请在钉钉开发者后台该应用的「开发配置 → 安全设置 → 回调域名」中填写平台中心域名（不含路径），并开通「通讯录个人信息读权限」；否则将可能无法完成授权重定向流程。"
      },
      sync: {
        rootDeptId: "根部门 ID",
        schedule: "同步周期",
        schedulePlaceholder: "例如 0 0 * * * *"
      },
      save: "保存",
      saved: "第三方配置已保存",
      saveFailed: "保存失败，请稍后重试。",
      appIdRequired: "请输入 App ID",
      test: "测试连接",
      testing: "测试中…",
      testOk: "连接成功",
      testFailed: "连接失败",
      testNeedsSave: "请先保存配置",
      copy: "复制",
      copied: "已复制",
      copyFailed: "复制失败",
      overview: {
        dragHint: "拖动 logo 图标调整登录页展示顺序；保存配置后生效",
        error: "全局配置加载失败，请稍后重试。",
        retry: "重试",
        title: "全局速览",
        description: "集中管理各第三方平台的开放状态与登录图标展示顺序，保存后同步生效于平台中心登录页及后台相关 Tab。",
        platformSwitches: "第三方平台开关：",
        previewOrder: "图标展示顺序调整："
      }
    },
    userGroups: {
      title: "用户组（{count}个）",
      filters: {
        name: "组名称",
        namePlaceholder: "请输入组名称",
        code: "组编码",
        codePlaceholder: "请输入组编码",
        status: "组状态",
        statusAll: "不限",
        statusNormal: "正常",
        statusDisabled: "停用",
        search: "查询"
      },
      actions: {
        add: "添加",
        export: "导出",
        batchDelete: "批量删除",
        batchLogout: "批量注销登录",
        reset: "重置"
      },
      table: {
        drag: "拖拽排序",
        name: "组名称",
        code: "组编码",
        status: "状态",
        memberCount: "用户数",
        actions: "操作",
        detail: "详细",
        edit: "修改",
        delete: "删除",
        empty: "暂无用户组",
        loading: "正在加载用户组…",
        loadFailed: "用户组加载失败，请稍后重试。",
        retry: "重试",
        people: "{count} 人",
        selectAll: "全选用户组"
      },
      detail: {
        title: "用户组详情",
        name: "组名称",
        code: "组编码",
        status: "状态",
        memberCount: "用户数",
        createdAt: "创建时间",
        updatedAt: "更新时间",
        members: "组成员",
        loginName: "登录名",
        displayName: "用户名称",
        noMembers: "暂无组成员",
        close: "关闭",
        loadFailed: "用户组详情加载失败，请稍后重试。"
      },
      form: {
        createTitle: "添加用户组",
        editTitle: "修改用户组",
        name: "组名称",
        namePlaceholder: "请输入组名称",
        code: "组编码",
        codePlaceholder: "请输入组编码",
        status: "组状态",
        save: "保存",
        saving: "保存中…",
        cancel: "取消",
        created: "用户组已创建",
        updated: "用户组已更新",
        failed: "保存失败，请稍后重试。",
        nameRequired: "请输入组名称",
        codeRequired: "请输入组编码",
        invalidCode: "组编码需为 1-64 位字母、数字、_ 或 -"
      },
      confirm: {
        deleteTitle: "删除用户组",
        deleteMessage: "确定删除「{name}」吗？该操作不可恢复。",
        batchDeleteTitle: "批量删除用户组",
        batchDeleteMessage: "确定删除选中的 {count} 个用户组吗？该操作不可恢复。",
        logoutTitle: "批量注销登录",
        logoutMessage: "确定注销选中用户组内所有成员的登录状态吗？",
        confirm: "确定删除",
        logoutConfirm: "确定注销",
        cancel: "取消"
      },
      messages: {
        deleted: "用户组已删除",
        deleteFailed: "删除失败，请稍后重试。",
        exported: "导出成功",
        exportFailed: "导出失败，请稍后重试。",
        reorderFailed: "排序保存失败，请稍后重试。",
        logoutDone: "已注销 {count} 个账号的登录状态",
        logoutFailed: "注销登录失败，请稍后重试。",
        selectRequired: "请先选择用户组"
      }
    },
    users: {
      title: "用户列表",
      filters: {
        id: "用户 ID",
        idPlaceholder: "请输入用户 ID",
        name: "用户名称",
        namePlaceholder: "请输入用户名称",
        phone: "手机号码",
        phonePlaceholder: "请输入手机号码",
        email: "用户邮箱",
        emailPlaceholder: "请输入用户邮箱",
        search: "查询",
        status: "账号状态",
        statusAll: "不限",
        statusActive: "正常",
        statusDisabled: "禁用",
        source: "账号来源",
        sourceAll: "不限",
        sourceBackend: "后台添加",
        sourceSync: "用户同步",
        departmentScope: "部门查询时",
        scopeSubtree: "包含子部门",
        scopeOwn: "仅本部门",
        sort: "综合排序",
        sortRecentCreated: "最近注册",
        sortRecentLogin: "最近登录",
        sortLoginCount: "登录次数"
      },
      organizations: {
        title: "组织",
        searchPlaceholder: "搜索组织",
        all: "全部组织",
        none: "无组织",
        empty: "暂无组织",
        disabledSuffix: "（停用）"
      },
      actions: {
        add: "添加",
        export: "导出",
        batchDelete: "批量删除",
        batchLogout: "批量注销登录",
        logoutAll: "注销全部登录用户",
        reset: "重置"
      },
      table: {
        caption: "用户列表",
        id: "用户 ID",
        source: "账号来源",
        name: "用户名称",
        bindings: "绑定信息",
        organizations: "所属组织",
        actions: "操作",
        detail: "详细",
        view: "查看",
        edit: "修改",
        delete: "删除",
        loginRecords: "登录记录",
        thirdPartyBindings: "第三方绑定",
        editProfile: "改资料",
        changePassword: "改密码",
        empty: "暂无用户数据",
        loading: "正在加载用户…",
        loadFailed: "用户数据加载失败，请稍后重试。",
        retry: "重试",
        unbound: "未绑定",
        noOrganizations: "无",
        selectAll: "全选用户"
      },
      recycle: {
        title: "用户回收站",
        actions: {
          batchRestore: "批量恢复",
          batchPurge: "批量彻底删除"
        },
        table: {
          restore: "恢复",
          purge: "彻底删除"
        },
        confirm: {
          restoreTitle: "恢复用户",
          restoreMessage: "确定恢复用户「{name}」吗？恢复后账号状态为正常。",
          batchRestoreTitle: "批量恢复用户",
          batchRestoreMessage: "确定恢复选中的 {count} 个用户吗？",
          purgeTitle: "彻底删除用户",
          purgeMessage: "确定彻底删除用户「{name}」吗？该操作不可恢复。",
          batchPurgeTitle: "批量彻底删除用户",
          batchPurgeMessage: "确定彻底删除选中的 {count} 个用户吗？该操作不可恢复。",
          confirm: "确定",
          cancel: "取消"
        },
        messages: {
          restored: "用户已恢复",
          restoreFailed: "恢复失败，请稍后重试。",
          purged: "用户已彻底删除",
          purgeFailed: "彻底删除失败，请稍后重试。"
        }
      },
      detail: {
        title: "用户详情",
        basic: "基础资料",
        loginName: "登录名",
        createdAt: "创建时间",
        lastLoginAt: "最近登录",
        loginCount: "登录次数",
        bindings: "第三方平台绑定",
        recentLogins: "最近登录",
        noLogins: "暂无登录记录",
        close: "关闭",
        loadFailed: "用户详情加载失败，请稍后重试。",
        bound: "已绑定",
        loginSuccess: "登录成功",
        loginFailed: "登录失败"
      },
      form: {
        createTitle: "添加用户",
        editTitle: "修改资料",
        passwordTitle: "修改密码",
        loginName: "登录名",
        loginNamePlaceholder: "请输入登录名",
        displayName: "用户名称",
        displayNamePlaceholder: "请输入用户名称",
        password: "密码",
        passwordPlaceholder: "至少 12 位",
        newPassword: "新密码",
        newPasswordPlaceholder: "至少 12 位",
        save: "保存",
        saving: "保存中…",
        cancel: "取消",
        created: "用户已创建",
        updated: "资料已更新",
        passwordUpdated: "密码已更新",
        failed: "保存失败，请稍后重试。",
        loginNameRequired: "请输入登录名",
        displayNameRequired: "请输入用户名称",
        passwordRequired: "请输入密码"
      },
      confirm: {
        deleteTitle: "删除用户",
        deleteMessage: "确定删除用户「{name}」吗？该账号将被禁用并注销登录，操作不可恢复。",
        batchDeleteTitle: "批量删除用户",
        batchDeleteMessage: "确定删除选中的 {count} 个用户吗？操作不可恢复。",
        logoutTitle: "批量注销登录",
        logoutMessage: "确定注销选中用户的登录状态吗？",
        logoutAllTitle: "注销全部登录用户",
        logoutAllMessage: "确定注销所有用户的登录状态吗？",
        confirm: "确定",
        cancel: "取消",
        logoutConfirm: "确定注销"
      },
      messages: {
        deleted: "用户已删除",
        deleteFailed: "删除失败，请稍后重试。",
        exported: "导出成功",
        exportFailed: "导出失败，请稍后重试。",
        logoutDone: "已注销 {count} 个账号的登录状态",
        logoutFailed: "注销失败，请稍后重试。",
        selectRequired: "请先选择用户",
        invalidId: "用户 ID 必须为数字"
      }
    },
    applications: {
      title: "应用列表",
      filters: {
        id: "应用 ID",
        idPlaceholder: "请输入应用 ID",
        clientId: "应用编号",
        clientIdPlaceholder: "请输入应用编号",
        name: "应用名称",
        namePlaceholder: "请输入应用名称",
        status: "应用状态",
        statusAll: "不限",
        statusActive: "启用",
        statusDisabled: "禁用",
        visibility: "是否公开",
        visibilityAll: "不限",
        visibilityPublic: "公开",
        visibilityPrivate: "私有",
        push: "接收推送",
        pushAll: "不限",
        pushYes: "接收消息推送",
        pushNo: "不接收",
        sort: "综合排序",
        sortDefault: "默认",
        sortLatest: "最新添加",
        sortEarliest: "最早添加",
        sortStatus: "应用状态",
        sortVisibility: "是否公开",
        search: "查询"
      },
      actions: {
        add: "添加",
        export: "导出",
        batchDelete: "批量删除",
        clearCache: "清除所有应用缓存",
        reset: "重置"
      },
      table: {
        id: "应用 ID",
        clientId: "应用编号",
        name: "应用名称",
        intro: "应用介绍",
        redirects: "允许授权的 url",
        status: "应用状态",
        actions: "操作",
        view: "查看",
        edit: "修改",
        delete: "删除",
        enabled: "启用",
        disabled: "禁用",
        empty: "暂无应用",
        loading: "正在加载应用…",
        loadFailed: "应用列表加载失败，请稍后重试。",
        retry: "重试",
        selectAll: "全选应用"
      },
      form: {
        createTitle: "添加一个应用",
        editTitle: "修改应用",
        id: "应用 ID",
        clientId: "应用编号",
        clientIdPlaceholder: "例如：ssp-client3",
        name: "应用名称",
        logo: "应用图标",
        logoUpload: "上传",
        logoHint: "支持 PNG/JPG，建议 1:1，大小不超过 300KB",
        intro: "应用介绍",
        secret: "应用密钥",
        secretPlaceholder: "请输入应用密钥",
        secretSaved: "已配置，留空保持不变",
        random: "随机生成",
        homeUrl: "主页地址",
        oneKeyLoginUrl: "一键登录地址",
        oneKeyLoginHint: "用于在平台中心点击跳转到子平台时完成自动登录",
        redirects: "允许授权的 url",
        addRedirect: "添加",
        removeRedirect: "删除",
        redirectHint: "只能在末尾，且前一位必须是 / 或 :，如 http://127.0.0.1:*、https://a.com/*",
        status: "应用状态",
        statusHint: "应用启用时允许用户登录，禁用时无法登录",
        visibility: "是否公开",
        publicApp: "公开应用",
        privateApp: "私有应用",
        visibilityHint: "公开应用默认所有用户可登录，私有应用只有被授权的用户才可以登录",
        receivePush: "是否接收推送",
        pushYes: "接收消息推送",
        pushNo: "不接收",
        pushHint: "使用模式三对接的应用必须依托“接收消息推送”才可以完成单点注销服务",
        pushUrl: "消息推送地址",
        pushLogout: "单点注销推送",
        pushLogoutLabel: "接收包括[单点注销]在内的所有类型消息推送",
        directTicket: "直签 Ticket 权限",
        directTicketLabel: "允许此应用直签 ticket 授权码（常用于 APP、小程序等非浏览器环境）",
        proxyCaptcha: "代签滑块令牌权限",
        proxyCaptchaLabel: "允许此应用代替认证中心端签发滑块验证令牌（请只对高信任应用下放此权限）",
        save: "确定",
        saving: "保存中…",
        cancel: "取消",
        required: "请填写必填项",
        invalidCode: "应用编号需为 2-64 位小写字母、数字或 . _ -，且以字母开头",
        redirectRequired: "请至少填写一个允许授权的 url",
        secretRequired: "请输入应用密钥",
        pushUrlRequired: "接收消息推送时必须填写推送地址",
        logoTooLarge: "图标不能超过 300KB",
        logoInvalid: "请选择图片文件",
        logoRequired: "请上传应用图标",
        created: "应用已创建",
        updated: "应用已更新",
        failed: "保存失败，请稍后重试。"
      },
      detail: {
        title: "应用详情",
        basic: "基础信息",
        authorization: "授权信息",
        id: "应用 ID",
        clientId: "应用编号",
        name: "应用名称",
        intro: "应用介绍",
        status: "应用状态",
        visibility: "是否公开",
        createdAt: "创建时间",
        secret: "应用密钥",
        secretConfigured: "已配置（不可回显）",
        homeUrl: "主页地址",
        redirects: "允许授权 URL",
        oneKeyLoginUrl: "一键登录地址",
        push: "消息推送",
        pushUrl: "消息推送地址",
        enabled: "具有",
        disabled: "不具有",
        directTicket: "直签 Ticket 权限",
        proxyCaptcha: "代签滑块令牌权限",
        close: "关闭",
        loadFailed: "应用详情加载失败，请稍后重试。"
      },
      confirm: {
        deleteTitle: "删除应用",
        deleteMessage: "确定删除应用「{name}」吗？该操作不可恢复。",
        batchDeleteTitle: "批量删除应用",
        batchDeleteMessage: "确定删除选中的 {count} 个应用吗？该操作不可恢复。",
        confirm: "确定删除",
        cancel: "取消"
      },
      messages: {
        deleted: "应用已删除",
        deleteFailed: "删除失败，请稍后重试。",
        exported: "导出成功",
        exportFailed: "导出失败，请稍后重试。",
        cacheCleared: "应用缓存已清除",
        cacheClearFailed: "清除缓存失败，请稍后重试。",
        statusUpdated: "应用状态已更新",
        statusFailed: "状态更新失败，请稍后重试。",
        invalidId: "应用 ID 必须为数字"
      }
    },
    accessControl: {
      title: "访问控制",
      application: "选择应用",
      applicationPlaceholder: "请选择应用",
      selectApplicationHint: "请先选择一个应用后再配置访问控制。",
      publicHint: "公开应用默认所有用户可登录；授权名单仅在私有应用登录时生效。",
      tabs: {
        organizations: "组织",
        users: "用户",
        groups: "用户组"
      },
      actions: {
        edit: "编辑授权对象",
        remove: "移除"
      },
      table: {
        name: "名称",
        secondary: "标识",
        actions: "操作",
        empty: "暂无授权对象"
      },
      summary: "已授权 {count} 个",
      picker: {
        titleOrganizations: "选择授权组织",
        titleUsers: "选择授权用户",
        titleGroups: "选择授权用户组",
        searchPlaceholder: "搜索",
        empty: "没有可选项",
        confirm: "确定",
        cancel: "取消"
      },
      messages: {
        saved: "授权已更新",
        saveFailed: "授权更新失败，请稍后重试。",
        loadFailed: "访问控制数据加载失败，请稍后重试。"
      }
    },
    openPlatform: {
      settings: {
        title: "开放应用配置",
        save: "保存",
        fields: {
          showInPlatformCenter: "平台中心显示视图",
          show: "显示",
          hide: "不显示",
          showHint: "“所有开放应用”的视图",
          applicationQuota: "第三方应用申请数量",
          quotaPrefix: "同一账号主体最多可申请",
          quotaSuffix: "个第三方应用",
          qualification: "第三方应用申请资质",
          qualificationRequired: "必填",
          qualificationOptional: "不必填",
          qualificationHint: "资质信息",
          qualificationPrompt: "第三方应用资质信息提示语",
          qualificationPromptPlaceholder: "请阐述申请开放应用的业务需求，以及上传营业执照信息",
          qualificationPromptHint: "在第三方申请应用时的提示文字，提示第三方应该上传哪些资质材料，以便管理员后台审核",
          reviewPolicy: "第三方应用审核策略",
          autoApprove: "自动审核通过",
          manualReview: "人工审核",
          autoReject: "自动审核不通过",
          rejectionMessage: "自动审核不通过的提示信息",
          rejectionMessagePlaceholder: "提交材料资质不全，请补全企业资质信息",
          rejectionMessageHint: "用户将从站内信收到此信息，得知应用审核不通过的消息通知",
          refreshTokenStrategy: "Refresh-Token 策略",
          rotate: "每次构建新的刷新令牌",
          reuse: "每次沿用旧刷新令牌",
          refreshTokenHint: "单个 Refresh-Token 过期后将需要用户重新授权",
          accessTokenTtlSeconds: "Access-Token 时效",
          refreshTokenTtlSeconds: "Refresh-Token 时效",
          clientTokenTtlSeconds: "Client-Token 时效",
          lowerClientTokenTtlSeconds: "Lower-Client-Token 时效",
          ttlHint: "第三方应用，默认 {name} 时效为：",
          seconds: "秒"
        },
        messages: {
          saved: "开放应用配置已保存",
          saveFailed: "保存失败，请稍后重试。",
          loadFailed: "配置加载失败，请稍后重试。",
          invalidQuota: "申请数量需为 1-1000 的整数",
          invalidTtl: "时效需为 60-31536000 秒"
        }
      },
      authorizations: {
        title: "授权记录",
        count: "共 {count} 条授权记录",
        filters: {
          application: "应用",
          applicationAll: "全部应用",
          keyword: "关键字",
          keywordPlaceholder: "搜索账号或应用",
          grantType: "授权类型"
        },
        grants: {
          authorizationCode: "授权码",
          clientCredentials: "客户端凭证",
          refreshToken: "刷新令牌",
          deviceCode: "设备码"
        },
        table: {
          application: "应用",
          principal: "授权用户",
          grantType: "授权类型",
          scopes: "授权范围",
          issuedAt: "签发时间",
          accessExpiresAt: "Access Token 过期",
          actions: "操作",
          empty: "暂无授权记录"
        },
        status: {
          active: "生效中",
          expired: "已过期"
        },
        actions: {
          revoke: "撤销"
        },
        confirm: {
          title: "撤销授权",
          message: "确定撤销“{name}”的授权吗？撤销后该用户需要重新授权。",
          confirm: "撤销",
          cancel: "取消"
        },
        messages: {
          revoked: "已撤销 {count} 条授权",
          revokeFailed: "撤销授权失败，请稍后重试。",
          loadFailed: "授权记录加载失败，请稍后重试。"
        }
      }
    },
    integrationBindings: {
      title: "绑定记录",
      count: "共 {count} 条绑定记录",
      filters: {
        provider: "平台",
        keywordPlaceholder: "搜索账号或第三方账号 ID"
      },
      table: {
        account: "账号",
        provider: "平台",
        externalId: "第三方账号 ID",
        boundAt: "绑定时间",
        updatedAt: "更新时间",
        empty: "暂无绑定记录"
      },
      messages: {
        loadFailed: "绑定记录加载失败，请稍后重试。"
      }
    },
    integrationAuthorizations: {
      title: "授权记录",
      count: "共 {count} 条授权记录",
      unlinked: "未绑定身份",
      filters: {
        provider: "平台",
        outcome: "结果",
        keywordPlaceholder: "搜索账号"
      },
      table: {
        account: "账号",
        provider: "平台",
        reason: "原因",
        empty: "暂无授权记录"
      },
      messages: {
        loadFailed: "授权记录加载失败，请稍后重试。"
      }
    },
    verificationSecurity: {
      title: "验证码安全",
      save: "保存",
      tabs: {
        antiAbuse: "防刷参数"
      },
      fields: {
        ipDailyLimit: "IP 防刷",
        ipPrefix: "同一 IP 24 小时内最多发送",
        ipSuffix: "条验证码",
        ipHint: "按 24 小时滚动计算。短信和邮件一起计数",
        smsDailyLimit: "短信防刷",
        smsPrefix: "同一手机号 24 小时内最多发送",
        smsSuffix: "条验证码",
        smsHint: "只计短信，按 24 小时滚动",
        emailDailyLimit: "邮箱防刷",
        emailPrefix: "同一邮箱 24 小时内最多发送",
        emailSuffix: "条验证码",
        emailHint: "只计邮件，按 24 小时滚动",
        sendIntervalSeconds: "发送间隔",
        intervalPrefix: "一个客户端发送验证码后，需要等待",
        intervalSuffix: "秒后才能发送下一个",
        codeTtlSeconds: "有效时长",
        ttlPrefix: "一个验证码的有效时长为：",
        ttlSuffix: "秒",
        ttlHint: "单位是秒。超过后该验证码不能再使用",
        maxAttempts: "错误次数",
        attemptsPrefix: "一个验证码的最多可尝试",
        attemptsSuffix: "次",
        attemptsHint: "错误次数用尽后，该验证码失效，需要重新发送"
      },
      messages: {
        saved: "验证码安全配置已保存",
        saveFailed: "保存失败，请稍后重试。",
        loadFailed: "配置加载失败，请稍后重试。",
        invalidFields: "请检查输入参数，超出允许范围"
      }
    },
    verificationChannels: {
      save: "保存",
      secretPlaceholder: "已配置，留空保持不变",
      userAuthorization: "用户授权",
      sections: {
        ram: "RAM 凭证配置",
        accessKeys: "访问密钥配置",
        business: "业务配置"
      },
      test: {
        label: "测试发送",
        action: "测试发送",
        hint: "测试之前需要先保存已填写的配置信息"
      },
      messages: {
        saved: "配置已保存",
        saveFailed: "保存失败，请稍后重试。",
        loadFailed: "配置加载失败，请稍后重试。",
        invalid: "请检查必填项与密钥是否填写完整",
        testPassed: "配置校验通过",
        testFailed: "配置校验未通过，请检查配置"
      }
    },
    verificationSms: {
      title: "短信验证码配置",
      tabs: {
        general: "通用配置",
        aliyun: "阿里云 SMS",
        tencent: "腾讯云 SMS"
      },
      general: {
        bannerTitle: "短信验证码配置",
        bannerDescription: "短信验证码被用于登录验证、密保手机验证、找回密码、账号换绑等操作。",
        provider: "短信服务商选择"
      },
      bannerTitles: {
        aliyun: "阿里云 SMS 短信",
        tencent: "腾讯云 SMS 短信"
      },
      banners: {
        aliyun: "对接阿里云 SMS 短信服务。请先在 RAM 访问控制 创建子用户，并在 短信服务 创建签名和模板。",
        tencent: "对接腾讯云 SMS 短信服务。请先在 访问管理 创建子用户，并在 短信控制台 创建应用、签名和模板。"
      },
      fields: {
        accessKeyId: "AccessKey ID",
        accessKeySecret: "AccessKey Secret",
        secretId: "SecretId",
        secretKey: "SecretKey",
        region: "地域",
        sdkAppId: "SdkAppId",
        signature: "签名",
        templateCode: "模板 Code",
        templateId: "模板 ID"
      },
      hints: {
        aliyunAccessKeyId: "RAM 控制台 → 用户 → [ 你的用户 ] → 认证管理 → 创建 AccessKey → AccessKey ID",
        aliyunAccessKeySecret: "与上面同一次创建时显示的 AccessKey Secret。",
        aliyunSignature: "短信服务 → 国内消息 → 签名管理。填审核通过后的签名名称，不要带【】",
        aliyunTemplateCode: "短信服务 → 国内消息 → 模板管理 → 模板CODE",
        tencentSecretId: "访问管理控制台 → 用户 → [ 你的用户 ] → API 密钥 → 新建密钥 → SecretId",
        tencentSecretKey: "与上面同一次创建时显示的 SecretKey。关闭页面后无法再查看，丢失需要重新创建",
        tencentRegion: "可选值：ap-beijing、ap-guangzhou、ap-nanjing。填地域 ID，不要填中文。",
        tencentSdkAppId: "短信控制台 → 应用管理 → 应用列表。填 SDK AppID",
        tencentSignature: "短信控制台 → 签名管理 → [ 你的签名 ] → 签名内容",
        tencentTemplateId: "短信控制台 → 正文模板管理 → [ 你的模板 ] → 模板 ID"
      },
      info: {
        aliyun: "请在：RAM 控制台 → 身份管理 → 用户 → [ 你刚才创建的子用户 ] → 权限管理 → 新增授权，搜索勾选 AliyunDysmsFullAccess 权限。",
        tencent: "请在：访问管理控制台 → 用户 → [ 你刚才创建的子用户 ] → 权限 → 添加策略，搜索勾选 QcloudSMSFullAccess 权限。"
      }
    },
    verificationEmail: {
      title: "邮箱验证码配置",
      tabs: {
        general: "通用配置",
        smtp: "自定义 SMTP",
        directmail: "阿里云 DirectMail",
        ses: "腾讯云 SES"
      },
      general: {
        bannerTitle: "邮件验证码配置",
        bannerDescription: "邮件验证码被用于登录验证、账号换绑等操作。",
        provider: "邮件服务商选择"
      },
      bannerTitles: {
        smtp: "自定义 SMTP",
        directmail: "阿里云 DirectMail 邮件推送",
        ses: "腾讯云 SES 邮件推送"
      },
      banners: {
        smtp: "按邮箱服务商提供的 SMTP 信息填写。发送量大时改用邮件推送。SSL 一般用 465，STARTTLS 一般用 587",
        directmail: "对接阿里云 DirectMail 邮件推送。请先在 RAM 访问控制 创建子用户，并在 邮件推送控制台 创建发信地址。",
        ses: "对接腾讯云 SES 邮件推送。请先在 访问管理 创建子用户，并在 邮件推送控制台 创建发信地址。"
      },
      optionalPlaceholder: "可留空",
      fields: {
        host: "主机",
        port: "端口",
        encryption: "加密",
        account: "账号",
        password: "密码",
        fromAddress: "发信地址",
        fromName: "发信昵称",
        accessKeyId: "AccessKey ID",
        accessKeySecret: "AccessKey Secret",
        secretId: "SecretId",
        secretKey: "SecretKey",
        region: "地域",
        templateId: "模板 ID"
      },
      hints: {
        smtpHost: "邮箱服务商给出的 SMTP 服务器地址",
        smtpPort: "数字。SSL 常见 465，STARTTLS 常见 587",
        smtpAccount: "登录 SMTP 的账号，多数就是完整邮箱地址",
        smtpPassword: "填邮箱服务商提供的 SMTP 密码或授权码，不是网页登录密码",
        smtpFromAddress: "收件人看到的 From 地址，要和账号属于同一邮箱",
        fromName: "可留空。填写后显示在发信地址前面",
        aliyunAccessKeyId: "RAM 控制台 → 用户 → [ 你的用户 ] → 认证管理 → 创建 AccessKey → AccessKey ID",
        aliyunAccessKeySecret: "与上面同一次创建时显示的 AccessKey Secret。",
        directmailFromAddress: "邮件推送控制台 → 邮件设置 → 发信地址",
        tencentSecretId: "访问管理控制台 → 用户 → [ 你的用户 ] → API 密钥 → 新建密钥 → SecretId",
        tencentSecretKey: "与上面同一次创建时显示的 SecretKey。关闭页面后无法再查看，丢失需要重新创建",
        sesRegion: "默认 ap-guangzhou，表示广州。填地域 ID，不要填中文",
        sesFromAddress: "邮件推送控制台 → 邮件配置 → 发信地址。填已验证的地址",
        sesTemplateId: "邮件推送控制台 → 邮件配置 → 发信模板 → 模板id。新建模板时变量写成 {{code}}"
      },
      info: {
        directmail: "请在：RAM 控制台 → 身份管理 → 用户 → [ 你刚才创建的子用户 ] → 权限管理 → 新增授权，搜索勾选 AliyunDirectMailFullAccess 权限。",
        ses: "请在：访问管理控制台 → 用户 → [ 你刚才创建的子用户 ] → 权限 → 添加策略，搜索勾选 QcloudSESFullAccess 权限。"
      }
    },
    verificationRecords: {
      title: "验证码发送记录",
      filters: { id: "数据 ID", requestIp: "请求人ip", recipient: "接收人", code: "验证码", channel: "所属信道", status: "验证状态", business: "所属业务", sort: "综合排序" },
      channel: { sms: "手机短信", email: "邮箱信息" },
      status: { sent: "已发送", verified: "验证成功", failed: "验证失败" },
      sort: { recent: "最近发送", verified: "验证时间", attempts: "验证次数" },
      businesses: {
        sms_login: "手机登录验证", sms_bind: "绑定手机验证", sms_change: "换绑手机验证", sms_change_password: "修改密码手机验证", sms_recover: "找回密码手机验证",
        email_login: "邮箱登录验证", email_bind: "绑定邮箱验证", email_change: "换绑邮箱验证", email_change_password: "修改密码邮件验证", email_recover: "找回密码邮箱验证"
      },
      providers: { local: "本地模拟", aliyun: "阿里云", tencent: "腾讯云", smtp: "自定义 SMTP", directmail: "阿里云", ses: "腾讯云" },
      table: { id: "数据 ID", requestIp: "请求人 IP", channel: "所属信道", sendProvider: "发送通道", business: "所属业务", recipient: "接收人", code: "验证码", message: "消息全文", status: "消息状态", sentAt: "发送时间", verifiedAt: "验证时间", actions: "操作", selectAll: "全选" },
      actions: { delete: "删除", batchDelete: "批量删除" },
      messages: { deleted: "删除成功", deleteFailed: "删除失败，请稍后重试。", deleteTitle: "删除验证码记录", deleteMessage: "确认删除 {count} 条记录？" }
    },
    verificationTemplates: {
      title: "信息模板配置",
      save: "保存",
      subject: "邮件主题",
      variables: "可用变量",
      variableNames: {
        code: "验证码",
        expireMinutes: "有效分钟数",
        appName: "应用名称"
      },
      preview: "实时预览",
        previewTo: "发送给 用户 <user@example.com>",
      restore: "恢复默认",
      tabs: { sms: "短信模板", email: "邮件模板" },
      messages: { saved: "模板已保存", saveFailed: "保存失败，请稍后重试。" }
    },
    syncInbound: {
      title: "接收推送",
      save: "保存",
      add: "[ + 添加 ]",
      delete: "删除",
      generate: "随机生成",
      seconds: "秒",
      enabledOn: "接收从其它系统向本系统推送的用户数据（开启）",
      enabledOff: "接收从其它系统向本系统推送的用户数据（关闭）",
      decryptOn: "使用 SM4 算法解密接收的数据（开启）",
      decryptOff: "使用 SM4 算法解密接收的数据（关闭）",
      rulesText: "当您的其它系统用户数据发生改变时，实时向本系统推送数据，可推送的动作有：",
      rulesHint: "详细推送规则请参考接口文档。",
      ipsHint: "只接收上述列表中的 IP 的推送消息，不在列表中的 IP 通知无效，此配置项填 * 代表允许所有 IP。",
      sm4Hint: "16 位英文数字。解密打到本系统的推送数据，推送方要配成同一把",
      signHint: "不定长随机字符串。用于防止参数被篡改，推送方需要用相同算法、相同密钥构建参数签名",
      skewHint: "签名参数时间戳允许的偏差，用来解决本系统与推送方的时钟差异问题。默认 900 秒（15 分钟）",
      sections: { basic: "基础配置", security: "数据传输安全" },
      fields: {
        enabled: "接收推送", rules: "推送规则", allowedIps: "允许推送的 IP",
        decrypt: "解密数据", sm4Key: "SM4 密钥", signKey: "签名密钥", timeSkew: "时间偏差"
      },
      actions: {
        create: "用户新增", delete: "用户删除", profile: "用户修改资料",
        password: "用户修改密码", query: "用户查询（非修改）"
      },
      messages: {
        saved: "同步设置已保存", saveFailed: "保存失败，请稍后重试。",
        loadFailed: "配置加载失败，请稍后重试。", invalid: "时间偏差需为 1-86400 秒"
      }
    },
    syncOutbound: {
      title: "向外广播",
      save: "保存",
      add: "[ + 添加 ]",
      delete: "删除",
      generate: "随机生成",
      enabledOn: "用户信息发生变更时向外推送用户数据（开启）",
      enabledOff: "用户信息发生变更时向外推送用户数据（关闭）",
      encryptOn: "使用 SM4 算法加密广播的数据（开启）",
      encryptOff: "使用 SM4 算法加密广播的数据（关闭）",
      rulesText: "当本系统的用户数据发生改变时，实时向其它系统推送数据，可广播的动作有：",
      rulesHint: "详细广播规则请参考接口文档。",
      syncUrlHint: "被推送方需要返回特定格式数据，如不返回则视为同步失败，中断本系统的修改用户操作。",
      asyncUrlsHint: "被推送方无需返回特定格式数据，即使其发生错误，也不会中断本系统的修改用户操作。",
      sm4Hint: "16 位英文数字。加密要广播的数据，接收方要配成同一把",
      signHint: "不定长随机字符串。用于防止参数被篡改，推送方需要用相同算法、相同密钥校验参数签名",
      sections: { basic: "基础配置", security: "数据传输安全" },
      fields: {
        enabled: "向外广播", rules: "广播规则", syncUrl: "同步广播地址", asyncUrls: "异步广播地址",
        encrypt: "加密数据", sm4Key: "SM4 密钥", signKey: "签名密钥"
      },
      actions: {
        create: "用户新增", delete: "用户删除", profile: "用户修改资料", password: "用户修改密码"
      },
      messages: {
        saved: "广播设置已保存", saveFailed: "保存失败，请稍后重试。", loadFailed: "配置加载失败，请稍后重试。"
      }
    },
    systemGlobal: {
      title: "全局参数",
      save: "保存",
      fields: {
        recoverPasswordEnabled: "开放找回密码",
        passwordLoginEnabled: "支持密码登录",
        phoneLoginEnabled: "支持手机登录",
        emailLoginEnabled: "支持邮箱登录"
      },
      hints: {
        recoverPasswordEnabled: "允许遗忘密码的用户通过手机号重置密码",
        passwordLoginEnabled: "登录界面将显示密码登录入口，支持账号id / 昵称 / 手机号 / 邮箱 + 密码登录",
        phoneLoginEnabled: "登录界面将显示手机号登录入口，支持手机号 + 验证码形式登录",
        emailLoginEnabled: "登录界面将显示邮箱登录入口，支持邮箱 + 验证码形式登录"
      },
      messages: { saved: "全局参数已保存", saveFailed: "保存失败，请稍后重试。", loadFailed: "参数加载失败，请稍后重试。" }
    },
    systemSession: {
      title: "会话参数",
      save: "保存",
      seconds: "秒",
      unlimited: "不限制",
      limited: "限制",
      sessionValidityPrefix: "每次登录的有效期为",
      activePrefix: "会话在",
      activeSuffix: "秒内无活跃访问则自动下线",
      activeHint: "开启“最低活跃频率”限制需要打开代码配置项 sa-token-admin.dynamic-active-timeout，该配置项当前值为 ",
      activeHintState: "false（关闭）",
      maxLoginPrefix: "一个账号最多可在",
      maxLoginSuffix: "个客户端同时登录，超出后将自动下线最开始的登录会话",
      lockoutPrefix: "同一账号",
      lockoutMiddle: "小时内，登录失败",
      lockoutSuffix: "次后，将进入锁定状态，拦截登录行为",
      sections: { control: "会话控制", throttle: "登录防刷" },
      fields: { sessionValidity: "会话有效期", activeTimeout: "最低活跃频率", maxLoginCount: "最大登录数量", lockout: "登录锁定" },
      presets: { "1h": "1小时", "6h": "6小时", "1d": "1天", "7d": "7天", "30d": "30天", "1y": "1年", custom: "自定义" },
      messages: { saved: "会话参数已保存", saveFailed: "保存失败，请稍后重试。", loadFailed: "参数加载失败，请稍后重试。", invalid: "请检查输入的数值范围" }
    },
    systemPassword: {
      title: "密码参数",
      save: "保存",
      digit: "数字",
      letter: "字母",
      special: "特殊字符",
      store: "存储",
      skip: "不存储",
      lengthPrefix: "密码的长度应该在",
      lengthSuffix: "个字符之间",
      classPrefix: "密码字符应该包含 [",
      classMiddle: "] 之中的至少",
      classSuffix: "种",
      expiryPrefix: "用户在",
      expirySuffix: "天内一直未修改密码时，每次登录弹出提示，提醒修改密码",
      remindPrefix: "在密码到期的",
      remindSuffix: "天前，开始进行提醒",
      storagePrefix: "在数据库中",
      storageSuffix: "密码的明文",
      storageHint: "数据库必定存储加密后的密文，此配置项只决定是否追加存储密码的明文信息。修改配置项后在下次新用户注册/新修改密码时生效，已有用户数据不受影响。",
      iterationsSuffix: "次",
      iterationsHint: "默认 100000。次数越高越难被穷举，登录和修改密码也会稍慢。修改后只影响新账号和新修改的密码，已经保存的密码仍按之前的次数校验。",
      sections: { strength: "密码强度", expiry: "密码有效期", storage: "密码存储" },
      fields: { length: "密码长度", strength: "密码强度", expiry: "密码有效期", remind: "提前提醒", storage: "密码存储", iterations: "迭代次数" },
      messages: { saved: "密码参数已保存", saveFailed: "保存失败，请稍后重试。", loadFailed: "参数加载失败，请稍后重试。" }
    },
    systemCaptcha: {
      title: "滑块验证配置",
      save: "保存",
      test: "测试",
      popup: "弹出滑块",
      bannerTitle: "滑块验证",
      bannerDescription: "在登录、发验证码等关键操作前强制完成滑块验证，用来拦住脚本和爬虫批量调用接口。",
      sections: { admin: "后台管理端", center: "认证中心端" },
      fields: {
        adminLogin: "登录页面",
        passwordLogin: "密码登录",
        phoneLogin: "手机号登录",
        emailLogin: "邮箱登录",
        recoverPassword: "找回密码",
        bindPhone: "绑定手机号",
        securityVerify: "密保验证",
        changePhone: "换绑手机号",
        changeEmail: "换绑邮箱"
      },
      hints: {
        adminLogin: "后台登录时校验",
        phoneLogin: "发验证码前",
        emailLogin: "发验证码前",
        recoverPassword: "发验证码前",
        bindPhone: "发验证码前",
        securityVerify: "换绑手机、换绑邮箱、改密码、绑定或解绑第三方，发验证码前",
        changePhone: "密保通过后，给新手机号发验证码前",
        changeEmail: "密保通过后，给新邮箱发验证码前"
      },
      messages: { saved: "滑块验证配置已保存", saveFailed: "保存失败，请稍后重试。", loadFailed: "配置加载失败，请稍后重试。", testHint: "请在登录页体验滑块验证效果" }
    },
    logs: {
      common: {
        keyword: "关键字",
        keywordPlaceholder: "搜索账号、对象或详情",
        outcome: "结果",
        all: "不限",
        success: "成功",
        failure: "失败",
        from: "开始日期",
        to: "结束日期",
        search: "查询",
        reset: "重置",
        export: "导出",
        exported: "导出完成",
        exportFailed: "导出失败，请稍后重试。",
        loadFailed: "日志加载失败，请稍后重试。",
        retry: "重试",
        time: "时间",
        ip: "IP",
        details: "详情",
        empty: "暂无日志",
        account: "账号",
        result: "结果",
        status: "状态",
        count: "共 {count} 条日志",
        invalidRange: "开始日期不能晚于结束日期"
      },
      methods: {
        password: "密码",
        verification_code: "验证码",
        external: "第三方"
      },
      channels: {
        email: "邮箱",
        sms: "短信",
        feishu: "飞书",
        dingtalk: "钉钉"
      },
      reasons: {
        BAD_CREDENTIALS: "账号或密码错误",
        ACCOUNT_DISABLED: "账号已禁用",
        LOCKED: "尝试次数过多，账号已锁定",
        CODE_SUBJECT_NOT_BOUND: "验证主体未绑定账号",
        CODE_NOT_FOUND: "验证码不存在或已过期",
        CODE_MISMATCH: "验证码错误",
        CODE_EXPIRED: "验证码已过期",
        CODE_ATTEMPTS_EXCEEDED: "验证码尝试次数过多",
        UNKNOWN: "未知原因"
      },
      targetTypes: {
        account: "账号",
        application: "应用",
        organization: "组织",
        user_group: "用户组",
        platform: "平台"
      },
      triggers: {
        manual: "手动",
        scheduled: "定时"
      },
      events: {
        LOGIN_SUCCEEDED: "登录成功",
        LOGIN_FAILED: "登录失败",
        TOKEN_ISSUED: "令牌签发",
        TOKEN_REVOKED: "令牌撤销",
        ACCOUNT_DISABLED: "账号禁用",
        PERMISSION_CHANGED: "权限变更",
        IDENTITY_LINKED: "身份绑定",
        PASSWORD_RESET_SUCCEEDED: "密码重置成功",
        PASSWORD_RESET_FAILED: "密码重置失败",
        ORGANIZATION_CREATED: "创建组织",
        ORGANIZATION_UPDATED: "更新组织",
        ORGANIZATION_DELETED: "删除组织",
        ORGANIZATION_BATCH_DELETED: "批量删除组织",
        ORGANIZATION_REORDERED: "组织拖动排序",
        ORGANIZATION_SESSIONS_LOGGED_OUT: "注销组织成员会话",
        USER_GROUP_CREATED: "创建用户组",
        USER_GROUP_UPDATED: "更新用户组",
        USER_GROUP_DELETED: "删除用户组",
        USER_GROUP_REORDERED: "用户组拖动排序",
        USER_GROUP_SESSIONS_LOGGED_OUT: "注销用户组会话",
        USER_CREATED: "创建用户",
        USER_PROFILE_UPDATED: "更新用户资料",
        USER_PASSWORD_RESET: "重置用户密码",
        USER_DELETED: "删除用户",
        USER_RESTORED: "恢复用户",
        USER_PURGED: "彻底删除用户",
        USER_SESSIONS_LOGGED_OUT: "注销用户会话",
        USER_ALL_SESSIONS_LOGGED_OUT: "注销全部用户会话",
        APPLICATION_CREATED: "创建应用",
        APPLICATION_UPDATED: "更新应用",
        APPLICATION_STATUS_UPDATED: "应用启停",
        APPLICATION_DELETED: "删除应用",
        APPLICATION_CACHE_CLEARED: "清除应用缓存",
        APPLICATION_ACCESS_UPDATED: "更新访问控制",
        APPLICATION_LINKS_UPDATED: "更新应用关系",
        PLATFORM_INTEGRATION_UPDATED: "更新平台集成",
        PLATFORM_INTEGRATION_TESTED: "检测平台集成",
        PLATFORM_LOGIN_SETTINGS_UPDATED: "更新登录设置",
        TOKEN_INTROSPECTED: "令牌自省",
        TOKEN_REQUEST_REJECTED: "令牌请求被拒",
        CLIENT_AUTHENTICATION_REJECTED: "客户端认证失败",
        SESSION_LOGGED_OUT: "会话登出",
        SESSION_LOGOUT_REJECTED: "登出请求被拒",
        AUTHORIZATION_REVOKED: "撤销授权",
        OPEN_APP_SETTINGS_UPDATED: "更新开放应用配置",
        VERIFICATION_SECURITY_UPDATED: "更新验证码安全配置",
        VERIFICATION_CHANNEL_UPDATED: "切换验证码服务商",
        VERIFICATION_PROVIDER_UPDATED: "更新验证码服务商配置",
        VERIFICATION_PROVIDER_TESTED: "检测验证码服务商配置",
        SYNC_INBOUND_SETTINGS_UPDATED: "更新接收推送配置",
        SYNC_OUTBOUND_SETTINGS_UPDATED: "更新向外广播配置",
        SYSTEM_PARAMETERS_UPDATED: "更新系统参数",
      },
      login: {
        title: "登录日志",
        account: "账号",
        method: "登录方式",
        channel: "渠道",
        reason: "失败原因"
      },
      application: {
        title: "应用日志",
        action: "操作",
        target: "应用"
      },
      security: {
        title: "安全日志",
        event: "事件",
        reason: "原因 / 详情"
      },
      system: {
        title: "系统日志",
        action: "操作",
        targetType: "对象类型",
        target: "对象"
      },
      access: {
        title: "访问日志",
        method: "方法",
        path: "路径",
        duration: "耗时",
        region: "归属地",
        user: "用户",
        filters: {
          path: "访问路径",
          pathPlaceholder: "输入路径关键字",
          ipPlaceholder: "输入 IP 地址"
        }
      },
      exception: {
        title: "异常日志",
        response: "错误响应"
      },
      protocol: {
        title: "调用审计",
        application: "应用",
        event: "事件"
      },
      sync: {
        title: "同步日志",
        provider: "平台",
        trigger: "触发方式",
        scanned: "扫描",
        provisioned: "新增",
        skipped: "跳过",
        failed: "失败",
        duration: "耗时",
        message: "信息",
        filters: {
          provider: "平台"
        }
      }
    },
    applicationRelationships: {
      title: "应用关系",
      application: "选择应用",
      applicationPlaceholder: "请选择应用",
      selectApplicationHint: "请先选择一个应用后再维护关联应用。",
      summary: "已关联 {count} 个应用",
      actions: {
        edit: "编辑关联应用",
        remove: "移除"
      },
      table: {
        name: "关联应用名称",
        clientId: "应用编号",
        actions: "操作",
        empty: "该应用暂未关联其他应用"
      },
      picker: {
        title: "选择关联应用",
        searchPlaceholder: "搜索应用名称或编号",
        empty: "没有可关联的应用",
        confirm: "保存",
        cancel: "取消"
      },
      messages: {
        saved: "应用关系已保存",
        saveFailed: "应用关系保存失败，请稍后重试。",
        loadFailed: "应用关系加载失败，请稍后重试。"
      }
    },
    organization: {
      title: "组织",
      filters: {
        name: "组织名称",
        namePlaceholder: "请输入组织名称",
        code: "组织编码",
        codePlaceholder: "请输入组织编码",
        status: "组织状态",
        statusAll: "不限",
        statusNormal: "正常",
        statusDisabled: "停用",
        statusInherit: "继承上级",
        search: "查询"
      },
      actions: {
        add: "添加",
        export: "导出",
        batchDelete: "批量删除",
        batchLogout: "批量注销登录",
        expand: "展开/折叠",
        reset: "重置"
      },
      table: {
        caption: "组织列表",
        drag: "拖拽排序",
        name: "组织名称",
        code: "组织编码",
        status: "状态",
        memberCount: "组织用户总数",
        actions: "操作",
        detail: "详细",
        edit: "修改",
        addChild: "添加子组织",
        delete: "删除",
        empty: "暂无组织数据",
        loading: "正在加载组织…",
        loadFailed: "组织数据加载失败，请稍后重试。",
        retry: "重试",
        inheritSuffix: "（继承上级）",
        people: "{count} 人",
        selectAll: "全选组织",
        expandNode: "展开子组织",
        collapseNode: "收起子组织"
      },
      form: {
        createTitle: "添加组织",
        createChildTitle: "添加子组织",
        editTitle: "修改组织",
        detailTitle: "组织详情",
        name: "组织名称",
        namePlaceholder: "请输入组织名称",
        code: "组织编码",
        codePlaceholder: "请输入组织编码",
        status: "组织状态",
        parent: "上级组织",
        rootParent: "无（顶级组织）",
        memberCount: "组织用户总数",
        createdAt: "创建时间",
        updatedAt: "更新时间",
        save: "保存",
        saving: "保存中…",
        cancel: "取消",
        close: "关闭",
        created: "组织已创建",
        updated: "组织已更新",
        failed: "保存失败，请稍后重试。",
        nameRequired: "请输入组织名称",
        codeRequired: "请输入组织编码",
        invalidCode: "组织编码需为 1-64 位字母、数字、_ 或 -",
        parentUnavailable: "请选择有效的上级组织"
      },
      confirm: {
        deleteTitle: "删除组织",
        deleteMessage: "确定删除「{name}」及其所有子组织吗？该操作不可恢复。",
        batchDeleteTitle: "批量删除组织",
        batchDeleteMessage: "确定删除选中的 {count} 个组织（含子组织）吗？该操作不可恢复。",
        logoutTitle: "批量注销登录",
        logoutMessage: "确定注销选中组织（含子组织）下所有用户的登录状态吗？",
        logoutConfirm: "确定注销",
        confirm: "确定删除",
        cancel: "取消"
      },
      messages: {
        deleted: "组织已删除",
        deleteFailed: "删除失败，请稍后重试。",
        exported: "导出成功",
        exportFailed: "导出失败，请稍后重试。",
        reorderFailed: "排序保存失败，请稍后重试。",
        logoutDone: "已注销 {count} 个账号的登录状态",
        logoutFailed: "注销登录失败，请稍后重试。",
        selectRequired: "请先选择组织"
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