# Release and Container Image Rules

## Release workflow

- `.github/workflows/release.yml` only creates the versioned GitHub release/tag from
  `VERSIONS` and sends the Feishu release notification. Keep the workflow limited to that.
- The Feishu notification must also work for an existing release: `workflow_dispatch` and
  tag-triggered runs send the notification even when the release-already-exists guard skips
  creating the release again. Use `gh workflow run release.yml --ref main` to resend it.
- Never add container registry logins, Docker build/push steps, or registry credentials to any
  CI workflow. CI must not publish images to `ccr.ccs.tencentyun.com` or any other registry.
- Do not reintroduce `docker push`, `docker login`, registry login actions, or image publishing
  actions into `.github/workflows/release.yml`, and never push `release-v*` tags.

## Manual container publishing

- Container images are built and pushed manually from the local machine by the agent after the
  release version is on `main` and CI is green. CI only releases the tag and sends the Feishu
  card; it never waits for or publishes the image.
- Log in to `ccr.ccs.tencentyun.com` with the supplied credentials through `--password-stdin`;
  never write credentials, tokens, or webhook URLs into the repository, workflow files, logs, or
  commit messages.
- Build from the release commit on `main`, pass `BRAINID_VERSION=<version>`, and publish a
  multi-architecture manifest for `linux/amd64` and `linux/arm64` with both tags
  `ccr.ccs.tencentyun.com/tolim/brainid:<version>` and
  `ccr.ccs.tencentyun.com/tolim/brainid:latest`.
- Verify the pushed manifest lists both platforms and that the version and `latest` tags resolve
  to the same manifest before reporting success.
- Keep temporary local build-only changes out of the release commit. The committed Dockerfile must
  support cross-compiling both directions so the release can be built locally from this arm64
  workstation.
