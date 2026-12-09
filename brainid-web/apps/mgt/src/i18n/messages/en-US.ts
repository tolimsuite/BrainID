import type { MessageTree } from "@brainid/share-i18n";

export const enUS = {
  app: {
    title: "BrainID Access Control"
  },
  language: {
    switch: "Switch language"
  },
  console: {
    common: {
      close: "Close",
      pagination: {
        total: "{count} records",
        sizeLabel: "Page size",
        size: "{size} per page",
        previous: "Previous",
        next: "Next",
        page: "Page {page} / {pages}"
      },
      units: {
        days: "d",
        hours: "h",
        minutes: "m"
      },
      liveUsage: "Live usage"
    },
    brandSubtitle: "Identity & access control",
    breadcrumb: "Access control",
    nav: {
      label: "Console navigation",
      groups: {
        dashboards: "Dashboards",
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
    refresh: {
      label: "Refresh interval",
      off: "Off"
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
      title: "Dashboard",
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
    security: {
      title: "Security dashboard",
      loading: "Loading security data",
      error: "The security dashboard data could not be loaded. Try again later.",
      retry: "Retry",
      stats: {
        failures: "Failed sign-ins",
        todayFailures: "Failed today"
      },
      trend: {
        title: "Failed sign-in trend",
        description: "Failed sign-ins per day",
        rangeLabel: "Time range",
        range7: "7 days",
        range30: "30 days",
        total: "Total failures"
      },
      reasons: {
        title: "Failure reasons",
        description: "Failures by reason",
        empty: "No failures recorded yet"
      },
      events: {
        title: "Security events",
        description: "Password resets, account disables, permission changes",
        empty: "No security events yet"
      },
      recent: {
        title: "Recent failures",
        description: "Latest {count} records",
        empty: "No failures recorded yet",
        unknownAccount: "Unknown account"
      },
      topAccounts: {
        title: "Top failed accounts",
        description: "Ranked by failure count",
        empty: "No failed accounts yet"
      },
      reasonLabels: {
        invalidCredentials: "Invalid credentials",
        accountDisabled: "Account disabled",
        unlinked: "Unlinked identity",
        codeSubjectNotBound: "Code subject not bound",
        absent: "Code missing",
        expired: "Code expired",
        mismatch: "Code mismatch",
        attemptsExhausted: "Attempts exhausted",
        subjectNotBound: "Subject not bound",
        other: "Other reason"
      },
      eventLabels: {
        passwordResetSucceeded: "Password reset",
        passwordResetFailed: "Password reset failed",
        accountDisabled: "Account disabled",
        permissionChanged: "Permission changed",
        identityLinked: "Identity linked",
        tokenRevoked: "Token revoked"
      }
    },
    host: {
      title: "Host dashboard",
      loading: "Loading host metrics",
      error: "The host metrics could not be loaded. Try again later.",
      retry: "Retry",
      metrics: {
        processUptime: "Process uptime",
        systemProcesses: "System processes",
        availableMemory: "Available memory",
        availableDisk: "Available disk",
        diskReadWrite: "Disk read / write",
        networkTraffic: "Network in / out"
      },
      gauge: {
        current: "Live usage"
      },
      cpu: {
        title: "CPU",
        summary: "User {user} · System {system} · Wait {wait} · Process {process}"
      },
      memory: {
        title: "Memory",
        used: "Used {used} / {total}"
      },
      disk: {
        title: "Primary disk",
        used: "Used {used} / {total}"
      },
      jvmHeap: {
        title: "JVM heap",
        used: "Used {used} / {max}"
      },
      info: {
        title: "Host information",
        hostname: "Hostname",
        os: "OS",
        kernel: "Kernel",
        arch: "Architecture",
        cpuModel: "CPU model",
        logicalCores: "Logical cores",
        physicalCores: "Physical cores",
        physicalMemory: "Physical memory",
        usedMemory: "Used memory",
        swapTotal: "Swap total",
        swapUsed: "Swap used",
        diskUsed: "Disk used",
        database: "Database",
        databaseValue: "active {active} · idle {idle} · max {max}",
        javaVersion: "Java version",
        vmName: "VM",
        jvmStartTime: "JVM started",
        heapUsed: "Heap used",
        heapMax: "Heap max",
        nonHeapUsed: "Non-heap used",
        metaspace: "Metaspace",
        threads: "Threads",
        daemonThreads: "Daemon threads",
        gcCount: "GC count",
        gcTime: "GC time",
        loadedClasses: "Loaded classes",
        redisMemory: "Redis memory",
        redisHitRate: "Cache hit rate",
        unknown: "—"
      },
      trends: {
        empty: "No samples yet",
        minutes: "Last 60 minutes",
        cpu: "CPU usage",
        memory: "Memory usage",
        network: "Network traffic",
        inbound: "Inbound",
        outbound: "Outbound"
      }
    },
    redis: {
      title: "Redis dashboard",
      loading: "Loading Redis metrics",
      error: "The Redis metrics could not be loaded. Try again later.",
      retry: "Retry",
      metrics: {
        uptime: "Uptime",
        keys: "Total keys",
        hits: "Keyspace hits",
        peakMemory: "Peak memory",
        datasetPercent: "Dataset share",
        totalConnections: "Total connections"
      },
      memory: {
        title: "Memory",
        unlimited: "Memory · unlimited",
        caption: "System memory {total}",
        captionLimited: "Used {used} / max {max}"
      },
      frag: {
        title: "Fragmentation",
        caption: "Used {used} · peak {peak} · RSS {rss}"
      },
      hitRate: {
        title: "Hit rate",
        caption: "Lookups {lookups} · hits {hits}"
      },
      connections: {
        title: "Connections",
        caption: "Max clients {max}"
      },
      commands: {
        title: "Command statistics",
        description: "By call count",
        center: "Calls",
        total: "Total calls {count}",
        empty: "No command statistics yet",
        other: "Other"
      },
      trends: {
        empty: "No samples yet",
        hours: "Last 3 hours",
        qps: "Average QPS",
        lookups: "Lookups",
        network: "Network traffic",
        inbound: "Inbound",
        outbound: "Outbound"
      }
    },
    redisKeys: {
      title: "Redis keys",
      properties: {
        title: "Redis properties",
        refresh: "Refresh",
        version: "Version",
        role: "Role",
        mode: "Mode",
        uptime: "Uptime",
        keys: "Total keys",
        hits: "Keyspace hits",
        misses: "Keyspace misses",
        expired: "Expired keys",
        usedMemory: "Used memory",
        peakMemory: "Peak memory",
        maxMemory: "Max memory",
        unlimited: "Unlimited",
        fragmentation: "Fragmentation",
        policy: "Memory policy",
        clients: "Clients",
        rdb: "RDB",
        aof: "AOF",
        aofOn: "On",
        aofOff: "Off",
        aofStatus: "{state} · last write {status}"
      },
      warning: "Editing Redis keys incorrectly can take the system down. Only make changes when strictly necessary.",
      search: {
        label: "Search keys",
        fuzzyPlaceholder: "Type to fuzzy search",
        exactPlaceholder: "Type an exact key name",
        submit: "Search",
        add: "Add",
        batchDelete: "Delete selected",
        toExact: "Switch to exact search",
        toFuzzy: "Switch to fuzzy search"
      },
      columns: {
        select: "Select",
        key: "Key",
        type: "Type",
        value: "Value",
        ttl: "TTL (s)",
        actions: "Actions"
      },
      load: "Click to load",
      loadingValue: "Loading…",
      actions: {
        query: "View",
        editValue: "Edit value",
        editTtl: "Edit TTL",
        delete: "Delete"
      },
      ttl: {
        permanent: "Persistent",
        missing: "Expired"
      },
      types: {
        string: "String",
        hash: "Hash",
        list: "List",
        set: "Set",
        zset: "Sorted set",
        none: "Missing",
        other: "Other"
      },
      loading: "Searching…",
      error: "The key query failed. Try again later.",
      empty: "No matching keys. Try another pattern.",
      loadMore: "Load more",
      resultCount: "{count} keys",
      dialogs: {
        addTitle: "Add a key",
        valueTitle: "Edit value",
        ttlTitle: "Edit TTL",
        deleteTitle: "Delete key",
        batchDeleteTitle: "Delete selected keys",
        keyLabel: "Key",
        keyPlaceholder: "Enter the key",
        valueLabel: "Value",
        valuePlaceholder: "Enter a string value",
        ttlLabel: "TTL (seconds, empty or -1 for persistent)",
        ttlPlaceholder: "e.g. 3600",
        keyRequired: "Enter a key name",
        ttlInvalid: "Enter a valid TTL in seconds",
        deleteMessage: "Delete the key \"{key}\"? This cannot be undone.",
        batchDeleteMessage: "Delete the {count} selected keys? This cannot be undone.",
        confirm: "Confirm",
        cancel: "Cancel",
        emptyValue: "(empty)"
      },
      messages: {
        created: "Key created",
        valueUpdated: "Value updated",
        ttlUpdated: "TTL updated",
        deleted: "Key deleted",
        batchDeleted: "Deleted {count} keys",
        failure: "The operation failed. Try again later."
      }
    },
    apiRequests: {
      title: "API requests",
      loading: "Loading API request data",
      error: "API request data could not be loaded. Try again later.",
      retry: "Retry",
      units: {
        requests: "req",
        seconds: "s",
        millis: "ms",
        count: "req"
      },
      metrics: {
        today: "Requests today",
        month: "Requests this month",
        total: "Total requests",
        totalDuration: "Total duration",
        averageDuration: "Average duration",
        slow: "Slow requests"
      },
      ranges: {
        label: "Time range",
        today: "Today",
        "7d": "Last 7 days",
        "30d": "Last 30 days",
        "1y": "Last year",
        all: "All"
      },
      map: {
        title: "Request origins",
        scopeLabel: "Map scope",
        china: "China",
        world: "World",
        ariaLabel: "API request origin map",
        southSea: "South China Sea Islands"
      },
      ranking: {
        provinceTitle: "Province ranking",
        countryTitle: "Country ranking",
        description: "Ranked by request count",
        empty: "No requests recorded",
        unlocated: "Unlocated",
        overseas: "Overseas"
      },
      trend: {
        title: "API request trend",
        empty: "No requests recorded",
        descriptions: {
          hour: "Requests per hour",
          day: "Requests per day",
          month: "Requests per month"
        }
      },
      topPaths: {
        title: "Top 10 endpoints",
        description: "Ranked by request count",
        empty: "No endpoint calls recorded"
      },
      duration: {
        title: "Duration distribution",
        description: "Requests by response time",
        center: "requests",
        empty: "No duration data",
        buckets: {
          lt100: "<100ms",
          "100to500": "100–500ms",
          "500to1000": "500–1000ms",
          gte1000: "≥1000ms"
        }
      }
    },
    apiRequestMonitor: {
      title: "API request monitoring",
      loading: "Loading request records",
      error: "Request records could not be loaded. Try again later.",
      retry: "Retry",
      search: {
        title: "Search parameters",
        requestId: "Request ID",
        requestIdPlaceholder: "Exact match",
        ip: "Request IP",
        ipPlaceholder: "Filter by IP",
        path: "Request API",
        pathPlaceholder: "Filter by API path",
        token: "Bearer token",
        tokenPlaceholder: "Track a token",
        userId: "UserId",
        userIdPlaceholder: "Track a user",
        adminId: "AdminId",
        adminIdPlaceholder: "Track a user",
        time: "Request time",
        from: "Start date",
        to: "to",
        toDate: "End date",
        status: "Response status",
        statusPlaceholder: "Filter by status",
        sort: "Sort",
        sort_default: "Default",
        sort_time: "Request time",
        sort_duration: "Duration",
        submit: "Search"
      },
      actions: {
        copyAll: "Copy all",
        batchDelete: "Delete selected",
        rangeDelete: "Delete range",
        export: "Export",
        statistics: "Statistics",
        reset: "Reset",
        detail: "Details",
        copy: "Copy",
        delete: "Delete"
      },
      table: {
        caption: "Request records",
        selectAll: "Select all",
        select: "Select",
        requestId: "Request ID",
        request: "Endpoint",
        response: "Response",
        account: "Account",
        address: "IP / Location",
        time: "Time",
        actions: "Actions",
        ip: "IP",
        region: "Location",
        start: "Start",
        end: "End",
        empty: "No request records match the filters",
        loading: "Loading request records",
        total: "{count} records",
        selected: "{count} selected"
      },
      status: {
        preflight: "OPTIONS preflight request, not processed"
      },
      detail: {
        title: "Request details",
        requestBody: "Request body",
        responseBody: "Response body",
        durationLabel: "Duration",
        duration: "{value} ms",
        copy: "Copy"
      },
      confirm: {
        deleteTitle: "Delete request records",
        deleteMessage: "Delete the {count} selected request records? This cannot be undone.",
        rangeTitle: "Delete by filter",
        rangeMessage: "Delete request records matching the current filters? This cannot be undone.",
        confirm: "Delete",
        cancel: "Cancel"
      },
      pagination: {
        total: "{count} records",
        sizeLabel: "Page size",
        size: "{size} per page",
        previous: "Previous",
        next: "Next",
        page: "Page {page} / {pages}"
      },
      messages: {
        copied: "Copied {count} records",
        copyFailed: "Copy failed. Check the browser clipboard permission.",
        deleted: "Deleted {count} request records",
        deleteFailed: "Delete failed. Try again later.",
        exportFailed: "Export failed. Try again later.",
        invalidRequestId: "The request ID must be numeric",
        invalidStatus: "The status code must be between 100 and 599",
        invalidRange: "The start date must not be after the end date",
        rangeFilterRequired: "Set at least one filter first"
      }
    },
    thirdParty: {
      platforms: {
        loadFailed: "Failed to load the platform integrations. Please try again."
      },
      pageTitle: "Third-party platforms",
      tabs: {
        label: "Third-party platforms",
        overview: "Overview",
        feishu: "Feishu",
        dingtalk: "DingTalk"
      },
      purpose: {
        label: "Configuration",
        login: "Sign-in",
        sync: "Directory sync"
      },
      header: {
        feishu: {
          description: "Enter the self-built app credentials created in the Feishu Open Platform (App ID / App Secret). After a user authorizes through Feishu, sign-in or account binding completes in the platform center.",
          syncDescription: "Configure the Feishu directory sync credentials, root department and schedule."
        },
        dingtalk: {
          description: "Enter the internal app credentials created in the DingTalk Open Platform (Client ID / Client Secret). After a user authorizes through DingTalk, sign-in or account binding completes in the platform center.",
          syncDescription: "Configure the DingTalk directory sync credentials, root department and schedule."
        }
      },
      open: {
        feishu: "Enable Feishu sign-in",
        dingtalk: "Enable DingTalk sign-in",
        hint: "The platform center sign-in page will",
        suffixLogin: "show this sign-in entry",
        suffixSync: "run directory sync",
        yes: "Enabled",
        no: "Disabled"
      },
      fields: {
        authEndpoint: "Authorization endpoint",
        authEndpointHint: "This endpoint is provided by the platform and cannot be customized",
        appId: "App ID",
        appIdHint: "App ID: Feishu Open Platform → [your app] → Base information → Credentials & basic information → App credentials → App ID",
        clientId: "Client ID",
        clientIdHint: "App ID: DingTalk Open Platform → App development → [your app] → Base information → Credentials & basic information (also labeled AppKey / SuiteKey)",
        secret: "App Secret",
        secretSaved: "Configured; leave blank to keep it",
        secretHint: "App secret: Feishu Open Platform → [your app] → Base information → Credentials & basic information → App credentials → App Secret",
        clientSecret: "Client Secret",
        clientSecretHint: "App secret: DingTalk Open Platform → App development → [your app] → Base information → Credentials & basic information (also labeled AppSecret / SuiteSecret)",
        corpId: "CorpId",
        agentId: "AgentId",
        redirects: "Redirect URIs",
        redirectsHintFeishu: "Add every address above to the app's Security settings → Redirect URLs in the Feishu developer console; otherwise the redirect flow may fail.",
        redirectsHintDingtalk: "Set the platform center domain (without a path) under Development configuration → Security settings → Callback domain in the DingTalk developer console, and enable the Contact.User.Read permission; otherwise the redirect flow may fail."
      },
      sync: {
        rootDeptId: "Root department ID",
        schedule: "Sync schedule",
        schedulePlaceholder: "For example 0 0 * * * *"
      },
      save: "Save",
      saved: "Third-party configuration saved",
      saveFailed: "Save failed. Try again later.",
      appIdRequired: "Enter an App ID",
      test: "Test connection",
      testing: "Testing…",
      testOk: "Connection succeeded",
      testFailed: "Connection failed",
      testNeedsSave: "Save the configuration first",
      copy: "Copy",
      copied: "Copied",
      copyFailed: "Copy failed",
      overview: {
        password: "Password",
        dragHint: "Drag the logo icons to reorder the sign-in page; changes take effect after saving",
        error: "The global configuration could not be loaded. Try again later.",
        retry: "Retry",
        title: "Overview",
        description: "Manage the enabled third-party platforms and the sign-in icon order; saved changes apply to the platform center sign-in page and the related console tabs.",
        platformSwitches: "Third-party platforms:",
        previewOrder: "Icon display order:"
      }
    },
    userGroups: {
      title: "User groups ({count})",
      filters: {
        name: "Group name",
        namePlaceholder: "Enter a group name",
        code: "Group code",
        codePlaceholder: "Enter a group code",
        status: "Status",
        statusAll: "All",
        statusNormal: "Normal",
        statusDisabled: "Disabled",
        search: "Search"
      },
      actions: {
        add: "Add",
        export: "Export",
        batchDelete: "Batch delete",
        batchLogout: "Sign out sessions",
        reset: "Reset"
      },
      table: {
        drag: "Reorder",
        name: "Group name",
        code: "Group code",
        status: "Status",
        memberCount: "Users",
        actions: "Actions",
        detail: "Details",
        edit: "Edit",
        delete: "Delete",
        empty: "No user groups yet",
        loading: "Loading user groups…",
        loadFailed: "Failed to load user groups. Please try again.",
        retry: "Retry",
        people: "{count} users",
        selectAll: "Select all groups"
      },
      detail: {
        title: "User group details",
        name: "Group name",
        code: "Group code",
        status: "Status",
        memberCount: "Users",
        createdAt: "Created",
        updatedAt: "Updated",
        members: "Members",
        loginName: "Login name",
        displayName: "Name",
        noMembers: "No members yet",
        close: "Close",
        loadFailed: "Failed to load the user group. Please try again."
      },
      form: {
        createTitle: "Add user group",
        editTitle: "Edit user group",
        name: "Group name",
        namePlaceholder: "Enter a group name",
        code: "Group code",
        codePlaceholder: "Enter a group code",
        status: "Status",
        save: "Save",
        saving: "Saving…",
        cancel: "Cancel",
        created: "User group created",
        updated: "User group updated",
        failed: "Save failed. Please try again.",
        nameRequired: "Enter a group name",
        codeRequired: "Enter a group code",
        invalidCode: "Use 1-64 letters, digits, '_' or '-'"
      },
      confirm: {
        deleteTitle: "Delete user group",
        deleteMessage: "Delete \"{name}\"? This cannot be undone.",
        batchDeleteTitle: "Delete user groups",
        batchDeleteMessage: "Delete the {count} selected user groups? This cannot be undone.",
        logoutTitle: "Sign out sessions",
        logoutMessage: "Sign out every member of the selected groups?",
        confirm: "Delete",
        logoutConfirm: "Sign out",
        cancel: "Cancel"
      },
      messages: {
        deleted: "User group deleted",
        deleteFailed: "Delete failed. Please try again.",
        exported: "Export completed",
        exportFailed: "Export failed. Please try again.",
        reorderFailed: "Failed to save the order. Please try again.",
        logoutDone: "Signed out {count} accounts",
        logoutFailed: "Sign-out failed. Please try again.",
        selectRequired: "Select user groups first"
      }
    },
    users: {
      title: "Users",
      filters: {
        id: "User ID",
        idPlaceholder: "Enter a user ID",
        name: "Name",
        namePlaceholder: "Enter a name",
        phone: "Phone",
        phonePlaceholder: "Enter a phone number",
        email: "Email",
        emailPlaceholder: "Enter an email",
        search: "Search",
        status: "Status",
        statusAll: "All",
        statusActive: "Active",
        statusDisabled: "Disabled",
        source: "Source",
        sourceAll: "All",
        sourceBackend: "Console",
        sourceSync: "Directory sync",
        departmentScope: "Organization scope",
        scopeSubtree: "Include children",
        scopeOwn: "This organization only",
        sort: "Sort",
        sortRecentCreated: "Recently created",
        sortRecentLogin: "Recently signed in",
        sortLoginCount: "Sign-in count"
      },
      organizations: {
        title: "Organizations",
        searchPlaceholder: "Search organizations",
        all: "All organizations",
        none: "No organization",
        empty: "No organizations yet",
        disabledSuffix: " (disabled)"
      },
      actions: {
        add: "Add",
        export: "Export",
        batchDelete: "Batch delete",
        batchLogout: "Sign out sessions",
        logoutAll: "Sign out all users",
        reset: "Reset"
      },
      table: {
        caption: "Users",
        id: "User ID",
        source: "Source",
        name: "Name",
        bindings: "Bindings",
        organizations: "Organizations",
        actions: "Actions",
        detail: "Details",
        view: "View",
        edit: "Edit",
        delete: "Delete",
        loginRecords: "Sign-in history",
        thirdPartyBindings: "Third-party bindings",
        editProfile: "Edit profile",
        changePassword: "Change password",
        empty: "No users yet",
        loading: "Loading users…",
        loadFailed: "Failed to load users. Please try again.",
        retry: "Retry",
        unbound: "Not bound",
        noOrganizations: "None",
        selectAll: "Select all users"
      },
      recycle: {
        title: "User recycle bin",
        actions: {
          batchRestore: "Batch restore",
          batchPurge: "Batch purge"
        },
        table: {
          restore: "Restore",
          purge: "Purge"
        },
        confirm: {
          restoreTitle: "Restore user",
          restoreMessage: "Restore \"{name}\"? The account becomes active again.",
          batchRestoreTitle: "Restore users",
          batchRestoreMessage: "Restore the {count} selected users?",
          purgeTitle: "Purge user",
          purgeMessage: "Permanently delete \"{name}\"? This cannot be undone.",
          batchPurgeTitle: "Purge users",
          batchPurgeMessage: "Permanently delete the {count} selected users? This cannot be undone.",
          confirm: "Confirm",
          cancel: "Cancel"
        },
        messages: {
          restored: "User restored",
          restoreFailed: "Restore failed. Please try again.",
          purged: "User permanently deleted",
          purgeFailed: "Purge failed. Please try again."
        }
      },
      detail: {
        title: "User details",
        basic: "Profile",
        loginName: "Login name",
        createdAt: "Created",
        lastLoginAt: "Last sign-in",
        loginCount: "Sign-in count",
        bindings: "Third-party bindings",
        recentLogins: "Recent sign-ins",
        noLogins: "No sign-in records",
        close: "Close",
        loadFailed: "Failed to load the user. Please try again.",
        bound: "Bound",
        loginSuccess: "Succeeded",
        loginFailed: "Failed"
      },
      form: {
        createTitle: "Add user",
        editTitle: "Edit profile",
        passwordTitle: "Change password",
        loginName: "Login name",
        loginNamePlaceholder: "Enter a login name",
        displayName: "Name",
        displayNamePlaceholder: "Enter a name",
        password: "Password",
        passwordPlaceholder: "At least 12 characters",
        newPassword: "New password",
        newPasswordPlaceholder: "At least 12 characters",
        save: "Save",
        saving: "Saving…",
        cancel: "Cancel",
        created: "User created",
        updated: "Profile updated",
        passwordUpdated: "Password updated",
        failed: "Save failed. Please try again.",
        loginNameRequired: "Enter a login name",
        displayNameRequired: "Enter a name",
        passwordRequired: "Enter a password"
      },
      confirm: {
        deleteTitle: "Delete user",
        deleteMessage: "Delete \"{name}\"? The account is disabled and signed out; this cannot be undone.",
        batchDeleteTitle: "Delete users",
        batchDeleteMessage: "Delete the {count} selected users? This cannot be undone.",
        logoutTitle: "Sign out sessions",
        logoutMessage: "Sign out the selected users?",
        logoutAllTitle: "Sign out all users",
        logoutAllMessage: "Sign out every user?",
        confirm: "Confirm",
        cancel: "Cancel",
        logoutConfirm: "Sign out"
      },
      messages: {
        deleted: "User deleted",
        deleteFailed: "Delete failed. Please try again.",
        exported: "Export completed",
        exportFailed: "Export failed. Please try again.",
        logoutDone: "Signed out {count} accounts",
        logoutFailed: "Sign-out failed. Please try again.",
        selectRequired: "Select users first",
        invalidId: "The user ID must be a number"
      }
    },
    organization: {
      title: "Organizations",
      filters: {
        name: "Organization name",
        namePlaceholder: "Enter a organization name",
        code: "Organization code",
        codePlaceholder: "Enter a organization code",
        status: "Status",
        statusAll: "All",
        statusNormal: "Normal",
        statusDisabled: "Disabled",
        statusInherit: "Inherited",
        search: "Search"
      },
      actions: {
        add: "Add",
        export: "Export",
        batchDelete: "Batch delete",
        batchLogout: "Sign out sessions",
        expand: "Expand/collapse",
        reset: "Reset"
      },
      table: {
        caption: "Organizations",
        drag: "Reorder",
        name: "Name",
        code: "Code",
        status: "Status",
        memberCount: "Users",
        actions: "Actions",
        detail: "Details",
        edit: "Edit",
        addChild: "Add child",
        delete: "Delete",
        empty: "No organizations yet",
        loading: "Loading organizations…",
        loadFailed: "Failed to load organizations. Please try again.",
        retry: "Retry",
        inheritSuffix: "(inherited)",
        people: "{count} users",
        selectAll: "Select all organizations",
        expandNode: "Expand children",
        collapseNode: "Collapse children"
      },
      form: {
        createTitle: "Add organization",
        createChildTitle: "Add child organization",
        editTitle: "Edit organization",
        detailTitle: "Organization details",
        name: "Organization name",
        namePlaceholder: "Enter a organization name",
        code: "Organization code",
        codePlaceholder: "Enter a organization code",
        status: "Status",
        parent: "Parent organization",
        rootParent: "None (top level)",
        memberCount: "Users",
        createdAt: "Created",
        updatedAt: "Updated",
        save: "Save",
        saving: "Saving…",
        cancel: "Cancel",
        close: "Close",
        created: "Organization created",
        updated: "Organization updated",
        failed: "Save failed. Please try again.",
        nameRequired: "Enter a organization name",
        codeRequired: "Enter a organization code",
        invalidCode: "Use 1-64 letters, digits, '_' or '-'",
        parentUnavailable: "Select a valid parent organization"
      },
      confirm: {
        deleteTitle: "Delete organization",
        deleteMessage: "Delete \"{name}\" and all of its sub-organizations? This cannot be undone.",
        batchDeleteTitle: "Delete organizations",
        batchDeleteMessage: "Delete the {count} selected organizations (including sub-organizations)? This cannot be undone.",
        logoutTitle: "Sign out sessions",
        logoutMessage: "Sign out every user in the selected organizations (including sub-organizations)?",
        logoutConfirm: "Sign out",
        confirm: "Delete",
        cancel: "Cancel"
      },
      messages: {
        deleted: "Organization deleted",
        deleteFailed: "Delete failed. Please try again.",
        exported: "Export completed",
        exportFailed: "Export failed. Please try again.",
        reorderFailed: "Failed to save the order. Please try again.",
        logoutDone: "Signed out {count} accounts",
        logoutFailed: "Sign-out failed. Please try again.",
        selectRequired: "Select organizations first"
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