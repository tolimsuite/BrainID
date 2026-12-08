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
    tenants: {
      title: "Tenants",
      create: "New tenant",
      error: "Tenants could not be loaded. Try again later.",
      retry: "Retry",
      search: {
        title: "Search",
        keyword: "Keyword",
        keywordPlaceholder: "Search code or name",
        status: "Status",
        status_all: "All",
        status_active: "Active",
        status_disabled: "Disabled",
        submit: "Search",
        reset: "Reset"
      },
      status: {
        active: "Active",
        disabled: "Disabled"
      },
      table: {
        caption: "Tenants",
        code: "Code",
        name: "Name",
        status: "Status",
        members: "Members",
        orgUnits: "Org units",
        createdAt: "Created",
        actions: "Actions",
        configure: "Configure",
        disable: "Disable",
        enable: "Enable",
        empty: "No tenants"
      },
      createDialog: {
        title: "New tenant",
        code: "Tenant code",
        codePlaceholder: "For example acme (cannot be changed)",
        name: "Tenant name",
        namePlaceholder: "Enter a tenant name",
        submit: "Create",
        cancel: "Cancel",
        created: "Tenant created",
        failed: "Creation failed. Try again later.",
        invalidCode: "The code must be 2-64 lowercase letters, digits, '_' or '-', starting with a letter",
        nameRequired: "Enter a tenant name"
      },
      confirm: {
        disableTitle: "Disable tenant",
        disableMessage: "Disable \"{name}\"? Users of this tenant will no longer be able to sign in.",
        enableTitle: "Enable tenant",
        enableMessage: "Enable \"{name}\"?",
        confirm: "Confirm",
        cancel: "Cancel"
      },
      messages: {
        statusUpdated: "Tenant status updated",
        statusFailed: "Tenant status update failed. Try again later."
      }
    },
    tenantConfig: {
      title: "Tenant configuration",
      tenantLabel: "Select tenant",
      loading: "Refreshing tenant configuration…",
      error: "Tenant configuration could not be loaded. Try again later.",
      retry: "Retry",
      emptyDescription: "No tenants yet. Create a tenant before configuring it.",
      goToList: "Go to tenants",
      tabs: {
        basic: "Basic",
        branding: "Branding & quota",
        members: "Members",
        integrations: "Integrations",
      },
      basic: {
        title: "Basic information",
        name: "Tenant name",
        status: "Status",
        contactName: "Contact",
        contactEmail: "Contact email",
        save: "Save",
        saved: "Basic information saved",
        failed: "Save failed. Try again later.",
        nameRequired: "Enter a tenant name"
      },
      branding: {
        title: "Branding & quota",
        description: "The branding appears on the tenant sign-in page",
        titleLabel: "Sign-in title",
        titlePlaceholder: "For example Acme single sign-on",
        logoUrl: "Logo URL",
        logoUrlPlaceholder: "https://… or /assets/logo.svg",
        primaryColor: "Primary color",
        primaryColorPlaceholder: "#1177ff",
        maxMembers: "Member limit",
        maxMembersPlaceholder: "Leave blank for no limit",
        save: "Save",
        saved: "Branding and quota saved",
        failed: "Save failed. Try again later.",
        invalidColor: "The primary color must be #RRGGBB",
        invalidMaxMembers: "The member limit must be an integer between 1 and 1000000"
      },
      integrations: {
        loadFailed: "Integration configuration could not be loaded. Try again later.",
        cards: {
          feishu_login: "Feishu sign-in",
          feishu_sync: "Feishu directory sync",
          dingtalk_login: "DingTalk sign-in",
          dingtalk_sync: "DingTalk directory sync"
        },
        status: {
          unconfigured: "Not configured",
          enabled: "Enabled",
          disabled: "Disabled"
        },
        fields: {
          appId: "App ID / Client ID",
          secret: "App Secret",
          secretSaved: "Configured; leave blank to keep it",
          secretPlaceholder: "Enter the app secret",
          corpId: "CorpId",
          agentId: "AgentId",
          redirectUri: "Redirect URI",
          redirectUriPlaceholder: "https://…/callback",
          scope: "Scope",
          rootDeptId: "Root department ID",
          schedule: "Sync schedule",
          schedulePlaceholder: "For example 0 0 * * * *"
        },
        enabled: "Enable this integration",
        save: "Save",
        saved: "Integration configuration saved",
        saveFailed: "Save failed. Try again later.",
        test: "Test connection",
        testing: "Testing…",
        testNeedsSave: "Save the configuration first",
        testOk: "Connection succeeded",
        testFailed: "Connection failed",
        lastChecked: "Last checked {time}",
        lastError: "Last error: {error}",
        appIdRequired: "Enter an App ID"
      },
      members: {
        title: "Tenant members",
        description: "Only members can sign in with this tenant code",
        loginName: "Login name",
        loginNamePlaceholder: "Enter a login name to add",
        add: "Add member",
        added: "Member added",
        addFailed: "Add failed. Check that the account exists and is not already a member.",
        loginNameRequired: "Enter a login name",
        displayName: "Display name",
        status: "Status",
        addedAt: "Joined",
        actions: "Actions",
        empty: "No members",
        remove: "Remove",
        removeTitle: "Remove member",
        removeMessage: "Remove \"{name}\" from this tenant? The account will no longer be able to sign in with this tenant.",
        confirm: "Remove",
        cancel: "Cancel",
        removed: "Member removed",
        removeFailed: "Remove failed. Try again later."
      }
    },
    tenantDataSource: {
      title: "Data source",
      tenantLabel: "Select tenant",
      loading: "Loading the data source configuration…",
      error: "The data source configuration could not be loaded. Try again later.",
      retry: "Retry",
      emptyDescription: "No tenants yet. Create a tenant before configuring a data source.",
      goToList: "Go to tenants",
      formTitle: "Dedicated database",
      formDescription: "Configure a dedicated PostgreSQL database for this tenant; leave it unset to use the shared database.",
      statusLabel: "Status",
      schemaVersion: "Schema version",
      lastChecked: "Last checked",
      routing: "Routing",
      lastError: "Last error: {error}",
      status: {
        unconfigured: "Not configured",
        draft: "Draft",
        ready: "Migrated",
        enabled: "Enabled",
        disabled: "Disabled"
      },
      fields: {
        host: "Host",
        port: "Port",
        database: "Database",
        schema: "Schema",
        username: "Username",
        password: "Password",
        passwordSaved: "Configured; leave blank to keep it",
        sslMode: "SSL mode",
        poolMax: "Max pool size",
        poolMin: "Min idle connections",
        timeout: "Connect timeout (ms)"
      },
      save: "Save draft",
      saved: "Data source configuration saved",
      saveFailed: "Save failed. Try again later.",
      validation: "Check the host, database, username and numeric fields",
      test: "Test connection",
      testing: "Testing…",
      testOk: "Connection succeeded",
      testFailed: "Connection failed",
      migrate: "Run migration",
      migrating: "Migrating…",
      migrateTitle: "Run database migration",
      migrateMessage: "Run the full Liquibase migration on this tenant's dedicated database?",
      migrateConfirm: "Start migration",
      migrateCancel: "Cancel",
      migrated: "Migration completed",
      migrateFailed: "Migration failed. Check the error details.",
      enable: "Enable routing",
      disable: "Disable routing",
      enabled: "Routing enabled",
      disabled: "Routing disabled",
      enableFailed: "The operation failed. Try again later.",
      enableRequiresReady: "Run the database migration first",
      routingCheck: "Verify routing",
      routingDisabled: "Routing is not enabled",
      routingMatched: "Routed to {database}",
      routingMismatch: "Routing does not target the tenant database"
    },
    thirdParty: {
      pageTitle: "Third-party platforms",
      tenantLabel: "Select tenant",
      emptyDescription: "No tenants yet. Create a tenant before configuring third-party platforms.",
      goToList: "Go to tenants",
      tabs: {
        overview: "Overview",
        feishu: "Feishu",
        dingtalk: "DingTalk"
      },
      purpose: {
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
        username: "Username",
        password: "Password",
        loginButton: "Sign in",
        dragHint: "Drag the logo icons to reorder the sign-in page; changes take effect after saving",
        error: "The global configuration could not be loaded. Try again later.",
        retry: "Retry",
        title: "Overview",
        description: "Manage the enabled third-party platforms and the sign-in icon order; changes take effect on the platform center sign-in page after saving.",
        platformSwitches: "Third-party platforms:",
        previewOrder: "Icon order:",
        previewTitle: "BrainID platform sign-in",
        thirdPartyLogin: "Third-party sign-in",
        noProviders: "No third-party sign-in is enabled",
        previewNote: "Takes effect on the platform center sign-in page after saving",
        configure: "Configure",
        enabled: "Third-party sign-in enabled",
        disabled: "Third-party sign-in disabled"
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
    tenantLabel: "Tenant code",
    tenantPlaceholder: "Enter a tenant code; leave blank for platform admins",
    tenantLoading: "Identifying tenant…",
    tenantInvalid: "The tenant code is unknown or disabled",
    tenantTarget: "Signing in to {name}",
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