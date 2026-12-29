# Release and Container Image Rules

## Version and SDK packages

- `VERSIONS` is the single source of truth for the application version. The official platform SDK
  packages under `platform/` carry independent distribution versions in their own manifests
  (`platform/oapi-sdk-python/pyproject.toml`, `platform/oapi-sdk-java/build.gradle`,
  `platform/oapi-sdk-rust/Cargo.toml` and `Cargo.lock`); update them together with `VERSIONS`
  when releasing, and run `bash platform/verify.sh` after the version update. `bun run
  version:sync` does not modify SDK manifests.
- Before tagging, move `[Unreleased]` changelog entries into the new `[<version>]` section in
  both changelog files; release notes are rendered from those versioned sections.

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
- Build from the release commit on `main` and publish both platforms in one command. Pass
  `BRAINID_VERSION=<version>`, use `--platform linux/amd64,linux/arm64`, and tag only
  `ccr.ccs.tencentyun.com/tolim/brainid:<version>` and
  `ccr.ccs.tencentyun.com/tolim/brainid:latest`:

  ```bash
  docker buildx build --platform linux/amd64,linux/arm64 \
    --build-arg BRAINID_VERSION=<version> \
    -t ccr.ccs.tencentyun.com/tolim/brainid:<version> \
    -t ccr.ccs.tencentyun.com/tolim/brainid:latest \
    --push .
  ```

- Never create or push architecture-suffixed tags such as `<version>-amd64` or
  `<version>-arm64`. These are not release artifacts: platform manifests must only be children of
  the OCI image index, referenced by digest. If a two-step publication is unavoidable, push the
  platform builds by digest (`push-by-digest=true`) and assemble only the `<version>` and
  `latest` tags with `docker buildx imagetools create`; leave no intermediate tags in the
  registry.
- Before reporting success, verify that both tags resolve to the same OCI image index with
  exactly the `linux/amd64` and `linux/arm64` child manifests. Also confirm that neither
  architecture suffix exists for the release (a missing-tag error is expected), and never use a
  single-platform manifest as the release or `latest` tag.
- Exception for history: `0.1.9-ga-amd64` and `0.1.9-ga-arm64` are legacy aliases from a
  previous two-step publish. They point to manifests already referenced by the `0.1.9-ga` index
  and are not the expected layout. Do not copy that pattern; when cleaning them up, remove only
  their tags, never a manifest digest still referenced by the index.
- Keep temporary local build-only changes out of the release commit. The committed Dockerfile must
  support cross-compiling both directions so the release can be built locally from this arm64
  workstation.
