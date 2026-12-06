workspace "BrainID" "Self-hosted identity and access management platform: unified sign-in (OAuth 2.0 / OIDC, SAML 2.0, CAS), centralized RBAC, application management and directory synchronization." {

    model {
        endUser = person "End User" "Signs in to applications through BrainID and manages their own profile in the user center."
        administrator = person "Administrator" "Maintains applications, identities, organizations, groups, roles, permission resources and access grants."
        integrator = person "Application Integrator" "Registers applications, configures SSO and consumes the REST / SCIM / gRPC identity APIs."

        enterpriseApp = softwareSystem "Enterprise Application" "Relying party that delegates sign-in to BrainID through OIDC / SAML 2.0 / CAS, or embeds the brainid-platform SDK." "External"
        businessSystem = softwareSystem "Business System" "Downstream system that consumes identity data through REST / SCIM 2.0 / gRPC, or receives CDC change webhooks." "External"
        imDirectory = softwareSystem "DingTalk / Feishu / WeCom" "Enterprise IM directories synchronized into BrainID through the connector modules." "External"
        socialProviders = softwareSystem "Social Login Providers" "Delegated login through the DingTalk, Feishu, WeChat Open and WeCom adapters." "External"
        smtpServer = softwareSystem "SMTP Mail Server" "Delivers OTP verification and notification email." "External"
        objectStorage = softwareSystem "Object Storage" "Aliyun OSS, AWS S3 or MinIO target for uploaded files." "External"
        ldapClient = softwareSystem "LDAP Client" "Directory-aware legacy applications and devices reading the optional embedded LDAP directory." "External"
        radiusClient = softwareSystem "RADIUS Client" "VPN and network access devices using the optional RADIUS endpoint." "External"

        brainid = softwareSystem "BrainID" "Unified identity, single sign-on and centralized authorization platform." {

            web = container "brainid-web" "Three React single-page applications: oauth (hosted sign-in), mgpt (administration) and uc (user center), sharing the generated @brainid/api-client." "React / TypeScript / Vite / nginx" {
                oauthSpa = component "oauth SPA" "Hosted sign-in and approval UI." "React"
                mgptSpa = component "mgpt SPA" "Administration console UI." "React"
                ucSpa = component "uc SPA" "Self-service user center UI." "React"
                apiClient = component "@brainid/api-client" "OpenAPI-generated TypeScript client shared by the SPAs." "TypeScript"
            }

            gateway = container "brainid-gateway" "Single HTTP entry point on :9000; routes /apis/brainid.tolim.cn/v1alpha1/** by path and applies CORS." "Spring Cloud Gateway (WebFlux)"

            authServer = container "brainid" "Hosted sign-in, OAuth 2.0 / OIDC authorization server, SAML 2.0 IdP, CAS / JWT / token endpoints, user-center APIs, optional embedded LDAP (:1389) and RADIUS (:1812)." "Spring Boot 4.2 / Java 25" {
                signIn = component "Interactive sign-in" "Login, captcha, OTP verification, force logout and organization domain routing." "Spring MVC"
                authz = component "Authorization server" "OAuth 2.0 / OIDC authorization, token, revocation, CIBA and device approval flows." "communal protocol-oauth20 / authorize"
                federation = component "Federation endpoints" "SAML 2.0 IdP, CAS, JWT and token-based protocol endpoints." "communal protocol-saml20 / cas / jwt / tokenbased"
                userCenter = component "User-center APIs" "Profile, password, MFA, passkey and social binding endpoints under /uc/**." "Spring MVC"
                directory = component "Embedded LDAP directory" "Optional read-only LDAP endpoint over an identity snapshot." "UnboundID LDAP SDK"
                radius = component "RADIUS server" "Optional RADIUS PAP authentication endpoint." "UDP"
                sessionLifecycle = component "Session, verification and lifecycle" "Session persistence, verification codes, invitations and congress tickets." "Redis-backed"
            }

            mgpt = container "brainid-mgpt" "Management backend: applications, identities, organizations, groups, roles, permissions, sessions, synchronization, notifications and scheduled jobs." "Spring Boot 4.2 / Java 25" {
                identityOrg = component "Identity and organization" "Identities, organizations and groups." "Spring MVC / MyBatis"
                appAuthorization = component "Application and authorization" "Applications, resources, permission codes, roles, actions and access grants." "Spring MVC / MyBatis"
                securitySession = component "Login, session and risk" "Administrator login, session administration and risk controls." "Spring MVC"
                syncProvisioning = component "Synchronization and provisioning" "Connectors (DingTalk / Feishu / WeCom), CDC change feed, SCIM client connections and webhooks." "Quartz / MyBatis"
                notificationLifecycle = component "Notifications and lifecycle" "Notification templates and logs, lifecycle policies." "Spring MVC"
                auditEvents = component "Audit and event history" "Login history, event log and event sourcing." "MyBatis"
                operations = component "Dashboard, files and jobs" "Dashboard metrics, file uploads and scheduled jobs." "Quartz / POI"
            }

            openapi = container "brainid-openapi" "Application-credential protected REST and SCIM 2.0 endpoints, plus an optional gRPC IDM API (:9530)." "Spring Boot 4.2 / Java 25 / gRPC" {
                restIdm = component "REST IDM API" "Identity and organization REST endpoints protected by application credentials." "communal identitys-rest"
                scimApi = component "SCIM 2.0 server" "SCIM Users and Groups provisioning endpoints." "communal identitys-scim"
                grpcApi = component "gRPC IDM API" "Optional protobuf-defined IDM service." "gRPC / protobuf"
            }

            database = container "PostgreSQL" "Shared brainid schema: identities, applications, roles, events, risk, sync, actions and tenancy structures." "PostgreSQL 18" "Database"
            redis = container "Redis" "Sessions, congress tickets, OTP codes and OTP rate-limit counters." "Redis 8" "Database"
            communal = container "brainid-communal" "Shared build-time libraries packaged into all three services: data model, crypto, datasource, web, security, lock, idempotency, storage, authentication, protocols, identity REST/SCIM and synchronizers. Not deployed separately." "Java libraries" "Library"
        }

        endUser -> web "Signs in and manages own profile" "HTTPS"
        administrator -> web "Administers identities and access" "HTTPS"
        integrator -> web "Registers applications in the console" "HTTPS"
        integrator -> gateway "Consumes REST / SCIM APIs" "HTTPS"

        web -> gateway "Calls /apis/brainid.tolim.cn/v1alpha1/**" "HTTPS / JSON"
        gateway -> authServer "Routes sign, authz, connect, metadata, uc and logout paths" "HTTP :9527"
        gateway -> mgpt "Routes management paths (catch-all)" "HTTP :9526"
        gateway -> openapi "Routes /open/idm/**" "HTTP :9525"

        enterpriseApp -> gateway "OIDC / SAML 2.0 / CAS sign-in and token calls" "HTTPS"
        businessSystem -> gateway "REST / SCIM provisioning calls" "HTTPS"
        businessSystem -> openapi "gRPC IDM calls" "gRPC :9530"
        ldapClient -> authServer "LDAP bind / search" "LDAP :1389"
        radiusClient -> authServer "RADIUS access request" "RADIUS :1812"

        authServer -> database "Reads/writes identity and authorization data" "JDBC"
        mgpt -> database "Reads/writes management data" "JDBC"
        openapi -> database "Reads/writes identity data" "JDBC"
        authServer -> redis "Sessions, tickets, verification codes" "Redis"
        mgpt -> redis "Session and OTP state" "Redis"
        openapi -> redis "Session state" "Redis"

        authServer -> smtpServer "Sends OTP email" "SMTP"
        mgpt -> smtpServer "Sends notification email" "SMTP"
        mgpt -> imDirectory "Synchronizes organizations and users" "HTTPS connector APIs"
        mgpt -> objectStorage "Stores uploaded files" "OSS / S3 API"
        mgpt -> businessSystem "Pushes CDC change webhooks and SCIM provisioning" "HTTPS"
        authServer -> socialProviders "Delegated social / enterprise login" "OAuth 2.0"

        authServer -> communal "Packages shared libraries"
        mgpt -> communal "Packages shared libraries"
        openapi -> communal "Packages shared libraries"

        oauthSpa -> apiClient "Uses"
        mgptSpa -> apiClient "Uses"
        ucSpa -> apiClient "Uses"
    }

    views {
        systemContext brainid "SystemContext" {
            include *
            autolayout
        }

        container brainid "Containers" {
            include *
            autolayout
        }

        component web "WebComponents" {
            include *
            autolayout
        }

        component authServer "AuthServerComponents" {
            include *
            autolayout
        }

        component mgpt "MgptComponents" {
            include *
            autolayout
        }

        component openapi "OpenApiComponents" {
            include *
            autolayout
        }

        styles {
            element "Element" {
                background #FFFFFF
                color #000000
            }
            element "Person" {
                shape Person
                background #08427B
                color #FFFFFF
            }
            element "Software System" {
                background #1168BD
                color #FFFFFF
            }
            element "External" {
                background #7A7A7A
                color #FFFFFF
            }
            element "Container" {
                background #438DD5
                color #FFFFFF
            }
            element "Library" {
                background #EEF3F8
                color #1168BD
                border dashed
            }
            element "Database" {
                shape Cylinder
                background #2E6B8A
                color #FFFFFF
            }
            element "Component" {
                background #85BBF0
                color #000000
            }
        }
    }
}