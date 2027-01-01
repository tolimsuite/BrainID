#!/usr/bin/env node
const { CWClient, downloadAssetsLocally, printJson } = require("./cw_client.cjs");

const FORMAT_MAP = Object.freeze({
  svg: "svg",
  vsdx: "vsdx-native",
  "vsdx-native": "vsdx-native",
  pptx: "pptx-native",
  "pptx-native": "pptx-native",
  "pptx-svg": "pptx-svg",
  "pptx-legacy": "pptx",
});
const SUPPORTED_FORMATS = Object.freeze(Object.keys(FORMAT_MAP));

function resolveFormat(formatName) {
  return FORMAT_MAP[formatName] || null;
}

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

async function main() {
  const args = parseArgs(process.argv.slice(2));
  const sessionId = args["--session_id"] || args["-s"];
  const formatName = args["--format"] || args["-f"];
  const outputName = args["--output_name"] || args["-n"];
  const outputDir = args["--output_dir"] || args["-o"];

  if (!sessionId || !formatName) {
    printJson({
      status: "error",
      error: {
        code: "MISSING_REQUIRED_ARGS",
        message: "You must provide session_id and format",
        recoverable: true,
        recovery_hint: "Add the required arguments, then retry",
      },
    });
    process.exit(1);
  }

  const backendFormat = resolveFormat(formatName);
  if (!backendFormat) {
    printJson({
      status: "error",
      error: {
        code: "INVALID_FORMAT",
        message: `format must be one of ${SUPPORTED_FORMATS.join(", ")}`,
        recoverable: true,
        recovery_hint: "Use vsdx for standard Visio (native by default); use pptx for standard PPTX (native by default); prefer pptx-svg for visual fidelity; use pptx-legacy for the legacy pipeline",
      },
    });
    process.exit(1);
  }

  const client = new CWClient();
  let result = await client.exportSessionAsset(sessionId, backendFormat);
  if (result.status === "error") {
    const message = String((result.error || {}).message || "");
    if (message.toLowerCase().includes("session")) {
      result = {
        status: "error",
        error: {
          code: "SESSION_INVALID_OR_EXPIRED",
          message: message || "session_id is invalid or has expired",
          recoverable: true,
          recovery_hint: "Generate again to obtain a new session_id",
        },
      };
    }
  }

  if (result.status === "ok") {
    result.format = result.format || backendFormat;
    result.requested_format = formatName;
    result.output_name = outputName;
    result.output_dir = outputDir;
  }
  await downloadAssetsLocally(result);

  printJson(result);
  if (result.status === "error") {
    process.exit(1);
  }
}

module.exports = { FORMAT_MAP, SUPPORTED_FORMATS, resolveFormat };

if (require.main === module) {
  main();
}
