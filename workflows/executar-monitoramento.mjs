import { randomBytes } from "node:crypto";
import { spawn, spawnSync } from "node:child_process";
import {
    appendFileSync,
    mkdtempSync,
    rmSync,
    unlinkSync,
    writeFileSync
} from "node:fs";
import { tmpdir } from "node:os";
import { dirname, join, resolve } from "node:path";
import { once } from "node:events";
import { fileURLToPath } from "node:url";

const CREDENTIAL_ID = "8ae6f571-2990-43eb-8727-5e1fc3a020bc";
const WORKFLOW_ID = "monitoramento-api-publica-2026";
const N8N_BOOTSTRAP_TIMEOUT_MS = 90_000;
const WORKFLOW_FILE = process.env.N8N_MONITOR_WORKFLOW
    ?? join(dirname(fileURLToPath(import.meta.url)), "monitoramento-api-publica.json");
const REPORT_FIELDS = [
    "state",
    "stage",
    "category",
    "healthHttp",
    "accountHttp",
    "extractHttp",
    "healthAttempts",
    "durationMs"
];
const CATEGORIES = new Set([
    "success",
    "health_unavailable",
    "health_http_error",
    "health_down",
    "health_invalid_response",
    "authentication_failed",
    "account_unavailable",
    "account_invalid_response",
    "extract_unavailable",
    "extract_invalid_response",
    "secrets_missing",
    "n8n_bootstrap_failed",
    "n8n_owner_missing",
    "n8n_project_missing",
    "credential_import_failed",
    "credential_cli_spawn_failed",
    "credential_cli_output_too_large",
    "credential_data_rejected",
    "credential_policy_blocked",
    "n8n_database_failed",
    "workflow_import_failed",
    "workflow_execution_failed",
    "result_invalid",
    "monitor_internal_error"
]);

function failure(stage, category) {
    return {
        state: "failure",
        stage,
        category,
        healthHttp: "skipped",
        accountHttp: "skipped",
        extractHttp: "skipped",
        healthAttempts: 0,
        durationMs: 0
    };
}

function isHttpPhase(value) {
    return value === "skipped"
        || value === "unavailable"
        || (Number.isInteger(value) && value >= 100 && value <= 599);
}

export function normalizeReport(value) {
    if (!value || typeof value !== "object" || Array.isArray(value)) return null;
    const keys = Object.keys(value).sort();
    if (keys.join(",") !== [...REPORT_FIELDS].sort().join(",")) return null;
    if (!["success", "failure"].includes(value.state)) return null;
    if (!["health", "account", "extract", "complete"].includes(value.stage)) return null;
    if (!CATEGORIES.has(value.category)) return null;
    if (!isHttpPhase(value.healthHttp) || !isHttpPhase(value.accountHttp) || !isHttpPhase(value.extractHttp)) return null;
    if (!Number.isInteger(value.healthAttempts) || value.healthAttempts < 1 || value.healthAttempts > 10) return null;
    if (!Number.isInteger(value.durationMs) || value.durationMs < 0 || value.durationMs > 720000) return null;
    return Object.fromEntries(REPORT_FIELDS.map(key => [key, value[key]]));
}

function findReport(value, seen = new Set()) {
    if (typeof value === "string") {
        try {
            return findReport(JSON.parse(value), seen);
        } catch {
            return null;
        }
    }
    if (!value || typeof value !== "object" || seen.has(value)) return null;
    seen.add(value);
    const report = normalizeReport(value.json ?? value);
    if (report) return report;
    for (const child of Object.values(value)) {
        const found = findReport(child, seen);
        if (found) return found;
    }
    return null;
}

function parseCliOutput(output) {
    const stack = [];
    let inString = false;
    let escaped = false;
    for (let index = 0; index < output.length; index += 1) {
        const character = output[index];
        if (character === "\n") {
            inString = false;
            escaped = false;
            continue;
        }
        if (inString) {
            if (escaped) escaped = false;
            else if (character === "\\") escaped = true;
            else if (character === '"') inString = false;
            continue;
        }
        if (character === '"') {
            inString = true;
            continue;
        }
        if (character === "{" || character === "[") {
            stack.push({ character, index });
            continue;
        }
        if (character !== "}" && character !== "]") continue;
        const opening = stack.pop();
        if (!opening || (opening.character === "{" ? "}" : "]") !== character) {
            stack.length = 0;
            continue;
        }
        if (opening.character === "{") {
            try {
                const report = findReport(JSON.parse(output.slice(opening.index, index + 1)));
                if (report) return report;
            } catch {
                continue;
            }
        }
    }
    return null;
}

function writeStepSummary(report) {
    const path = process.env.GITHUB_STEP_SUMMARY;
    if (!path) return;
    const label = report.state === "success" ? "Sucesso" : "Falha";
    const lines = [
        "## Monitoramento da API pública",
        "",
        `- Estado: **${label}**`,
        `- Etapa: \`${report.stage}\``,
        `- Categoria: \`${report.category}\``,
        `- Health: \`${report.healthHttp}\``,
        `- Conta: \`${report.accountHttp}\``,
        `- Extrato: \`${report.extractHttp}\``,
        `- Tentativas de health: **${report.healthAttempts}**`,
        `- Duração: **${report.durationMs} ms**`,
        ""
    ];
    appendFileSync(path, `${lines.join("\n")}\n`, { encoding: "utf8" });
}

function runN8n(args, logLevel = process.env.N8N_LOG_LEVEL) {
    return spawnSync("n8n", args, {
        encoding: "utf8",
        env: { ...process.env, N8N_LOG_LEVEL: logLevel },
        stdio: ["ignore", "pipe", "pipe"],
        maxBuffer: 4 * 1024 * 1024
    });
}

function credentialImportFailure(result) {
    if (result.error?.code === "ENOBUFS") return "credential_cli_output_too_large";
    if (result.error) return "credential_cli_spawn_failed";
    const diagnostics = `${result.stdout ?? ""}\n${result.stderr ?? ""}`;
    if (/Failed to find owner/i.test(diagnostics)) return "n8n_owner_missing";
    if (/project/i.test(diagnostics)) return "n8n_project_missing";
    if (/policy|blocked|violation/i.test(diagnostics)) return "credential_policy_blocked";
    if (/database|sqlite|migration|locked/i.test(diagnostics)) return "n8n_database_failed";
    if (/credential.*data|data.*credential|does not seem to contain credentials|missing a type/i.test(diagnostics)) {
        return "credential_data_rejected";
    }
    return "credential_import_failed";
}

async function stopN8nServer(server) {
    if (server.exitCode !== null || server.signalCode !== null) return;
    const exited = once(server, "exit");
    server.kill("SIGTERM");
    await Promise.race([exited, new Promise(resolve => setTimeout(resolve, 2000))]);
    if (server.exitCode === null && server.signalCode === null) {
        const stopped = once(server, "exit");
        server.kill("SIGKILL");
        await stopped;
    }
}

async function bootstrapOwner() {
    const server = spawn("n8n", ["start"], {
        env: process.env,
        stdio: "ignore"
    });
    const address = "http://127.0.0.1:5678";
    let ready = false;
    try {
        const deadline = performance.now() + N8N_BOOTSTRAP_TIMEOUT_MS;
        while (performance.now() < deadline) {
            if (server.exitCode !== null || server.signalCode !== null) return false;
            try {
                const readiness = await fetch(`${address}/healthz/readiness`, {
                    signal: AbortSignal.timeout(1000)
                });
                await readiness.arrayBuffer();
                if (readiness.ok) {
                    ready = true;
                    break;
                }
            } catch {
                // The local server may still be starting and not accepting connections.
            }
            await new Promise(resolve => setTimeout(resolve, 250));
        }
        if (!ready) return false;

        const owner = await fetch(`${address}/rest/owner/setup`, {
            method: "POST",
            headers: { "content-type": "application/json" },
            body: JSON.stringify({
                email: `monitor-${randomBytes(12).toString("hex")}@example.invalid`,
                firstName: "Monitor",
                lastName: "Temporary",
                password: randomBytes(24).toString("base64url")
            }),
            signal: AbortSignal.timeout(5000)
        });
        await owner.arrayBuffer();
        return owner.ok;
    } finally {
        await stopN8nServer(server);
    }
}

async function execute() {
    const cpf = process.env.BANCO_MONITOR_CPF;
    const password = process.env.BANCO_MONITOR_SENHA;
    if (typeof cpf !== "string" || !cpf.trim() || typeof password !== "string" || !password.trim()) {
        return failure("configuration", "secrets_missing");
    }

    const startedAt = Date.now();
    const temporaryRoot = mkdtempSync(join(tmpdir(), "n8n-monitor-"));
    const userFolder = join(temporaryRoot, "user");
    const credentialFile = join(temporaryRoot, "credential.json");
    let report;

    try {
        process.env.N8N_USER_FOLDER = userFolder;
        process.env.N8N_ENCRYPTION_KEY = randomBytes(32).toString("hex");
        process.env.N8N_ENV_FEAT_ENCRYPTION_KEY_ROTATION = "false";
        process.env.N8N_BLOCK_ENV_ACCESS_IN_NODE = "true";
        process.env.N8N_ENFORCE_SETTINGS_FILE_PERMISSIONS = "true";
        process.env.N8N_DIAGNOSTICS_ENABLED = "false";
        process.env.N8N_VERSION_NOTIFICATIONS_ENABLED = "false";
        process.env.N8N_TEMPLATES_ENABLED = "false";
        process.env.N8N_LOG_LEVEL = "error";

        if (!await bootstrapOwner()) {
            report = failure("import", "n8n_bootstrap_failed");
        } else {
            writeFileSync(credentialFile, JSON.stringify([{
                id: CREDENTIAL_ID,
                name: "Monitor API | HTTP Basic",
                type: "httpBasicAuth",
                data: { user: cpf, password }
            }]), { encoding: "utf8", mode: 0o600, flag: "wx" });

            const credentialImport = runN8n(["import:credentials", `--input=${credentialFile}`]);
            unlinkSync(credentialFile);
            if (credentialImport.error || credentialImport.status !== 0) {
                report = failure("import", credentialImportFailure(credentialImport));
            } else {
                const workflowImport = runN8n([
                    "import:workflow",
                    `--input=${WORKFLOW_FILE}`,
                    "--activeState=false"
                ]);
                if (workflowImport.error || workflowImport.status !== 0) {
                    report = failure("import", "workflow_import_failed");
                } else {
                    const execution = runN8n(["execute", `--id=${WORKFLOW_ID}`, "--rawOutput"], "info");
                    if (execution.error || execution.status !== 0) {
                        report = failure("execute", "workflow_execution_failed");
                    } else {
                        report = parseCliOutput(execution.stdout ?? "");
                        if (!report) report = failure("report", "result_invalid");
                    }
                }
            }
        }
    } finally {
        try {
            unlinkSync(credentialFile);
        } catch (error) {
            if (error.code !== "ENOENT") throw error;
        }
        rmSync(temporaryRoot, { recursive: true, force: true });
    }

    if (report.durationMs === 0 && report.stage !== "configuration") {
        report.durationMs = Math.max(0, Date.now() - startedAt);
    }
    writeStepSummary(report);
    return report;
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
    let result;
    try {
        result = await execute();
    } catch {
        result = failure("execute", "monitor_internal_error");
    }

    console.log(JSON.stringify(result));
    if (result.state !== "success") process.exitCode = 1;
}
