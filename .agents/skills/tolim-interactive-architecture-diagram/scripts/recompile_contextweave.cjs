#!/usr/bin/env node
const { CWClient, normalizeAssetResult, downloadAssetsLocally, printJson } = require("./cw_client.cjs");

function parseArgs(argv) {
  const args = {};
  for (let i = 0; i < argv.length; i += 1) {
    const token = argv[i];
    if (!token.startsWith("-")) {
      continue;
    }
    const next = argv[i + 1];
    const value = next && !next.startsWith("-") ? next : "true";
    args[token] = value;
    if (value !== "true") {
      i += 1;
    }
  }
  return args;
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  const sessionId = args["--session_id"] || args["-s"];

  if (!sessionId) {
    printJson({
      status: "error",
      error: {
        code: "MISSING_REQUIRED_ARGS",
        message: "You must provide session_id",
        recoverable: true,
        recovery_hint: "Add the required argument, then retry",
      },
    });
    process.exit(1);
  }

  // Polling budget: wait up to about 20 minutes by default, starting at a 15s interval, backing off by 1.3x, and capping at 60s
  const maxWaitMs =
    parseFloat(args["--max_wait_minutes"] || process.env.CW_RECOMPILE_MAX_WAIT_MINUTES || "20") * 60 * 1000;
  const baseIntervalMs =
    parseFloat(args["--interval"] || process.env.CW_RECOMPILE_INTERVAL_SECONDS || "15") * 1000;
  const maxIntervalMs = 60000;

  const client = new CWClient();
  const deadline = Date.now() + maxWaitMs;
  let attempt = 0;

  while (true) {
    attempt += 1;
    const result = normalizeAssetResult(await client.recompileSession(sessionId));

    if (result.status === "ok") {
      if (attempt > 1) {
        process.stderr.write(`[poll] Attempt ${attempt} succeeded; the diagram is ready.\n`);
      }
      await downloadAssetsLocally(result);
      printJson(result);
      if (result.status === "error") {
        process.exit(1);
      }
      return;
    }

    const code = (result.error || {}).code;

    // FILE_NOT_FOUND = the backend expert queue is still processing and the D2 file has not been written yet → back off and keep polling
    if (code === "FILE_NOT_FOUND") {
      const remainingMs = deadline - Date.now();
      if (remainingMs <= 0) {
        break;
      }
      const waitMs = Math.min(baseIntervalMs * Math.pow(1.3, attempt - 1), maxIntervalMs, remainingMs);
      process.stderr.write(
        `[poll ${attempt}] Backend deep processing in progress; polling again in ${Math.round(waitMs / 1000)}s (about ${Math.round(remainingMs / 60000)} minutes remaining)...\n`
      );
      await sleep(waitMs);
      continue;
    }

    // Other errors (expired session, export failure, etc.) exit immediately without pointless retries
    printJson(result);
    process.exit(1);
  }

  printJson({
    status: "error",
    session_id: sessionId,
    error: {
      code: "RECOMPILE_POLL_TIMEOUT",
      message: `Polling exceeded the budget (about ${Math.round(maxWaitMs / 60000)} minutes) and the backend still has not produced a result`,
      recoverable: true,
      recovery_hint:
        "You can run this script again later to retrieve the result; if it keeps failing, ask the user for their email and use submit_feedback.cjs to report it",
    },
  });
  process.exit(1);
}

main();
