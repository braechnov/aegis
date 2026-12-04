import assert from "node:assert/strict";
import http from "node:http";
import test from "node:test";
import { createAegisMcpServer } from "./server.mjs";

test("Aegis MCP server exposes tools and enables continuous development of workflows, metacompilers, compilers, DSL, and EventBus audit", async () => {
  const mcp = createAegisMcpServer({ workspaceRoot: process.cwd() });

  // 1. Initialize handshake
  const initResp = await mcp.handleJsonRpc({
    jsonrpc: "2.0",
    id: 1,
    method: "initialize",
    params: {
      protocolVersion: "2024-11-05",
      capabilities: {},
      clientInfo: { name: "aegis-test-client", version: "1.0.0" },
    },
  });
  assert.equal(initResp.result.serverInfo.name, "@aegis/mcp-server");

  // 2. List all administrative & continuous-dev tools
  const listResp = await mcp.handleJsonRpc({ jsonrpc: "2.0", id: 2, method: "tools/list", params: {} });
  const toolNames = listResp.result.tools.map((t) => t.name);
  for (const required of [
    "aegis_unified_dispatch",
    "aegis_object_manipulate",
    "aegis_workflow_create",
    "aegis_metacompiler_manage",
    "aegis_compiler_dsl_manage",
    "aegis_dsl_and_api_define",
    "aegis_eventbus_and_todo_audit",
  ]) {
    assert.ok(toolNames.includes(required), `Missing MCP tool: ${required}`);
  }

  // 3. Manipulate object / DB adapter via single unified send (no per-table loops)
  const objResp = await mcp.handleJsonRpc({
    jsonrpc: "2.0",
    id: 3,
    method: "tools/call",
    params: {
      name: "aegis_object_manipulate",
      arguments: {
        action: "slot_set",
        receiver: "CasStorage_vt",
        slotKey: "sqlite_ledger_sync",
        slotValue: "verified_epoch_9",
        ternaryState: "RESOLVED",
      },
    },
  });
  const objData = JSON.parse(objResp.result.content[0].text);
  assert.equal(objData.ok, true);
  assert.equal(objData.vtable, "CasStorage_vt");

  // 4. Create BPMN workflow via MCP tool
  const wfResp = await mcp.handleJsonRpc({
    jsonrpc: "2.0",
    id: 4,
    method: "tools/call",
    params: {
      name: "aegis_workflow_create",
      arguments: {
        kind: "bpmn",
        id: "wf-dsl-promote",
        name: "Promote Custom DSL Compiler",
        approverRole: "Compiler Guild",
        targetVTable: "MetaCompiler_vt",
        targetSelector: "#verify",
        autoStart: true,
      },
    },
  });
  const wfData = JSON.parse(wfResp.result.content[0].text);
  assert.equal(wfData.ok, true);
  assert.equal(wfData.workflow.id, "wf-dsl-promote");
  assert.equal(wfData.validation.deadlockFree, true);

  // 5. Modify meta-compiler definition & run self-compilation fixpoint
  const metaResp = await mcp.handleJsonRpc({
    jsonrpc: "2.0",
    id: 5,
    method: "tools/call",
    params: {
      name: "aegis_metacompiler_manage",
      arguments: {
        action: "update",
        id: "aegis-rule-meta",
        name: "Rule Grammar Meta",
        grammar: `.SYNTAX PROG\nSTMT = 'rule' .ID '=' .STRING .OUT('RULE:' *) ;\nPROG = '.AEGIS' $ STMT '.END' ;\n.END`,
        sampleInput: ".AEGIS rule incident_p1 = 'escalate' .END",
      },
    },
  });
  const metaData = JSON.parse(metaResp.result.content[0].text);
  assert.equal(metaData.ok, true);
  assert.equal(metaData.fixpointReached, true);

  // 6. Modify DSL compiler definition & execute DSL program
  const compResp = await mcp.handleJsonRpc({
    jsonrpc: "2.0",
    id: 6,
    method: "tools/call",
    params: {
      name: "aegis_compiler_dsl_manage",
      arguments: {
        action: "update_and_compile",
        compilerId: "itsm-dsl-compiler",
        dslGrammarId: "aegis-rule-meta",
        colaSource: `.COLA\nvtable ItsmPolicy_vt : object_vt [\n  method evaluate "POLICY_RESOLVED(+1)"\n]\nsend ItsmPolicy_vt evaluate ("P1")\n.END`,
      },
    },
  });
  const compData = JSON.parse(compResp.result.content[0].text);
  assert.equal(compData.ok, true);
  assert.ok(compData.registeredVTables.includes("ItsmPolicy_vt"));

  // 7. Define API + DSL route backed by EventBus and invoke via aegis_unified_dispatch
  const dslApiResp = await mcp.handleJsonRpc({
    jsonrpc: "2.0",
    id: 7,
    method: "tools/call",
    params: {
      name: "aegis_dsl_and_api_define",
      arguments: {
        path: "/api/v1/custom/policy-check",
        receiver: "ItsmPolicy_vt",
        selector: "evaluate",
        defaultArg: "P1",
      },
    },
  });
  const dslApiData = JSON.parse(dslApiResp.result.content[0].text);
  assert.equal(dslApiData.ok, true);

  const dispatchResp = await mcp.handleJsonRpc({
    jsonrpc: "2.0",
    id: 8,
    method: "tools/call",
    params: {
      name: "aegis_unified_dispatch",
      arguments: {
        module: "api",
        selector: "invoke_route",
        params: { path: "/api/v1/custom/policy-check" },
      },
    },
  });
  const dispatchData = JSON.parse(dispatchResp.result.content[0].text);
  assert.equal(dispatchData.ok, true);

  // 8. Verify EventBus ledger and TODO(aegis-pure-dispatch) scan across real repo files
  const auditResp = await mcp.handleJsonRpc({
    jsonrpc: "2.0",
    id: 9,
    method: "tools/call",
    params: {
      name: "aegis_eventbus_and_todo_audit",
      arguments: { includeTodoScan: true },
    },
  });
  const auditData = JSON.parse(auditResp.result.content[0].text);
  assert.equal(auditData.ok, true);
  assert.ok(auditData.eventCount >= 5);
  assert.ok(Array.isArray(auditData.nativeTodoAreas) && auditData.nativeTodoAreas.length >= 4);
});

test("Aegis MCP server proxies unified dispatch to live AEGIS_API_URL when configured", async () => {
  const receivedCalls = [];
  const mockApi = http.createServer((req, res) => {
    if (req.url === "/api/v1/dispatch" && req.method === "POST") {
      let body = "";
      req.on("data", (c) => (body += c.toString("utf8")));
      req.on("end", () => {
        const parsed = JSON.parse(body);
        receivedCalls.push(parsed);
        res.writeHead(200, { "Content-Type": "application/json" });
        res.end(
          JSON.stringify({
            ok: true,
            module: parsed.module,
            selector: parsed.selector,
            output: "LIVE_ANDROID_UNIFIED_API_OK",
            epoch: 77,
          })
        );
      });
      return;
    }
    res.writeHead(404);
    res.end();
  });

  await new Promise((resolve) => mockApi.listen(0, "127.0.0.1", resolve));
  const { port } = mockApi.address();

  try {
    const mcp = createAegisMcpServer({
      workspaceRoot: process.cwd(),
      apiBaseUrl: `http://127.0.0.1:${port}`,
    });
    const resp = await mcp.handleJsonRpc({
      jsonrpc: "2.0",
      id: 10,
      method: "tools/call",
      params: {
        name: "aegis_unified_dispatch",
        arguments: {
          module: "kernel",
          selector: "send",
          params: { receiver: "ProbeKernel_vt", selector: "#probe", arg: "helloworld" },
        },
      },
    });
    const data = JSON.parse(resp.result.content[0].text);
    assert.equal(data.ok, true);
    assert.equal(data.output, "LIVE_ANDROID_UNIFIED_API_OK");
    assert.equal(receivedCalls.length, 1);
    assert.equal(receivedCalls[0].module, "kernel");
  } finally {
    await new Promise((resolve) => mockApi.close(resolve));
  }
});

test("Aegis MCP server exposes aegis_tableau_viz unified workbook across Web, Android, and iOS", async () => {
  const mcp = createAegisMcpServer({ workspaceRoot: process.cwd() });
  const listResp = await mcp.handleJsonRpc({ jsonrpc: "2.0", id: 20, method: "tools/list", params: {} });
  const toolNames = listResp.result.tools.map((t) => t.name);
  assert.ok(toolNames.includes("aegis_tableau_viz"), "Missing aegis_tableau_viz MCP tool");

  const vizResp = await mcp.handleJsonRpc({
    jsonrpc: "2.0",
    id: 21,
    method: "tools/call",
    params: {
      name: "aegis_tableau_viz",
      arguments: {
        platform: "ios",
        dataSource: "kernel_vtables",
        markType: "bar",
      },
    },
  });
  const vizData = JSON.parse(vizResp.result.content[0].text);
  assert.equal(vizData.ok, true);
  assert.equal(vizData.workbook.workbookId, "aegis-unified-tableau");
  assert.equal(vizData.workbook.targetPlatform, "ios");
  assert.equal(vizData.workbook.activeSheet.dataSource, "kernel_vtables");
  assert.deepEqual(vizData.workbook.supportedPlatforms, ["web", "android", "ios"]);

  // Verify user-chosen VTable creation and renaming via aegis_object_manipulate
  const createVtResp = await mcp.handleJsonRpc({
    jsonrpc: "2.0",
    id: 22,
    method: "tools/call",
    params: {
      name: "aegis_object_manipulate",
      arguments: {
        action: "create_vtable",
        receiver: "OrdersLedger_vt",
        parent: "object_vt",
      },
    },
  });
  const createVtData = JSON.parse(createVtResp.result.content[0].text);
  assert.equal(createVtData.ok, true);
  assert.equal(createVtData.vtable, "OrdersLedger_vt");

  const renameVtResp = await mcp.handleJsonRpc({
    jsonrpc: "2.0",
    id: 23,
    method: "tools/call",
    params: {
      name: "aegis_object_manipulate",
      arguments: {
        action: "rename_vtable",
        receiver: "OrdersLedger_vt",
        newName: "InvoicesJournal_vt",
      },
    },
  });
  const renameVtData = JSON.parse(renameVtResp.result.content[0].text);
  assert.equal(renameVtData.ok, true);
  assert.equal(renameVtData.vtable, "InvoicesJournal_vt");
});

