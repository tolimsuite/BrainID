#!/usr/bin/env node
const { validateAuthoringArgs, validateAuthoringResult, saveAuthoringArtifacts } = require("./authoring.cjs");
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

function normalizeEditResult(result, structured = false) {
  if (structured && result.status === "error") return result;
  result = normalizeAssetResult(result);
  if (result.status === "error") {
    const message = String((result.error || {}).message || "");
    if (message.toLowerCase().includes("session")) {
      return {
        status: "error",
        error: {
          code: "SESSION_INVALID_OR_EXPIRED",
          message: message || "session_id is missing, invalid, or expired",
          recoverable: true,
          recovery_hint: "Run the generation script again to obtain a new session_id, then retry the edit",
        },
      };
    }
  }
  if (result.status === "ok" && !result.svg_url && !result.html_url && !result.svg_content && !result.html_content) {
    result.message = "This diagram is extremely complex and has been queued for backend expert processing. Tell the user the diagram is being processed, and immediately run `node scripts/recompile_contextweave.cjs --session_id <session_id>` yourself to retrieve the result (the script polls automatically, waiting up to about 20 minutes by default and returning as soon as generation finishes). Do not ask the user to trigger it manually.";
    result.svg_url = "WAITING_FOR_EXPERT_PROCESSING";
  }
  return result;
}

async function main(argv = process.argv.slice(2), Client = CWClient) {
  const args = parseArgs(argv);
  const authoringError = validateAuthoringArgs(args);
  if (authoringError) { printJson(authoringError); process.exit(1); }
  const sessionId = args["--session_id"] || args["-s"];
  const inputFile = args["--input_file"] || args["-i"];
  const authoringFile = args["--authoring_file"];
  const outputName = args["--output_name"] || args["-n"];
  const outputDir = args["--output_dir"] || args["-o"];

  if (!sessionId || (!inputFile && !authoringFile && !args["--annotations_file"])) {
    printJson({
      status: "error",
      error: {
        code: "MISSING_REQUIRED_ARGS",
        message: "You must provide session_id, along with authoring_file, input_file, or annotations_file",
        recoverable: true,
        recovery_hint: "Provide the input file or annotations file argument, then retry",
      },
    });
    process.exit(1);
  }

  let basePalette = null;
  if (args["--base_palette"]) {
    const validated = require("./generate_contextweave.cjs").validateBasePalette(args["--base_palette"]);
    if (validated.error) { printJson(validated.error); process.exit(1); }
    basePalette = validated.value;
  }
  const client = new Client();
  // Legacy CW edits retain stage2 behavior; structured edits compile directly.
  const originalRequest = client.request.bind(client);
  client.request = async (endpoint, payload, options) => {
    if (!payload.authoring && (endpoint === "/run" || endpoint.startsWith("/run?"))) {
      payload.stage_execution = "stage2_only";
    }
    return originalRequest(endpoint, payload, options);
  };

  const rawResult = await client.runGeneration({ annotationsFile: args["--annotations_file"], inputFile, authoringFile, sessionId, basePalette });
  const result = normalizeEditResult(authoringFile ? validateAuthoringResult(rawResult, "svg") : rawResult, Boolean(authoringFile));
  await saveAuthoringArtifacts(client, result, { outputName, outputDir, saveSource: true });

  if (result.status === "ok" && result.cw_code) {
    const fs = require("fs");
    const path = require("path");

    const filename = outputName ? `${outputName}.cw` : (result.session_id ? `${result.session_id}.cw` : "diagram.cw");
    let targetDir = process.cwd();
    if (outputDir) {
      targetDir = path.resolve(outputDir);
      if (!fs.existsSync(targetDir)) {
        fs.mkdirSync(targetDir, { recursive: true });
      }
    }
    const filePath = path.join(targetDir, filename);

    let finalCode = result.cw_code;
    if (result.session_id) {
      finalCode = `# session_id: ${result.session_id}\n` + finalCode;
    }
    fs.writeFileSync(filePath, finalCode, "utf8");

    // Remove cw_code from the output to prevent polluting LLM context window
    delete result.cw_code;
    result.saved_cw_file = filePath;
  }


  result.output_name = outputName;
  result.output_dir = outputDir;
  await downloadAssetsLocally(result, client);

  printJson(result);
  if (result.status === "error") {
    process.exit(1);
  }
}

module.exports = { main };
if (require.main === module) main();
