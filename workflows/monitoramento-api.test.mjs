import assert from "node:assert/strict";
import { existsSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { randomUUID } from "node:crypto";
import { spawn } from "node:child_process";
import { createServer } from "node:http";
import { test } from "node:test";
import { runInNewContext } from "node:vm";

import { normalizeReport } from "./executar-monitoramento.mjs";

const workflowPath = new URL("./monitoramento-api-publica.json", import.meta.url);
const runnerPath = new URL("./executar-monitoramento.mjs", import.meta.url);
const image = "docker.n8n.io/n8nio/n8n:3.5.8";
const cpf = "12345678909";
const senha = "monitor-canary-password";
const titular = "monitor-canary-titular";
const basicToken = Buffer.from(`${cpf}:${senha}`).toString("base64");
const paths = ["/actuator/health", "/contas/me", "/contas/me/extrato?limite=1"];

test("exports an inactive monitor workflow with read-only checks and no execution retention", () => {
    assert.ok(existsSync(workflowPath), "the exported monitoring workflow must exist");
    const workflow = JSON.parse(readFileSync(workflowPath, "utf8"));
    const nodes = workflow.nodes;
    const requests = nodes.filter(node => node.type === "n8n-nodes-base.httpRequest");

    assert.equal(workflow.active, false);
    assert.ok(nodes.some(node => node.type === "n8n-nodes-base.manualTrigger"));
    const wait = nodes.find(node => node.type === "n8n-nodes-base.wait");
    assert.deepEqual(wait.parameters, { amount: 30, unit: "seconds" });
    assert.deepEqual(requests.map(node => node.parameters.method), ["GET", "GET", "GET"]);
    assert.deepEqual(requests.map(node => new URL(node.parameters.url).pathname), [
        "/actuator/health",
        "/contas/me",
        "/contas/me/extrato"
    ]);
    assert.ok(requests.every(node => node.parameters.options.timeout === 20000));
    assert.ok(requests.every(node => node.parameters.options.redirect.redirect.followRedirects === false));
    assert.equal(new Set(requests.slice(1).map(node => node.credentials.httpBasicAuth.id)).size, 1);
    assert.equal(workflow.settings.saveExecutionProgress, false);
    assert.equal(workflow.settings.saveManualExecutions, false);
    assert.equal(workflow.settings.saveDataSuccessExecution, "none");
    assert.equal(workflow.settings.saveDataErrorExecution, "none");
});

test("retries transient health responses through attempt nine and stops on attempt ten", () => {
    const workflow = JSON.parse(readFileSync(workflowPath, "utf8"));
    const classifier = workflow.nodes.find(node => node.name === "Classificar health");
    const classify = (healthAttempts, response) => runInNewContext(`(() => {${classifier.parameters.jsCode}})()`, {
        $input: { first: () => ({ json: response }) },
        $: () => ({ item: { json: { healthAttempts, startedAt: 0 } } })
    })[0].json;

    for (let attempt = 1; attempt < 10; attempt += 1) {
        assert.equal(classify(attempt, { statusCode: 503 }).state, "retry", `attempt ${attempt}`);
    }
    const failure = classify(10, { statusCode: 503 });
    assert.equal(failure.state, "failure");
    assert.equal(failure.category, "health_unavailable");
    assert.equal(classify(10, { statusCode: 200, bodyText: '{"status":"UP"}' }).state, "up");
});

test("validates reports against the ten-attempt and twelve-minute limits", () => {
    const report = {
        state: "success",
        stage: "complete",
        category: "success",
        healthHttp: 200,
        accountHttp: 200,
        extractHttp: 200,
        healthAttempts: 10,
        durationMs: 720000
    };
    assert.deepEqual(normalizeReport(report), report);
    assert.equal(normalizeReport({ ...report, healthAttempts: 11 }), null);
    assert.equal(normalizeReport({ ...report, durationMs: 720001 }), null);
});

async function dockerRun(args, env = {}) {
    const child = spawn("docker", args, {
        env: { ...process.env, ...env },
        stdio: ["ignore", "pipe", "pipe"]
    });
    let stdout = "";
    let stderr = "";
    child.stdout.setEncoding("utf8").on("data", chunk => { stdout += chunk; });
    child.stderr.setEncoding("utf8").on("data", chunk => { stderr += chunk; });
    const timeout = setTimeout(() => child.kill("SIGTERM"), 240000);
    const status = await new Promise((resolve, reject) => {
        child.once("error", reject);
        child.once("close", resolve);
    }).finally(() => clearTimeout(timeout));
    return { status, stdout, stderr };
}

function response(res, status, value, contentType = "application/json") {
    res.writeHead(status, { "content-type": contentType });
    res.end(typeof value === "string" ? value : JSON.stringify(value));
}

async function executeScenario(t, handlers, { secrets = true } = {}) {
    assert.ok(existsSync(workflowPath), "the exported monitoring workflow must exist");
    assert.ok(existsSync(runnerPath), "the container runner must exist");
    const calls = [];
    const server = createServer((req, res) => {
        calls.push({
            method: req.method,
            path: req.url,
            authorization: req.headers.authorization ?? null
        });
        const handler = handlers[req.url.split("?")[0]];
        if (!handler) {
            response(res, 404, { status: "NOT_FOUND" });
            return;
        }
        Promise.resolve(handler(req, res, calls)).catch(() => response(res, 500, { status: "ERROR" }));
    });
    server.listen(0, "0.0.0.0");
    await new Promise((resolve, reject) => {
        server.once("listening", resolve);
        server.once("error", reject);
    });
    t.after(() => new Promise(resolve => {
        server.closeAllConnections();
        server.close(resolve);
    }));

    const directory = mkdtempSync(join(tmpdir(), "n8n-monitor-test-"));
    t.after(() => rmSync(directory, { recursive: true, force: true }));
    const fixture = JSON.parse(readFileSync(workflowPath, "utf8"));
    const origin = `http://host.docker.internal:${server.address().port}`;
    for (const node of fixture.nodes) {
        if (node.type === "n8n-nodes-base.httpRequest") {
            node.parameters.url = `${origin}${new URL(node.parameters.url).pathname}`;
        }
        if (node.type === "n8n-nodes-base.wait") {
            node.parameters.amount = 1;
            node.parameters.unit = "seconds";
        }
    }
    writeFileSync(join(directory, "monitoramento-api-publica.json"), JSON.stringify(fixture));
    const runner = readFileSync(runnerPath, "utf8");
    writeFileSync(join(directory, "executar-monitoramento.mjs"), runner);

    const name = `n8n-monitor-test-${randomUUID()}`;
    const args = [
        "run", "--rm", "--name", name,
        ...(process.platform === "win32" ? [] : ["--add-host", "host.docker.internal:host-gateway"]),
        "--mount", `type=bind,source=${directory},target=/workflows,readonly`,
        "--env", "N8N_BLOCK_ENV_ACCESS_IN_NODE=true",
        "--env", "N8N_ENFORCE_SETTINGS_FILE_PERMISSIONS=true",
        "--env", "N8N_MONITOR_WORKFLOW=/workflows/monitoramento-api-publica.json",
        "--env", "BANCO_MONITOR_CPF",
        "--env", "BANCO_MONITOR_SENHA",
        "--entrypoint", "node", image, "/workflows/executar-monitoramento.mjs"
    ];
    const env = secrets
        ? { BANCO_MONITOR_CPF: cpf, BANCO_MONITOR_SENHA: senha }
        : { BANCO_MONITOR_CPF: "", BANCO_MONITOR_SENHA: "" };
    const result = await dockerRun(args, env);
    const combinedOutput = result.stdout + result.stderr;
    for (const sensitiveValue of [cpf, senha, titular, basicToken]) {
        assert.ok(!combinedOutput.includes(sensitiveValue), "container output must not expose sensitive data");
    }
    const lines = result.stdout.trim().split(/\r?\n/);
    let summary;
    try {
        summary = JSON.parse(lines.at(-1));
    } catch {
        assert.fail("container must emit one sanitized JSON summary");
    }
    return { status: result.status, summary, calls, output: combinedOutput };
}

function successfulApi() {
    return {
        "/actuator/health": (_req, res) => response(res, 200, { status: "UP" }),
        "/contas/me": (_req, res) => response(res, 200, {
            cpf,
            titular,
            tipo: "CORRENTE",
            saldo: 0
        }),
        "/contas/me/extrato": (_req, res) => response(res, 200, {
            cpf,
            titular,
            transacoes: []
        })
    };
}

function assertCallOrder(calls, expectedPaths) {
    assert.deepEqual(calls.map(call => call.path), expectedPaths);
    assert.ok(calls.every(call => call.method === "GET"));
    const expectedAuthorization = `Basic ${basicToken}`;
    assert.ok(calls.filter(call => call.path === "/actuator/health").every(call => call.authorization === null));
    assert.ok(calls.filter(call => call.path !== "/actuator/health").every(call => call.authorization === expectedAuthorization));
}

function safeOutputPreview(output) {
    return output.split(/\r?\n/).slice(0, 12).map(line => line
        .replaceAll(cpf, "[CPF]")
        .replaceAll(senha, "[PASSWORD]")
        .replaceAll(titular, "[TITULAR]")
        .replace(/Basic [A-Za-z0-9+/=]+/g, "Basic [AUTH]")
        .replace(/\b[A-Za-z0-9_-]{24,}\b/g, "[TOKEN]")
        .replace(/"[^"]*"/g, '"[VALUE]"')
        .slice(0, 180));
}

function assertMonitorSuccess(result) {
    assert.equal(result.status, 0, JSON.stringify({
        summary: result.summary,
        calls: result.calls.map(({ method, path }) => [method, path]),
        preview: safeOutputPreview(result.output)
    }));
}

test("succeeds with an empty statement and sends only the three expected GET requests", { timeout: 300000 }, async t => {
    const result = await executeScenario(t, successfulApi());
    assertMonitorSuccess(result);
    assert.deepEqual(result.summary, {
        state: "success",
        stage: "complete",
        category: "success",
        healthHttp: 200,
        accountHttp: 200,
        extractHttp: 200,
        healthAttempts: 1,
        durationMs: result.summary.durationMs
    });
    assertCallOrder(result.calls, paths);
    assert.ok(Number.isInteger(result.summary.durationMs));
});

test("recovers on the tenth health attempt without repeating authenticated requests", { timeout: 300000 }, async t => {
    let healthCalls = 0;
    const handlers = successfulApi();
    handlers["/actuator/health"] = (_req, res) => {
        healthCalls += 1;
        if (healthCalls < 10) {
            response(res, 503, { status: "STARTING" });
        } else {
            response(res, 200, { status: "UP" });
        }
    };
    const result = await executeScenario(t, handlers);
    assertMonitorSuccess(result);
    assert.equal(result.summary.healthAttempts, 10);
    assertCallOrder(result.calls, [...Array(9).fill("/actuator/health"), ...paths]);
});

test("retries the Render HTML startup page returned with HTTP 200", { timeout: 300000 }, async t => {
    let healthCalls = 0;
    const handlers = successfulApi();
    handlers["/actuator/health"] = (_req, res) => {
        healthCalls += 1;
        if (healthCalls === 1) {
            response(res, 200, "<html>Starting service</html>", "text/html");
        } else {
            response(res, 200, { status: "UP" });
        }
    };
    const result = await executeScenario(t, handlers);
    assert.equal(result.status, 0);
    assert.equal(result.summary.healthAttempts, 2);
    assertCallOrder(result.calls, ["/actuator/health", ...paths]);
});

test("fails after exhausting transient health retries", { timeout: 300000 }, async t => {
    const result = await executeScenario(t, {
        "/actuator/health": (_req, res) => response(res, 503, { status: "STARTING" })
    });
    assert.equal(result.status, 1);
    assert.equal(result.summary.state, "failure");
    assert.equal(result.summary.stage, "health");
    assert.equal(result.summary.category, "health_unavailable");
    assert.equal(result.summary.healthAttempts, 10);
    assertCallOrder(result.calls, Array(10).fill("/actuator/health"));
});

test("retries and reports an unavailable health transport", { timeout: 300000 }, async t => {
    const result = await executeScenario(t, {
        "/actuator/health": req => req.socket.destroy()
    });
    assert.equal(result.status, 1);
    assert.equal(result.summary.category, "health_unavailable");
    assert.equal(result.summary.healthHttp, "unavailable");
    assert.equal(result.summary.healthAttempts, 10);
    assertCallOrder(result.calls, Array(10).fill("/actuator/health"));
});

test("reports authentication failure without retrying or querying the statement", { timeout: 300000 }, async t => {
    const handlers = successfulApi();
    handlers["/contas/me"] = (_req, res) => response(res, 401, { detail: cpf });
    const result = await executeScenario(t, handlers);
    assert.equal(result.status, 1);
    assert.equal(result.summary.state, "failure");
    assert.equal(result.summary.stage, "account");
    assert.equal(result.summary.accountHttp, 401);
    assert.equal(result.summary.extractHttp, "skipped");
    assertCallOrder(result.calls, paths.slice(0, 2));
});

test("reports authenticated API unavailability and skips the statement request", { timeout: 300000 }, async t => {
    const handlers = successfulApi();
    handlers["/contas/me"] = (_req, res) => response(res, 503, { detail: titular });
    const result = await executeScenario(t, handlers);
    assert.equal(result.status, 1);
    assert.equal(result.summary.stage, "account");
    assert.equal(result.summary.accountHttp, 503);
    assert.equal(result.summary.extractHttp, "skipped");
    assertCallOrder(result.calls, paths.slice(0, 2));
});

test("does not retry the authenticated API after HTTP 429", { timeout: 300000 }, async t => {
    const handlers = successfulApi();
    handlers["/contas/me"] = (_req, res) => response(res, 429, { detail: "rate limited" });
    const result = await executeScenario(t, handlers);
    assert.equal(result.status, 1);
    assert.equal(result.summary.stage, "account");
    assert.equal(result.summary.accountHttp, 429);
    assert.equal(result.summary.extractHttp, "skipped");
    assertCallOrder(result.calls, paths.slice(0, 2));
});

test("does not follow a health redirect", { timeout: 300000 }, async t => {
    let redirected = false;
    const result = await executeScenario(t, {
        "/actuator/health": (_req, res) => {
            res.writeHead(302, { location: "/contas/me" });
            res.end();
        },
        "/contas/me": (_req, res) => {
            redirected = true;
            response(res, 200, { cpf, titular, tipo: "CORRENTE", saldo: 0 });
        }
    });
    assert.equal(result.status, 1);
    assert.equal(result.summary.stage, "health");
    assert.equal(result.summary.healthHttp, 302);
    assert.equal(redirected, false);
    assert.deepEqual(result.calls.map(call => call.path), ["/actuator/health"]);
});

test("fails closed when the monitor credentials are missing", { timeout: 300000 }, async t => {
    const result = await executeScenario(t, successfulApi(), { secrets: false });
    assert.equal(result.status, 1);
    assert.equal(result.summary.state, "failure");
    assert.equal(result.summary.stage, "configuration");
    assert.equal(result.summary.category, "secrets_missing");
    assert.deepEqual(result.calls, []);
});
