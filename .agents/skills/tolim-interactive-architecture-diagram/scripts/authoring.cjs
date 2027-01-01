const fs = require("fs");
const path = require("path");

const MAX_AUTHORING_BYTES = 512 * 1024;

function failure(code, message) {
  return { status: "error", error: { code, message, recoverable: true } };
}

function validatePresentation(capabilities, palette, route, document, sessionId) {
  const embedded = document?.presentation_preset;
  const name = palette?.style_preset || embedded;
  if (embedded && palette?.style_preset && embedded !== palette.style_preset) return failure("PRESENTATION_CONFLICT", "The document does not match the visual preset selected in the request");
  if (route === "authoring" && document && typeof document === "object") {
    const roles = [];
    const visit = node => {
      if (!node || typeof node !== "object") return;
      if (Object.hasOwn(node, "style_role")) roles.push(node.style_role);
      for (const key of ["columns", "cells", "items"]) {
        if (Array.isArray(node[key])) node[key].forEach(visit);
      }
    };
    visit(document);
    if (roles.some(role => !capabilities?.authoring?.style_roles?.includes(role))) {
      return failure("PRESENTATION_UNSUPPORTED", "The backend does not declare the matrix style_role capabilities in use");
    }
    if (roles.length && ((!name && !sessionId) || ["corporate_red", "corporate_blue", "tech_blue"].includes(name))) {
      return failure("PRESENTATION_REQUIRED", "Matrix style_role requires a versioned theme; existing sessions may omit it and inherit");
    }
  }
  if (!name || ["corporate_red", "corporate_blue", "tech_blue"].includes(name)) return null;
  const recipe = capabilities?.[route]?.presentation_presets?.[name];
  if (!recipe) return failure("PRESENTATION_UNSUPPORTED", `The backend does not declare the visual preset ${name} for ${route}; not falling back to the default palette`);
  if (palette?.primary) return failure("PRESENTATION_CONFLICT", "Versioned visual presets define role colors; omit primary");
  if (embedded && embedded !== name) return failure("PRESENTATION_CONFLICT", "The document does not match the visual preset selected in the request");
  if (route === "authoring" && document && typeof document === "object") {
    if (recipe.template && document.template && document.template !== recipe.template) return failure("PRESENTATION_CONFLICT", `The selected preset requires template=${recipe.template}`);
  }
  return null;
}

function validateAuthoringArgs(args) {
  if (!args["--authoring_file"]) return null;
  const conflicts = ["--user_request", "-u", "--input_file", "-i", "--outline_file", "--input_sequence", "--diagram_style", "-d", "--morphology", "-m", "--diagram_type", "--accent_targets"];
  const present = conflicts.filter(key => Object.hasOwn(args, key));
  if (args["--enable_plan"] === "true") present.push("--enable_plan");
  for (const key of ["--n", "--top_k"]) if (args[key] !== undefined && Number(args[key]) !== 1) present.push(key);
  return present.length ? failure("AUTHORING_OPTION_CONFLICT", `authoring_file cannot be used together with ${present.join(", ")}`) : null;
}

function readAuthoringFile(filename) {
  if (!path.isAbsolute(filename)) return failure("AUTHORING_FILE_NOT_ABSOLUTE", "authoring_file must use an absolute path");
  try {
    const resolved = fs.realpathSync(filename);
    const relative = path.relative(fs.realpathSync(process.cwd()), resolved);
    if (relative === ".." || relative.startsWith(`..${path.sep}`) || path.isAbsolute(relative)) {
      return failure("AUTHORING_PATH_OUTSIDE_WORKSPACE", "authoring_file must be located within the current working directory");
    }
    const stats = fs.statSync(resolved);
    if (!stats.isFile()) return failure("AUTHORING_FILE_NOT_REGULAR", "authoring_file must be a regular file");
    if (stats.size > MAX_AUTHORING_BYTES) return failure("AUTHORING_FILE_TOO_LARGE", `authoring_file must not exceed ${MAX_AUTHORING_BYTES} bytes`);
    const extension = path.extname(filename).toLowerCase();
    if (![".json", ".html", ".htm"].includes(extension)) return failure("INVALID_AUTHORING_FORMAT", "authoring_file only supports .json, .html or .htm");
    const format = extension === ".json" ? "json" : "html";
    const text = fs.readFileSync(resolved, "utf8").replace(/^\uFEFF/, "");
    const source = format === "json" ? JSON.parse(text) : text;
    if (!source || (format === "json" && (typeof source !== "object" || Array.isArray(source)))) {
      return failure("INVALID_AUTHORING_SOURCE", "JSON must be a structured object; HTML must not be empty");
    }
    return { version: 1, format, source };
  } catch (error) {
    return failure(error instanceof SyntaxError ? "INVALID_AUTHORING_JSON" : "AUTHORING_FILE_READ_ERROR", String(error.message || error));
  }
}

async function prepareAuthoring(client, options, payload) {
  const { authoringFile, userRequest, inputFile, outlineFile, inputSequence, enablePlan, diagramStyle, morphology, diagramType, accentTargets, n, topK } = options;
  if (userRequest || inputFile || outlineFile || inputSequence || enablePlan || diagramStyle || morphology || diagramType || accentTargets || n !== 1 || topK !== 1) {
    return failure("AUTHORING_OPTION_CONFLICT", "authoring_file cannot be combined with natural-language requests, CW input, outline, input_sequence, enable_plan, diagram_style, morphology, diagram_type, accent_targets, or multiple candidates; structure and layout are determined by the authoring content");
  }
  const authoring = readAuthoringFile(authoringFile);
  if (authoring.status === "error") return authoring;
  const capabilities = await client.getCapabilities();
  if (capabilities?.status === "error") return capabilities;
  const hasAnnotations = authoring.format === "json" ? Object.hasOwn(authoring.source, "annotations") : /<aside\b|data-annotations\s*=/.test(authoring.source);
  if (hasAnnotations) {
    const error = require("./annotations.cjs").unsupported(capabilities);
    if (error) return error;
  }
  const supported = capabilities?.authoring;
  if (!supported?.versions?.includes(1) || !supported?.formats?.includes(authoring.format)
      || !["swimlane", "cards", "matrix"].every(kind => supported?.kinds?.includes(kind))) {
    return failure("AUTHORING_UNSUPPORTED", "The backend does not declare compatible structured diagramming v1 capabilities; upgrade the backend and retry, without automatically falling back to model generation");
  }
  const presentationError = validatePresentation(capabilities, payload.base_palette, "authoring", authoring.format === "json" ? authoring.source : null, payload.session_id);
  if (presentationError) return presentationError;
  payload.authoring = authoring;
  payload.include_source = false;
  delete payload.input_sequence;
  delete payload.test_file;
  return null;
}

// Authoring failures are final validation/render errors, never expert-queue work.
function validateAuthoringResult(result, format = "svg") {
  if (result?.status !== "ok") return result;
  const hasAsset = format === "pptx" ? result.pptx_url : result.svg_url;
  if (!result.session_id || !hasAsset || hasAsset === "WAITING_FOR_EXPERT_PROCESSING" || !result.authoring_model) {
    return failure("AUTHORING_RESULT_INCOMPLETE", "The structured generation response is missing session_id, the canonical model, or the rendered artifact; it did not enter the background expert queue");
  }
  return result;
}

async function saveAuthoringArtifacts(client, result, { outputName, outputDir, saveSource = true } = {}) {
  if (result?.status !== "ok" || !result.authoring_model) return;
  const model = result.authoring_model;
  delete result.authoring_model;
  delete result.swimlane_spec;
  const targetDir = path.resolve(outputDir || process.cwd());
  const basename = outputName || result.session_id || "diagram";
  try {
    fs.mkdirSync(targetDir, { recursive: true });
    const filename = path.join(targetDir, `${basename}.authoring.json`);
    fs.writeFileSync(filename, `${JSON.stringify(model, null, 2)}\n`, "utf8");
    result.saved_authoring_file = filename;
    if (saveSource && !result.cw_code) {
      const exported = await client.request("/session/export", { session_id: result.session_id });
      if (exported.status === "ok" && typeof exported.cw_code === "string" && exported.cw_code) {
        result.cw_code = exported.cw_code;
      } else {
        (result.warnings ||= []).push("Diagram generated, but CW file export failed; recover by session_id using export_contextweave_code.cjs");
      }
    }
  } catch (error) {
    (result.warnings ||= []).push(`Failed to save the canonical model: ${String(error.message || error)}; recover by session_id using export_contextweave_code.cjs`);
  }
}

function saveExportedModel(result, directory) {
  if (!result.authoring_model) return {};
  const filename = path.join(directory, "diagram.authoring.json");
  fs.writeFileSync(filename, `${JSON.stringify(result.authoring_model, null, 2)}\n`, "utf8");
  return { saved_authoring_file: filename };
}

module.exports = { MAX_AUTHORING_BYTES, validatePresentation, validateAuthoringArgs, readAuthoringFile, prepareAuthoring, validateAuthoringResult, saveAuthoringArtifacts, saveExportedModel };
