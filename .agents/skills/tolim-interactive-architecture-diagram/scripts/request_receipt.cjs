const fs = require("fs");
const path = require("path");
const crypto = require("crypto");

function writeRecord(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  const temporary = `${file}.${crypto.randomBytes(6).toString("hex")}.tmp`;
  try {
    fs.writeFileSync(temporary, JSON.stringify(value, null, 2), { encoding: "utf8", mode: 0o600 });
    fs.renameSync(temporary, file);
  } finally {
    if (fs.existsSync(temporary)) fs.unlinkSync(temporary);
  }
}

async function withRequestReceipt(client, endpoint, execute) {
  const invalid = client.validateBaseUrl();
  if (invalid) return invalid;
  const headers = client.headers();
  if (!["/run", "/session/edit/browser"].includes(endpoint)) return execute(headers);
  const requestId = headers["X-Request-ID"];
  const token = crypto.randomBytes(32).toString("hex");
  headers["X-Request-Token"] = token;
  const file = path.join(process.cwd(), ".cw_skill", "requests", `${requestId}.receipt.json`);
  // Keep credentials and original business input out of the request journal.
  const record = { request_id: requestId, request_token: token, endpoint,
    created_at: new Date().toISOString(), state: "pending" };
  try {
    writeRecord(file, record);
  } catch (error) {
    return client.error("RECEIPT_SAVE_FAILED", "Unable to save the request record; this request has not been submitted yet. Check write permissions for the working directory.", true);
  }
  process.stderr.write(`[ContextWeave] Request record: ${file}\n`);
  const result = await execute(headers);
  record.state = result.receipt ? result.receipt.status : "unconfirmed";
  record.result = result;
  record.updated_at = new Date().toISOString();
  try {
    writeRecord(file, record);
  } catch (error) {
    result.warnings = [...(result.warnings || []), "The result receipt could not be written locally; the initial request id was saved, and you can query the server record."];
  }
  result.request_id = requestId;
  result.saved_request_record = file;
  Object.defineProperty(result, "_artifactAuth", { enumerable: false, value: {
    baseUrl: client.baseUrl, headers: { "X-API-Key": headers["X-API-Key"],
      "X-Receipt-Token": result.receipt?.access_token || token },
  } });
  if (!result.receipt && result.status === "error") {
    result.error = { ...result.error, recovery_hint:
      `Execution and quota-charge status are not yet confirmed. First run node scripts/query_request.cjs --record "${file}" to query the original request, then decide whether to resubmit.` };
  }
  return result;
}

module.exports = { writeRecord, withRequestReceipt };
