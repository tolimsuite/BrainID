<p align="center">
  <a href="SECURITY.md"><strong>English</strong></a> · <a href="SECURITY.zh.md">简体中文</a>
</p>

# Security Policy

BrainID is an identity and authorization platform. We take security reports seriously and welcome
responsible disclosure from researchers and users.

## Supported versions

BrainID is in alpha (`0.1.0-alpha.1`) and does not provide long-term support.

| Version | Supported |
| --- | --- |
| `0.1.x` (alpha) | Latest tagged pre-release only |
| Older pre-releases and unreleased snapshots | No |

Security fixes land on `main` first and ship with the next pre-release. If you run a self-hosted
deployment, track `main` or the newest tag and watch the repository security advisories.

## Reporting a vulnerability

**Do not open a public issue for a suspected vulnerability.**

Preferred channel: GitHub private vulnerability reporting at
<https://github.com/tolimsuite/BrainID/security/advisories/new>.

If that page is unavailable, open a public issue titled "Security contact request" with no
technical details, and a maintainer will arrange a private channel.

Please include:

- the affected component (module, endpoint or frontend) and the version or commit you tested;
- steps to reproduce or a minimal proof of concept;
- the observed and expected behavior, and the impact you believe it has;
- deployment details that matter, such as reverse proxy, database or protocol configuration;
- whether you plan to publish the finding and any deadline you are working toward.

Use test accounts and redacted data. Never include live credentials, private keys, tokens or
production user data in a report.

## What to expect

- We acknowledge new reports within 3 business days.
- We confirm the issue and share an initial assessment within 10 business days when it is
  reproducible.
- We keep you informed while a fix is developed and coordinate the fix, release and credit with
  you.
- We aim to disclose within 90 days of the report. If a fix takes longer, we agree on a revised
  timeline with you before any public disclosure.

There is no paid bug bounty program.

## Scope

In scope:

- sign-in, single sign-on and the OAuth 2.0, OpenID Connect, SAML 2.0, CAS and WS-Federation
  endpoints;
- access, refresh, ID and device tokens; sessions, cookies, remember-me and device authorization;
- password hashing, encryption, signing keys and secrets handling;
- tenant isolation (`instId`), authentication and authorization decisions, and privilege
  escalation;
- management console and user-center APIs and frontends;
- SCIM, OpenAPI and synchronization endpoints.

Out of scope:

- findings that only affect a third-party dependency with no demonstrated way to exploit BrainID;
  report those upstream and tell us if BrainID's configuration makes them exploitable;
- automated scanner output, missing security headers or outdated versions without a demonstrated
  impact;
- social engineering, phishing, physical access and supply-chain attacks on maintainers;
- denial-of-service reports that rely on massive traffic rather than a defect in BrainID;
- issues that require an already compromised administrator account without additional impact;
- findings against instances you do not own or operate.

## Safe harbor

We will not pursue or support legal action for good-faith research that follows this policy. In
return:

- test only against your own deployment or a dedicated test instance;
- use only accounts and data you own, and stop immediately if you encounter another party's data;
- use the minimum access and exploitation needed to demonstrate the issue;
- do not modify, delete or retain data that is not yours;
- do not degrade service or persist access;
- give us reasonable time to fix the issue before public disclosure.

## Deployment guidance

BrainID is alpha software and has not undergone an independent security audit. Before exposing a
deployment to the internet:

- serve every component over TLS and keep the database and Redis on private networks;
- generate unique signing keys and client secrets, store them outside source control, and rotate
  them after any suspected exposure;
- review the deployment configuration in `deploy/` and the feature flags you enable;
- restrict management-console and OpenAPI access to trusted networks;
- monitor login, administration and key-management activity.