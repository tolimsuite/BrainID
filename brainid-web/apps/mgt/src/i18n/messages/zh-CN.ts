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
    tenants: {
      title: "租户列表",
      create: "新建租户",
      error: "租户列表加载失败，请稍后重试。",
      retry: "重试",
      search: {
        title: "检索条件",
        keyword: "关键字",
        keywordPlaceholder: "搜索编码或名称",
        status: "状态",
        status_all: "全部",
        status_active: "启用",
        status_disabled: "停用",
        submit: "查询",
        reset: "重置"
      },
      status: {
        active: "启用",
        disabled: "停用"
      },
      table: {
        caption: "租户列表",
        code: "租户编码",
        name: "名称",
        status: "状态",
        members: "成员",
        orgUnits: "组织单元",
        createdAt: "创建时间",
        actions: "操作",
        configure: "配置",
        disable: "停用",
        enable: "启用",
        empty: "暂无租户"
      },
      createDialog: {
        title: "新建租户",
        code: "租户编码",
        codePlaceholder: "例如 acme（创建后不可修改）",
        name: "租户名称",
        namePlaceholder: "输入租户名称",
        submit: "创建",
        cancel: "取消",
        created: "租户已创建",
        failed: "创建失败，请稍后重试。",
        invalidCode: "租户编码需为 2-64 位小写字母、数字、_ 或 -，且以字母开头",
        nameRequired: "请输入租户名称"
      },
      confirm: {
        disableTitle: "停用租户",
        disableMessage: "停用「{name}」后，该租户将无法登录，确定继续吗？",
        enableTitle: "启用租户",
        enableMessage: "确定启用「{name}」吗？",
        confirm: "确定",
        cancel: "取消"
      },
      messages: {
        statusUpdated: "租户状态已更新",
        statusFailed: "租户状态更新失败，请稍后重试。"
      }
    },
    tenantConfig: {
      title: "租户配置",
      tenantLabel: "选择租户",
      loading: "正在刷新租户配置…",
      error: "租户配置加载失败，请稍后重试。",
      retry: "重试",
      emptyDescription: "还没有租户，先创建租户后再配置。",
      goToList: "前往租户列表",
      tabs: {
        basic: "基本配置",
        branding: "品牌与配额",
        members: "成员",
        integrations: "第三方集成",
      },
      basic: {
        title: "基本信息",
        name: "租户名称",
        status: "状态",
        contactName: "联系人",
        contactEmail: "联系邮箱",
        save: "保存",
        saved: "基本信息已保存",
        failed: "保存失败，请稍后重试。",
        nameRequired: "请输入租户名称"
      },
      branding: {
        title: "品牌与配额",
        description: "品牌信息会展示在租户登录页",
        titleLabel: "登录页标题",
        titlePlaceholder: "例如 Acme 统一登录",
        logoUrl: "Logo 地址",
        logoUrlPlaceholder: "https://… 或 /assets/logo.svg",
        primaryColor: "主题色",
        primaryColorPlaceholder: "#1177ff",
        maxMembers: "成员上限",
        maxMembersPlaceholder: "留空表示不限制",
        save: "保存",
        saved: "品牌与配额已保存",
        failed: "保存失败，请稍后重试。",
        invalidColor: "主题色必须是 #RRGGBB 格式",
        invalidMaxMembers: "成员上限必须是 1-1000000 的整数"
      },
      integrations: {
        loadFailed: "第三方集成配置加载失败，请稍后重试。",
        cards: {
          feishu_login: "飞书登录",
          feishu_sync: "飞书通讯录同步",
          dingtalk_login: "钉钉登录",
          dingtalk_sync: "钉钉通讯录同步"
        },
        status: {
          unconfigured: "未配置",
          enabled: "已启用",
          disabled: "已停用"
        },
        fields: {
          appId: "App ID / Client ID",
          secret: "App Secret",
          secretSaved: "已配置，留空保持不变",
          secretPlaceholder: "请输入 App Secret",
          corpId: "CorpId",
          agentId: "AgentId",
          redirectUri: "回调地址",
          redirectUriPlaceholder: "https://…/callback",
          scope: "Scope",
          rootDeptId: "根部门 ID",
          schedule: "同步周期",
          schedulePlaceholder: "例如 0 0 * * * *"
        },
        enabled: "启用该集成",
        save: "保存",
        saved: "集成配置已保存",
        saveFailed: "保存失败，请稍后重试。",
        test: "测试连接",
        testing: "测试中…",
        testNeedsSave: "请先保存配置",
        testOk: "连接成功",
        testFailed: "连接失败",
        lastChecked: "最近检查：{time}",
        lastError: "最近错误：{error}",
        appIdRequired: "请输入 App ID"
      },
      members: {
        title: "租户成员",
        description: "只有成员才能通过该租户编码登录",
        loginName: "账号",
        loginNamePlaceholder: "输入要添加的登录名",
        add: "添加成员",
        added: "成员已添加",
        addFailed: "添加失败，请确认账号存在且不在租户中。",
        loginNameRequired: "请输入登录名",
        displayName: "显示名",
        status: "状态",
        addedAt: "加入时间",
        actions: "操作",
        empty: "暂无成员",
        remove: "移除",
        removeTitle: "移除成员",
        removeMessage: "确定将「{name}」移出该租户吗？该操作会使该账号无法再通过此租户登录。",
        confirm: "确定移除",
        cancel: "取消",
        removed: "成员已移除",
        removeFailed: "移除失败，请稍后重试。"
      }
    },
    tenantDataSource: {
      title: "数据源配置",
      tenantLabel: "选择租户",
      loading: "正在加载数据源配置…",
      error: "数据源配置加载失败，请稍后重试。",
      retry: "重试",
      emptyDescription: "还没有租户，先创建租户后再配置数据源。",
      goToList: "前往租户列表",
      formTitle: "独立数据库",
      formDescription: "配置该租户的 PostgreSQL 独立库；不配置则使用共享库。",
      statusLabel: "状态",
      schemaVersion: "Schema 版本",
      lastChecked: "最近检查",
      routing: "路由",
      lastError: "最近错误：{error}",
      status: {
        unconfigured: "未配置",
        draft: "草稿",
        ready: "已迁移",
        enabled: "已启用",
        disabled: "未启用"
      },
      fields: {
        host: "主机",
        port: "端口",
        database: "数据库",
        schema: "Schema",
        username: "用户名",
        password: "密码",
        passwordSaved: "已配置，留空保持不变",
        sslMode: "SSL 模式",
        poolMax: "最大连接数",
        poolMin: "最小空闲连接",
        timeout: "连接超时（毫秒）"
      },
      save: "保存为草稿",
      saved: "数据源配置已保存",
      saveFailed: "保存失败，请稍后重试。",
      validation: "请检查主机、数据库、用户名和数字字段",
      test: "测试连接",
      testing: "测试中…",
      testOk: "连接成功",
      testFailed: "连接失败",
      migrate: "执行迁移",
      migrating: "迁移中…",
      migrateTitle: "执行数据库迁移",
      migrateMessage: "将在该租户独立库上执行全量 Liquibase 迁移，确定继续吗？",
      migrateConfirm: "开始迁移",
      migrateCancel: "取消",
      migrated: "迁移完成",
      migrateFailed: "迁移失败，请查看错误信息。",
      enable: "启用路由",
      disable: "停用路由",
      enabled: "已启用路由",
      disabled: "已停用路由",
      enableFailed: "操作失败，请稍后重试。",
      enableRequiresReady: "请先完成数据库迁移",
      routingCheck: "验证路由",
      routingDisabled: "路由未启用",
      routingMatched: "路由正确：{database}",
      routingMismatch: "路由未指向租户库"
    },
    thirdParty: {
      pageTitle: "第三方平台配置",
      tenantLabel: "选择租户",
      emptyDescription: "还没有租户，先创建租户后再配置第三方平台。",
      goToList: "前往租户列表",
      tabs: {
        overview: "全局速览",
        feishu: "飞书",
        dingtalk: "钉钉"
      },
      purpose: {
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
        username: "用户名",
        password: "密码",
        loginButton: "登录",
        dragHint: "拖动 logo 图标调整登录页展示顺序；保存配置后生效",
        error: "全局配置加载失败，请稍后重试。",
        retry: "重试",
        title: "全局速览",
        description: "集中管理各第三方平台的开放状态与登录图标展示顺序，保存后同步生效于平台中心登录页。",
        platformSwitches: "第三方平台开关：",
        previewOrder: "图标展示顺序：",
        previewTitle: "BrainID 平台中心登录",
        thirdPartyLogin: "第三方账号登录",
        noProviders: "暂无启用的第三方登录",
        previewNote: "启用并保存后生效于平台中心登录页",
        configure: "去配置",
        enabled: "已启用第三方登录",
        disabled: "已停用第三方登录"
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
    tenantLabel: "租户编码",
    tenantPlaceholder: "输入租户编码，平台管理员可留空",
    tenantLoading: "正在识别租户…",
    tenantInvalid: "租户编码不存在或已停用",
    tenantTarget: "登录到 {name}",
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