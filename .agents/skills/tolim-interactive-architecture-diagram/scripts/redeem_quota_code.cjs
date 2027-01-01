#!/usr/bin/env node
const { CWClient, printJson } = require("./cw_client.cjs");

function parseArgs(argv) {
  const args = {};
  for (let i = 0; i < argv.length; i += 1) {
    const token = argv[i];
    if (!token.startsWith("-")) {
      continue;
    }
    const key = token;
    const next = argv[i + 1];
    const value = next && !next.startsWith("-") ? next : "true";
    args[key] = value;
    if (value !== "true") {
      i += 1;
    }
  }
  return args;
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  const email = args["--email"] || args["-e"];
  const code = args["--code"] || args["-c"];

  if (!email || !code) {
    printJson({
      status: "error",
      error: {
        code: "MISSING_INPUT",
        message: "You must provide email and code. Usage: node redeem_quota_code.cjs --email <email> --code <code>",
        recoverable: true,
        recovery_hint: "Provide --email <email> and --code <code>, then retry",
      },
    });
    process.exit(1);
  }

  const client = new CWClient();
  const result = await client.request("/api/quota/redeem", { email, code });

  if (result.status === "error") {
    printJson(result);
    process.exit(1);
  }

  printJson({
    status: "ok",
    message: result.message || "The API Key has been sent to your email",
    next_step: "Check your email for the API Key, then follow the instructions to set CONTEXTWEAVE_MCP_API_KEY in your environment and retry generation",
  });
}

main();
