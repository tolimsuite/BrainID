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
        oauthApps: "Open app settings",
        oauthAuthorizations: "Authorizations",
        oauthAudit: "Call audit",
        integrationPlatforms: "Platform settings",
        integrationBindings: "Bindings",
        integrationAuthorizations: "Authorizations",
        verificationSecurity: "Verification security",
        smsVerification: "SMS codes",
        emailVerification: "Email codes",
        verificationRecords: "Send records",
        verificationTemplates: "Message templates",
        inboundSync: "Inbound sync",
        outboundSync: "Outbound sync",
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
    applications: {
      title: "Applications",
      filters: {
        id: "Application ID",
        idPlaceholder: "Enter an application ID",
        clientId: "Application code",
        clientIdPlaceholder: "Enter an application code",
        name: "Application name",
        namePlaceholder: "Enter an application name",
        status: "Status",
        statusAll: "All",
        statusActive: "Enabled",
        statusDisabled: "Disabled",
        visibility: "Visibility",
        visibilityAll: "All",
        visibilityPublic: "Public",
        visibilityPrivate: "Private",
        push: "Message delivery",
        pushAll: "All",
        pushYes: "Receiving",
        pushNo: "Not receiving",
        sort: "Sort",
        sortDefault: "Default",
        sortLatest: "Newest first",
        sortEarliest: "Oldest first",
        sortStatus: "Status",
        sortVisibility: "Visibility",
        search: "Search"
      },
      actions: {
        add: "Add",
        export: "Export",
        batchDelete: "Batch delete",
        clearCache: "Clear application caches",
        reset: "Reset"
      },
      table: {
        id: "Application ID",
        clientId: "Application code",
        name: "Application name",
        intro: "Introduction",
        redirects: "Authorized URLs",
        status: "Status",
        actions: "Actions",
        view: "Details",
        edit: "Edit",
        delete: "Delete",
        enabled: "Enabled",
        disabled: "Disabled",
        empty: "No applications yet",
        loading: "Loading applications…",
        loadFailed: "Failed to load applications. Please try again.",
        retry: "Retry",
        selectAll: "Select all applications"
      },
      form: {
        createTitle: "Add an application",
        editTitle: "Edit application",
        id: "Application ID",
        clientId: "Application code",
        clientIdPlaceholder: "e.g. ssp-client3",
        name: "Application name",
        logo: "Application icon",
        logoUpload: "Upload",
        logoHint: "PNG/JPG, square recommended, up to 300KB",
        intro: "Introduction",
        secret: "Application secret",
        secretPlaceholder: "Enter the application secret",
        secretSaved: "Configured; leave blank to keep it",
        random: "Generate",
        homeUrl: "Home page URL",
        oneKeyLoginUrl: "One-key sign-in URL",
        oneKeyLoginHint: "Used to sign users in automatically when they open the sub-platform from the platform center",
        redirects: "Authorized URLs",
        addRedirect: "Add",
        removeRedirect: "Remove",
        redirectHint: "A wildcard is allowed only at the end and must follow / or :, e.g. http://127.0.0.1:* or https://a.com/*",
        status: "Status",
        statusHint: "Users can sign in only while the application is enabled",
        visibility: "Visibility",
        publicApp: "Public",
        privateApp: "Private",
        visibilityHint: "Public applications are open to every user; private ones only to authorized users",
        receivePush: "Message delivery",
        pushYes: "Receiving",
        pushNo: "Not receiving",
        pushHint: "Mode-3 integrations depend on message delivery to complete single logout",
        pushUrl: "Push URL",
        pushLogout: "Single logout delivery",
        pushLogoutLabel: "Receive every message type including single logout",
        directTicket: "Direct ticket permission",
        directTicketLabel: "Allow the application to issue ticket codes directly (for apps and mini programs)",
        proxyCaptcha: "Proxy captcha permission",
        proxyCaptchaLabel: "Allow the application to sign slider captcha tokens on behalf of the auth center (trusted applications only)",
        save: "Confirm",
        saving: "Saving…",
        cancel: "Cancel",
        required: "Fill in the required fields",
        invalidCode: "Use 2-64 lowercase letters, digits or . _ -, starting with a letter",
        redirectRequired: "Enter at least one authorized URL",
        secretRequired: "Enter the application secret",
        pushUrlRequired: "A push URL is required when message delivery is enabled",
        logoTooLarge: "The icon must not exceed 300KB",
        logoInvalid: "Select an image file",
        logoRequired: "Upload an application icon",
        created: "Application created",
        updated: "Application updated",
        failed: "Save failed. Please try again."
      },
      detail: {
        title: "Application details",
        basic: "Basic information",
        authorization: "Authorization",
        id: "Application ID",
        clientId: "Application code",
        name: "Application name",
        intro: "Introduction",
        status: "Status",
        visibility: "Visibility",
        createdAt: "Created",
        secret: "Application secret",
        secretConfigured: "Configured (not readable)",
        homeUrl: "Home page URL",
        redirects: "Authorized URLs",
        oneKeyLoginUrl: "One-key sign-in URL",
        push: "Message delivery",
        pushUrl: "Push URL",
        enabled: "Yes",
        disabled: "No",
        directTicket: "Direct ticket permission",
        proxyCaptcha: "Proxy captcha permission",
        close: "Close",
        loadFailed: "Failed to load the application. Please try again."
      },
      confirm: {
        deleteTitle: "Delete application",
        deleteMessage: "Delete \"{name}\"? This cannot be undone.",
        batchDeleteTitle: "Delete applications",
        batchDeleteMessage: "Delete the {count} selected applications? This cannot be undone.",
        confirm: "Delete",
        cancel: "Cancel"
      },
      messages: {
        deleted: "Application deleted",
        deleteFailed: "Delete failed. Please try again.",
        exported: "Export completed",
        exportFailed: "Export failed. Please try again.",
        cacheCleared: "Application caches cleared",
        cacheClearFailed: "Failed to clear the caches. Please try again.",
        statusUpdated: "Application status updated",
        statusFailed: "Failed to update the status. Please try again.",
        invalidId: "The application ID must be a number"
      }
    },
    accessControl: {
      title: "Access control",
      application: "Application",
      applicationPlaceholder: "Select an application",
      selectApplicationHint: "Select an application before configuring access control.",
      publicHint: "Public applications are open to every user; the grant list applies to private applications only.",
      tabs: {
        organizations: "Organizations",
        users: "Users",
        groups: "User groups"
      },
      actions: {
        edit: "Edit grants",
        remove: "Remove"
      },
      table: {
        name: "Name",
        secondary: "Identifier",
        actions: "Actions",
        empty: "No granted targets"
      },
      summary: "{count} granted",
      picker: {
        titleOrganizations: "Select organizations",
        titleUsers: "Select users",
        titleGroups: "Select user groups",
        searchPlaceholder: "Search",
        empty: "No options",
        confirm: "Confirm",
        cancel: "Cancel"
      },
      messages: {
        saved: "Grants updated",
        saveFailed: "Failed to update grants. Please try again.",
        loadFailed: "Failed to load the access control data. Please try again."
      }
    },
    openPlatform: {
      settings: {
        title: "Open app settings",
        save: "Save",
        fields: {
          showInPlatformCenter: "Platform center visibility",
          show: "Show",
          hide: "Hide",
          showHint: "The \"all open applications\" view",
          applicationQuota: "Third-party application quota",
          quotaPrefix: "Each account may apply for at most",
          quotaSuffix: "third-party applications",
          qualification: "Application qualifications",
          qualificationRequired: "Required",
          qualificationOptional: "Optional",
          qualificationHint: "Qualification details",
          qualificationPrompt: "Qualification prompt",
          qualificationPromptPlaceholder: "Describe the business need and upload the business license",
          qualificationPromptHint: "Shown to third parties when applying, so they know which qualification materials to upload for administrator review",
          reviewPolicy: "Application review policy",
          autoApprove: "Auto approve",
          manualReview: "Manual review",
          autoReject: "Auto reject",
          rejectionMessage: "Auto rejection message",
          rejectionMessagePlaceholder: "The submitted qualifications are incomplete; please complete the company profile",
          rejectionMessageHint: "The applicant receives this message as an in-app notification when the application is rejected",
          refreshTokenStrategy: "Refresh-Token strategy",
          rotate: "Issue a new refresh token each time",
          reuse: "Reuse the current refresh token",
          refreshTokenHint: "Users must re-authorize once the refresh token expires",
          accessTokenTtlSeconds: "Access-Token TTL",
          refreshTokenTtlSeconds: "Refresh-Token TTL",
          clientTokenTtlSeconds: "Client-Token TTL",
          lowerClientTokenTtlSeconds: "Lower-Client-Token TTL",
          ttlHint: "Default {name} TTL for third-party applications:",
          seconds: "seconds"
        },
        messages: {
          saved: "Open app settings saved",
          saveFailed: "Failed to save the settings. Please try again.",
          loadFailed: "Failed to load the settings. Please try again.",
          invalidQuota: "The quota must be an integer between 1 and 1000",
          invalidTtl: "Each TTL must be between 60 and 31536000 seconds"
        }
      },
      authorizations: {
        title: "Authorization records",
        count: "{count} authorization records",
        filters: {
          application: "Application",
          applicationAll: "All applications",
          keyword: "Keyword",
          keywordPlaceholder: "Search account or application",
          grantType: "Grant type"
        },
        grants: {
          authorizationCode: "Authorization code",
          clientCredentials: "Client credentials",
          refreshToken: "Refresh token",
          deviceCode: "Device code"
        },
        table: {
          application: "Application",
          principal: "Authorized user",
          grantType: "Grant type",
          scopes: "Scopes",
          issuedAt: "Issued at",
          accessExpiresAt: "Access token expiry",
          actions: "Actions",
          empty: "No authorization records"
        },
        status: {
          active: "Active",
          expired: "Expired"
        },
        actions: {
          revoke: "Revoke"
        },
        confirm: {
          title: "Revoke authorization",
          message: "Revoke the authorization of \"{name}\"? The user will need to authorize again.",
          confirm: "Revoke",
          cancel: "Cancel"
        },
        messages: {
          revoked: "Revoked {count} authorization records",
          revokeFailed: "Failed to revoke the authorization. Please try again.",
          loadFailed: "Failed to load the authorization records. Please try again."
        }
      }
    },
    integrationBindings: {
      title: "Binding records",
      count: "{count} binding records",
      filters: {
        provider: "Provider",
        keywordPlaceholder: "Search account or external id"
      },
      table: {
        account: "Account",
        provider: "Provider",
        externalId: "External id",
        boundAt: "Bound at",
        updatedAt: "Updated at",
        empty: "No binding records"
      },
      messages: {
        loadFailed: "Failed to load the binding records. Please try again."
      }
    },
    integrationAuthorizations: {
      title: "Authorization records",
      count: "{count} authorization records",
      unlinked: "Unlinked identity",
      filters: {
        provider: "Provider",
        outcome: "Result",
        keywordPlaceholder: "Search account"
      },
      table: {
        account: "Account",
        provider: "Provider",
        reason: "Reason",
        empty: "No authorization records"
      },
      messages: {
        loadFailed: "Failed to load the authorization records. Please try again."
      }
    },
    verificationSecurity: {
      title: "Verification code security",
      save: "Save",
      tabs: {
        antiAbuse: "Anti-abuse parameters"
      },
      fields: {
        ipDailyLimit: "IP rate limit",
        ipPrefix: "Each IP may send at most",
        ipSuffix: "codes in 24 hours",
        ipHint: "Rolling 24-hour window; SMS and email codes count together",
        smsDailyLimit: "SMS rate limit",
        smsPrefix: "Each phone number may send at most",
        smsSuffix: "codes in 24 hours",
        smsHint: "Rolling 24-hour window; SMS only",
        emailDailyLimit: "Email rate limit",
        emailPrefix: "Each mailbox may send at most",
        emailSuffix: "codes in 24 hours",
        emailHint: "Rolling 24-hour window; email only",
        sendIntervalSeconds: "Send interval",
        intervalPrefix: "After a client sends a code, it must wait",
        intervalSuffix: "seconds before sending the next one",
        codeTtlSeconds: "Code lifetime",
        ttlPrefix: "A verification code is valid for:",
        ttlSuffix: "seconds",
        ttlHint: "In seconds; the code cannot be used after it expires",
        maxAttempts: "Attempt limit",
        attemptsPrefix: "A verification code may be tried at most",
        attemptsSuffix: "times",
        attemptsHint: "Once the attempts are exhausted, the code is invalid and a new one is required"
      },
      messages: {
        saved: "Verification code security settings saved",
        saveFailed: "Failed to save the settings. Please try again.",
        loadFailed: "Failed to load the settings. Please try again.",
        invalidFields: "Check the inputs; some values are out of range"
      }
    },
    verificationChannels: {
      save: "Save",
      secretPlaceholder: "Configured; leave blank to keep",
      userAuthorization: "User authorization",
      sections: {
        ram: "RAM credentials",
        accessKeys: "Access keys",
        business: "Business configuration"
      },
      test: {
        label: "Test send",
        action: "Test send",
        hint: "Save the configuration before testing"
      },
      messages: {
        saved: "Configuration saved",
        saveFailed: "Failed to save the configuration. Please try again.",
        loadFailed: "Failed to load the configuration. Please try again.",
        invalid: "Fill in the required fields and every secret",
        testPassed: "Configuration validated",
        testFailed: "Configuration validation failed; check the settings"
      }
    },
    verificationSms: {
      title: "SMS verification configuration",
      tabs: {
        general: "General",
        aliyun: "Alibaba Cloud SMS",
        tencent: "Tencent Cloud SMS"
      },
      general: {
        bannerTitle: "SMS verification configuration",
        bannerDescription: "SMS codes are used for sign-in, phone binding, password recovery and account rebinding.",
        provider: "SMS provider"
      },
      bannerTitles: {
        aliyun: "Alibaba Cloud SMS",
        tencent: "Tencent Cloud SMS"
      },
      banners: {
        aliyun: "Integrate Alibaba Cloud SMS. Create a RAM user first, then create a signature and template in the SMS console.",
        tencent: "Integrate Tencent Cloud SMS. Create a CAM user first, then create an application, signature and template in the SMS console."
      },
      fields: {
        accessKeyId: "AccessKey ID",
        accessKeySecret: "AccessKey Secret",
        secretId: "SecretId",
        secretKey: "SecretKey",
        region: "Region",
        sdkAppId: "SdkAppId",
        signature: "Signature",
        templateCode: "Template code",
        templateId: "Template ID"
      },
      hints: {
        aliyunAccessKeyId: "RAM console → Users → [your user] → Authentication → Create AccessKey → AccessKey ID",
        aliyunAccessKeySecret: "The AccessKey Secret shown once together with the AccessKey ID.",
        aliyunSignature: "SMS console → Domestic messages → Signature management. Enter the approved signature without 【】",
        aliyunTemplateCode: "SMS console → Domestic messages → Template management → Template code",
        tencentSecretId: "CAM console → Users → [your user] → API keys → Create key → SecretId",
        tencentSecretKey: "The SecretKey shown once on creation; it cannot be viewed later and must be recreated if lost",
        tencentRegion: "One of ap-beijing, ap-guangzhou, ap-nanjing. Use the region ID, not the Chinese name.",
        tencentSdkAppId: "SMS console → Application management → Application list. Enter the SDK AppID",
        tencentSignature: "SMS console → Signature management → [your signature] → Signature content",
        tencentTemplateId: "SMS console → Body template management → [your template] → Template ID"
      },
      info: {
        aliyun: "Grant AliyunDysmsFullAccess to the sub-user in RAM console → Identity management → Users → [sub-user] → Permissions → Add permission.",
        tencent: "Grant QcloudSMSFullAccess to the sub-user in CAM console → Users → [sub-user] → Permissions → Add policy."
      }
    },
    verificationEmail: {
      title: "Email verification configuration",
      tabs: {
        general: "General",
        smtp: "Custom SMTP",
        directmail: "Alibaba Cloud DirectMail",
        ses: "Tencent Cloud SES"
      },
      general: {
        bannerTitle: "Email verification configuration",
        bannerDescription: "Email codes are used for sign-in and account rebinding.",
        provider: "Email provider"
      },
      bannerTitles: {
        smtp: "Custom SMTP",
        directmail: "Alibaba Cloud DirectMail",
        ses: "Tencent Cloud SES"
      },
      banners: {
        smtp: "Fill in the SMTP details from your email provider. Use email push for high volume. SSL usually uses 465, STARTTLS usually 587",
        directmail: "Integrate Alibaba Cloud DirectMail. Create a RAM user first, then create a sender address in the DirectMail console.",
        ses: "Integrate Tencent Cloud SES. Create a CAM user first, then create a sender address in the SES console."
      },
      optionalPlaceholder: "Optional",
      fields: {
        host: "Host",
        port: "Port",
        encryption: "Encryption",
        account: "Account",
        password: "Password",
        fromAddress: "From address",
        fromName: "Sender name",
        accessKeyId: "AccessKey ID",
        accessKeySecret: "AccessKey Secret",
        secretId: "SecretId",
        secretKey: "SecretKey",
        region: "Region",
        templateId: "Template ID"
      },
      hints: {
        smtpHost: "SMTP server address provided by your email provider",
        smtpPort: "Numeric. SSL usually 465, STARTTLS usually 587",
        smtpAccount: "The SMTP login account, usually the full email address",
        smtpPassword: "The SMTP password or app password from the provider, not the web login password",
        smtpFromAddress: "The From address recipients see; it must belong to the same mailbox as the account",
        fromName: "Optional; shown in front of the from address",
        aliyunAccessKeyId: "RAM console → Users → [your user] → Authentication → Create AccessKey → AccessKey ID",
        aliyunAccessKeySecret: "The AccessKey Secret shown once together with the AccessKey ID.",
        directmailFromAddress: "DirectMail console → Email settings → Sender address",
        tencentSecretId: "CAM console → Users → [your user] → API keys → Create key → SecretId",
        tencentSecretKey: "The SecretKey shown once on creation; it cannot be viewed later and must be recreated if lost",
        sesRegion: "Defaults to ap-guangzhou. Use the region ID, not the Chinese name",
        sesFromAddress: "SES console → Email configuration → Sender address. Use a verified address",
        sesTemplateId: "SES console → Email configuration → Template → Template ID. Use {{code}} as the variable in new templates"
      },
      info: {
        directmail: "Grant AliyunDirectMailFullAccess to the sub-user in RAM console → Identity management → Users → [sub-user] → Permissions → Add permission.",
        ses: "Grant QcloudSESFullAccess to the sub-user in CAM console → Users → [sub-user] → Permissions → Add policy."
      }
    },
    verificationRecords: {
      title: "Verification code records",
      filters: { id: "Data ID", requestIp: "Request IP", recipient: "Recipient", code: "Code", channel: "Channel", status: "Status", business: "Business", sort: "Sort" },
      channel: { sms: "SMS", email: "Email" },
      status: { sent: "Sent", verified: "Verified", failed: "Failed" },
      sort: { recent: "Recent", verified: "Verified time", attempts: "Attempts" },
      businesses: {
        sms_login: "SMS sign-in", sms_bind: "Bind phone", sms_change: "Change phone", sms_change_password: "Change password (SMS)", sms_recover: "Recover password (SMS)",
        email_login: "Email sign-in", email_bind: "Bind email", email_change: "Change email", email_change_password: "Change password (email)", email_recover: "Recover password (email)"
      },
      providers: { local: "Local simulation", aliyun: "Alibaba Cloud", tencent: "Tencent Cloud", smtp: "Custom SMTP", directmail: "Alibaba Cloud", ses: "Tencent Cloud" },
      table: { id: "Data ID", requestIp: "Request IP", channel: "Channel", sendProvider: "Send provider", business: "Business", recipient: "Recipient", code: "Code", message: "Message", status: "Status", sentAt: "Sent at", verifiedAt: "Verified at", actions: "Actions", selectAll: "Select all" },
      actions: { delete: "Delete", batchDelete: "Batch delete" },
      messages: { deleted: "Records deleted", deleteFailed: "Failed to delete the records.", deleteTitle: "Delete verification records", deleteMessage: "Delete {count} records?" }
    },
    verificationTemplates: {
      title: "Message templates",
      save: "Save",
      subject: "Email subject",
      variables: "Variables",
      variableNames: {
        code: "Verification code",
        expireMinutes: "Validity minutes",
        appName: "Application name"
      },
      preview: "Live preview",
        previewTo: "To: user <user@example.com>",
      restore: "Restore defaults",
      tabs: { sms: "SMS template", email: "Email template" },
      messages: { saved: "Template saved", saveFailed: "Failed to save the template." }
    },
    syncInbound: {
      title: "Inbound push",
      save: "Save",
      add: "[ + Add ]",
      delete: "Delete",
      generate: "Generate",
      seconds: "seconds",
      enabledOn: "Receive user data pushed from other systems (enabled)",
      enabledOff: "Receive user data pushed from other systems (disabled)",
      decryptOn: "Decrypt received data with SM4 (enabled)",
      decryptOff: "Decrypt received data with SM4 (disabled)",
      rulesText: "When user data changes in your other systems, they push it here in real time. Supported actions:",
      rulesHint: "See the API documentation for detailed push rules.",
      ipsHint: "Only pushes from these IPs are accepted; others are ignored. Use * to allow every IP.",
      sm4Hint: "16 letters or digits. The pushing system must use the same key",
      signHint: "Arbitrary random string used to prevent tampering; the pushing system must sign with the same algorithm and key",
      skewHint: "Allowed timestamp skew for signatures, covering clock differences. Default 900 seconds (15 minutes)",
      sections: { basic: "Basic configuration", security: "Transport security" },
      fields: {
        enabled: "Inbound push", rules: "Push rules", allowedIps: "Allowed IPs",
        decrypt: "Decrypt data", sm4Key: "SM4 key", signKey: "Signing key", timeSkew: "Timestamp skew"
      },
      actions: {
        create: "User created", delete: "User deleted", profile: "Profile updated",
        password: "Password updated", query: "User query (read-only)"
      },
      messages: {
        saved: "Sync settings saved", saveFailed: "Failed to save the settings.",
        loadFailed: "Failed to load the settings.", invalid: "Timestamp skew must be 1-86400 seconds"
      }
    },
    syncOutbound: {
      title: "Outbound broadcast",
      save: "Save",
      add: "[ + Add ]",
      delete: "Delete",
      generate: "Generate",
      enabledOn: "Push user data to other systems on change (enabled)",
      enabledOff: "Push user data to other systems on change (disabled)",
      encryptOn: "Encrypt broadcast data with SM4 (enabled)",
      encryptOff: "Encrypt broadcast data with SM4 (disabled)",
      rulesText: "When user data changes in this system, it is pushed to other systems in real time. Supported actions:",
      rulesHint: "See the API documentation for detailed broadcast rules.",
      syncUrlHint: "The receiver must return a specific payload; otherwise the sync fails and the local change is aborted.",
      asyncUrlsHint: "The receiver does not need to return a payload; failures never abort the local change.",
      sm4Hint: "16 letters or digits. The receiving system must use the same key",
      signHint: "Arbitrary random string used to prevent tampering; the receiver verifies with the same algorithm and key",
      sections: { basic: "Basic configuration", security: "Transport security" },
      fields: {
        enabled: "Outbound broadcast", rules: "Broadcast rules", syncUrl: "Synchronous URL", asyncUrls: "Asynchronous URLs",
        encrypt: "Encrypt data", sm4Key: "SM4 key", signKey: "Signing key"
      },
      actions: {
        create: "User created", delete: "User deleted", profile: "Profile updated", password: "Password updated"
      },
      messages: {
        saved: "Broadcast settings saved", saveFailed: "Failed to save the settings.", loadFailed: "Failed to load the settings."
      }
    },
    systemGlobal: {
      title: "Global parameters",
      save: "Save",
      fields: {
        recoverPasswordEnabled: "Password recovery",
        passwordLoginEnabled: "Password sign-in",
        phoneLoginEnabled: "Phone sign-in",
        emailLoginEnabled: "Email sign-in"
      },
      hints: {
        recoverPasswordEnabled: "Allow users who forgot their password to reset it via phone",
        passwordLoginEnabled: "Show the password sign-in entry on the login page: account id / nickname / phone / email + password",
        phoneLoginEnabled: "Show the phone sign-in entry on the login page: phone + verification code",
        emailLoginEnabled: "Show the email sign-in entry on the login page: email + verification code"
      },
      messages: { saved: "Global parameters saved", saveFailed: "Failed to save the parameters.", loadFailed: "Failed to load the parameters." }
    },
    systemSession: {
      title: "Session parameters",
      save: "Save",
      seconds: "seconds",
      unlimited: "Unlimited",
      limited: "Limited",
      sessionValidityPrefix: "Each sign-in is valid for",
      activePrefix: "A session idles for",
      activeSuffix: "seconds without activity before it is signed out",
      activeHint: "Enabling the idle limit requires the code option sa-token-admin.dynamic-active-timeout; its current value is ",
      activeHintState: "false (disabled)",
      maxLoginPrefix: "One account may sign in on at most",
      maxLoginSuffix: "clients at once; older sessions are signed out first",
      lockoutPrefix: "The same account within",
      lockoutMiddle: "hours, after",
      lockoutSuffix: "failed sign-ins enters the locked state and sign-in is blocked",
      sections: { control: "Session control", throttle: "Login throttling" },
      fields: { sessionValidity: "Session validity", activeTimeout: "Idle timeout", maxLoginCount: "Max concurrent sign-ins", lockout: "Login lockout" },
      presets: { "1h": "1 hour", "6h": "6 hours", "1d": "1 day", "7d": "7 days", "30d": "30 days", "1y": "1 year", custom: "Custom" },
      messages: { saved: "Session parameters saved", saveFailed: "Failed to save the parameters.", loadFailed: "Failed to load the parameters.", invalid: "Check the numeric ranges" }
    },
    systemPassword: {
      title: "Password parameters",
      save: "Save",
      digit: "Digits",
      letter: "Letters",
      special: "Special characters",
      store: "Store",
      skip: "Do not store",
      lengthPrefix: "Password length must be between",
      lengthSuffix: "characters",
      classPrefix: "Passwords must contain at least",
      classMiddle: "of [",
      classSuffix: "classes",
      expiryPrefix: "When a user has not changed the password for",
      expirySuffix: "days, a reminder is shown on every sign-in",
      remindPrefix: "Start reminding",
      remindSuffix: "days before the password expires",
      storagePrefix: "In the database",
      storageSuffix: "the plaintext password",
      storageHint: "The encrypted digest is always stored; this option only adds the plaintext copy. It applies to the next registration or password change; existing users are unaffected.",
      iterationsSuffix: "iterations",
      iterationsHint: "Default 100000. Higher values are harder to brute-force but slow sign-in and password changes; only new or changed passwords use the new value.",
      sections: { strength: "Password strength", expiry: "Password expiry", storage: "Password storage" },
      fields: { length: "Password length", strength: "Password strength", expiry: "Password expiry", remind: "Advance reminder", storage: "Password storage", iterations: "Iterations" },
      messages: { saved: "Password parameters saved", saveFailed: "Failed to save the parameters.", loadFailed: "Failed to load the parameters." }
    },
    systemCaptcha: {
      title: "Slider captcha",
      save: "Save",
      test: "Test",
      popup: "Show slider",
      bannerTitle: "Slider captcha",
      bannerDescription: "Require the slider captcha before sign-in, code sending and other critical actions to block scripted bulk calls.",
      sections: { admin: "Management console", center: "Authentication center" },
      fields: {
        adminLogin: "Login page",
        passwordLogin: "Password sign-in",
        phoneLogin: "Phone sign-in",
        emailLogin: "Email sign-in",
        recoverPassword: "Password recovery",
        bindPhone: "Bind phone",
        securityVerify: "Security verification",
        changePhone: "Change phone",
        changeEmail: "Change email"
      },
      hints: {
        adminLogin: "Validated on console sign-in",
        phoneLogin: "Before sending a code",
        emailLogin: "Before sending a code",
        recoverPassword: "Before sending a code",
        bindPhone: "Before sending a code",
        securityVerify: "Before sending a code for phone/email change, password change, or third-party binding",
        changePhone: "After security verification, before texting the new phone",
        changeEmail: "After security verification, before emailing the new mailbox"
      },
      messages: { saved: "Captcha settings saved", saveFailed: "Failed to save the settings.", loadFailed: "Failed to load the settings.", testHint: "Try the slider on the login page" }
    },
    logs: {
      common: {
        keyword: "Keyword",
        keywordPlaceholder: "Search account, target or details",
        outcome: "Result",
        all: "All",
        success: "Success",
        failure: "Failure",
        from: "From",
        to: "To",
        search: "Search",
        reset: "Reset",
        export: "Export",
        exported: "Export completed",
        exportFailed: "Failed to export logs. Please try again.",
        loadFailed: "Failed to load logs. Please try again.",
        retry: "Retry",
        time: "Time",
        ip: "IP",
        details: "Details",
        empty: "No logs",
        account: "Account",
        result: "Result",
        status: "Status",
        count: "{count} log entries",
        invalidRange: "The start date must not be after the end date"
      },
      methods: {
        password: "Password",
        verification_code: "Verification code",
        external: "External provider"
      },
      channels: {
        email: "Email",
        sms: "SMS",
        feishu: "Feishu",
        dingtalk: "DingTalk"
      },
      reasons: {
        BAD_CREDENTIALS: "Invalid account or password",
        ACCOUNT_DISABLED: "Account disabled",
        LOCKED: "Too many attempts; account locked",
        CODE_SUBJECT_NOT_BOUND: "The verification subject is not bound to an account",
        CODE_NOT_FOUND: "The verification code does not exist or has expired",
        CODE_MISMATCH: "Incorrect verification code",
        CODE_EXPIRED: "Verification code expired",
        CODE_ATTEMPTS_EXCEEDED: "Too many verification code attempts",
        UNKNOWN: "Unknown reason"
      },
      targetTypes: {
        account: "Account",
        application: "Application",
        organization: "Organization",
        user_group: "User group",
        platform: "Platform"
      },
      triggers: {
        manual: "Manual",
        scheduled: "Scheduled"
      },
      events: {
        LOGIN_SUCCEEDED: "Sign-in succeeded",
        LOGIN_FAILED: "Sign-in failed",
        TOKEN_ISSUED: "Token issued",
        TOKEN_REVOKED: "Token revoked",
        ACCOUNT_DISABLED: "Account disabled",
        PERMISSION_CHANGED: "Permission changed",
        IDENTITY_LINKED: "Identity linked",
        PASSWORD_RESET_SUCCEEDED: "Password reset succeeded",
        PASSWORD_RESET_FAILED: "Password reset failed",
        ORGANIZATION_CREATED: "Organization created",
        ORGANIZATION_UPDATED: "Organization updated",
        ORGANIZATION_DELETED: "Organization deleted",
        ORGANIZATION_BATCH_DELETED: "Organizations batch deleted",
        ORGANIZATION_REORDERED: "Organizations reordered",
        ORGANIZATION_SESSIONS_LOGGED_OUT: "Organization member sessions revoked",
        USER_GROUP_CREATED: "User group created",
        USER_GROUP_UPDATED: "User group updated",
        USER_GROUP_DELETED: "User group deleted",
        USER_GROUP_REORDERED: "User groups reordered",
        USER_GROUP_SESSIONS_LOGGED_OUT: "User group sessions revoked",
        USER_CREATED: "User created",
        USER_PROFILE_UPDATED: "User profile updated",
        USER_PASSWORD_RESET: "User password reset",
        USER_DELETED: "User deleted",
        USER_RESTORED: "User restored",
        USER_PURGED: "User purged",
        USER_SESSIONS_LOGGED_OUT: "User sessions revoked",
        USER_ALL_SESSIONS_LOGGED_OUT: "All user sessions revoked",
        APPLICATION_CREATED: "Application created",
        APPLICATION_UPDATED: "Application updated",
        APPLICATION_STATUS_UPDATED: "Application status updated",
        APPLICATION_DELETED: "Application deleted",
        APPLICATION_CACHE_CLEARED: "Application cache cleared",
        APPLICATION_ACCESS_UPDATED: "Application access updated",
        APPLICATION_LINKS_UPDATED: "Application links updated",
        PLATFORM_INTEGRATION_UPDATED: "Platform integration updated",
        PLATFORM_INTEGRATION_TESTED: "Platform integration tested",
        PLATFORM_LOGIN_SETTINGS_UPDATED: "Login settings updated",
        TOKEN_INTROSPECTED: "Token introspected",
        TOKEN_REQUEST_REJECTED: "Token request rejected",
        CLIENT_AUTHENTICATION_REJECTED: "Client authentication rejected",
        SESSION_LOGGED_OUT: "Session logged out",
        SESSION_LOGOUT_REJECTED: "Logout rejected",
        AUTHORIZATION_REVOKED: "Authorization revoked",
        OPEN_APP_SETTINGS_UPDATED: "Open app settings updated",
        VERIFICATION_SECURITY_UPDATED: "Verification security settings updated",
        VERIFICATION_CHANNEL_UPDATED: "Verification provider selected",
        VERIFICATION_PROVIDER_UPDATED: "Verification provider updated",
        VERIFICATION_PROVIDER_TESTED: "Verification provider tested",
        SYNC_INBOUND_SETTINGS_UPDATED: "Inbound sync settings updated",
        SYNC_OUTBOUND_SETTINGS_UPDATED: "Outbound broadcast settings updated",
        SYSTEM_PARAMETERS_UPDATED: "System parameters updated",
      },
      login: {
        title: "Login logs",
        account: "Account",
        method: "Method",
        channel: "Channel",
        reason: "Failure reason"
      },
      application: {
        title: "Application logs",
        action: "Action",
        target: "Application"
      },
      security: {
        title: "Security logs",
        event: "Event",
        reason: "Reason / details"
      },
      system: {
        title: "System logs",
        action: "Action",
        targetType: "Target type",
        target: "Target"
      },
      access: {
        title: "Access logs",
        method: "Method",
        path: "Path",
        duration: "Duration",
        region: "Region",
        user: "User",
        filters: {
          path: "Path",
          pathPlaceholder: "Enter a path keyword",
          ipPlaceholder: "Enter an IP address"
        }
      },
      exception: {
        title: "Exception logs",
        response: "Error response"
      },
      protocol: {
        title: "Call audit",
        application: "Application",
        event: "Event"
      },
      sync: {
        title: "Sync logs",
        provider: "Provider",
        trigger: "Trigger",
        scanned: "Scanned",
        provisioned: "Provisioned",
        skipped: "Skipped",
        failed: "Failed",
        duration: "Duration",
        message: "Message",
        filters: {
          provider: "Provider"
        }
      }
    },
    applicationRelationships: {
      title: "Application relationships",
      application: "Application",
      applicationPlaceholder: "Select an application",
      selectApplicationHint: "Select an application before maintaining linked applications.",
      summary: "{count} linked applications",
      actions: {
        edit: "Edit linked applications",
        remove: "Remove"
      },
      table: {
        name: "Linked application",
        clientId: "Client ID",
        actions: "Actions",
        empty: "This application has no linked applications yet"
      },
      picker: {
        title: "Select linked applications",
        searchPlaceholder: "Search by name or client ID",
        empty: "No applications available",
        confirm: "Save",
        cancel: "Cancel"
      },
      messages: {
        saved: "Application relationships saved",
        saveFailed: "Failed to save application relationships. Please try again.",
        loadFailed: "Failed to load application relationships. Please try again."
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