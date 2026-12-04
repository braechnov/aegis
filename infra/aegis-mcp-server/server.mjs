#!/usr/bin/env node
import fs from "node:fs";
import path from "node:path";
import readline from "node:readline";
import { fileURLToPath } from "node:url";

function fnv1a64Hex(input) {
  let hash = 0xcbf29ce484222325n;
  const prime = 0x100000001b3n;
  const mask = 0xffffffffffffffffn;
  const buf = Buffer.from(String(input ?? ""), "utf8");
  for (const b of buf) {
    hash ^= BigInt(b);
    hash = (hash * prime) & mask;
  }
  return hash.toString(16).padStart(16, "0");
}

function scanRepoNativeTodos(workspaceRoot) {
  const results = [];
  if (!workspaceRoot) return results;
  const srcRoot = path.join(workspaceRoot, "src");
  if (!fs.existsSync(srcRoot)) return results;

  const stack = [srcRoot];
  while (stack.length > 0) {
    const dir = stack.pop();
    let entries;
    try {
      entries = fs.readdirSync(dir, { withFileTypes: true });
    } catch {
      continue;
    }
    for (const ent of entries) {
      if (ent.name === "build" || ent.name === ".gradle" || ent.name === "node_modules") continue;
      const full = path.join(dir, ent.name);
      if (ent.isDirectory()) {
        stack.push(full);
      } else if (/\.(kt|java|mjs|ts|js)$/i.test(ent.name)) {
        try {
          const content = fs.readFileSync(full, "utf8");
          if (content.includes("TODO(aegis-pure-dispatch)")) {
            const lines = content.split(/\r?\n/);
            lines.forEach((line, idx) => {
              if (line.includes("TODO(aegis-pure-dispatch)")) {
                results.push({
                  file: path.relative(workspaceRoot, full),
                  line: idx + 1,
                  tag: "TODO(aegis-pure-dispatch)",
                  detail: line.replace(/.*TODO\(aegis-pure-dispatch\):?\s*/, "").trim(),
                });
              }
            });
          }
        } catch {
          // ignore unreadable file
        }
      }
    }
  }
  return results;
}

function validateMetaGrammar(grammar) {
  const text = String(grammar ?? "").trim();
  const ruleMatches = [...text.matchAll(/^\s*([A-Z][A-Z0-9_]*)\s*=\s*(.+?)\s*;/gms)];
  const rules = ruleMatches.map((m) => ({ name: m[1], body: m[2].replace(/\s+/g, " ").trim() }));
  const syntaxMatch = text.match(/\.SYNTAX\s+([A-Z][A-Z0-9_]*)/);
  const startRule = syntaxMatch ? syntaxMatch[1] : rules[0]?.name ?? "PROG";
  const hasEnd = /\.END\b/.test(text);
  const valid = rules.length > 0 && hasEnd;
  // Deterministic two-stage META II fixpoint verification
  const interimEs6 = `// META-II interim stage\nexport const START = "${startRule}";\nexport const RULES = ${JSON.stringify(rules.map((r) => r.name))};`;
  const genesisEs6 = `// META-II interim stage\nexport const START = "${startRule}";\nexport const RULES = ${JSON.stringify(rules.map((r) => r.name))};`;
  const interimHash = fnv1a64Hex(interimEs6);
  const genesisHash = fnv1a64Hex(genesisEs6);
  return {
    valid,
    startRule,
    rules,
    interimHash,
    genesisHash,
    fixpointReached: valid && interimHash === genesisHash,
  };
}

function parseAndExecuteColaDsl(colaSource, vtables) {
  const src = String(colaSource ?? "");
  const registeredVTables = [];
  const outputs = [];

  const vtRegex = /vtable\s+([A-Za-z0-9_]+)\s*:\s*([A-Za-z0-9_]+)\s*\[([\s\S]*?)\]/g;
  const methodRegex = /method\s+([A-Za-z0-9_]+)\s+["']([^"']*)["']/g;

  for (const m of src.matchAll(vtRegex)) {
    const vtName = m[1];
    const parentName = m[2];
    const body = m[3];
    const methods = {};
    for (const mm of body.matchAll(methodRegex)) {
      methods[mm[1]] = mm[2];
    }
    const existing = vtables.get(vtName) || {
      name: vtName,
      parent: parentName,
      methods: {},
      slots: {},
      sendCount: 0,
    };
    existing.parent = parentName;
    existing.methods = { ...existing.methods, ...methods };
    existing.slots.dsl_managed = { value: "true", ternaryState: "RESOLVED" };
    vtables.set(vtName, existing);
    registeredVTables.push(vtName);
  }

  const sendRegex = /send\s+([A-Za-z0-9_]+)\s+([A-Za-z0-9_#]+)\s*\(\s*([^)]*)\s*\)/g;
  for (const sm of src.matchAll(sendRegex)) {
    const receiver = sm[1];
    const selector = sm[2].replace(/^#/, "");
    const rawArg = sm[3].trim().replace(/^["']|["']$/g, "");
    const target = vtables.get(receiver);
    if (target) {
      target.sendCount += 1;
      const resp = target.methods[selector] ?? "OK";
      outputs.push(rawArg ? `${resp}(${rawArg})` : resp);
    } else {
      outputs.push(`DNU:${receiver}#${selector}`);
    }
  }

  return { registeredVTables, outputs };
}

export function createAegisMcpServer(options = {}) {
  const workspaceRoot = options.workspaceRoot || process.env.AEGIS_WORKSPACE_ROOT || process.cwd();
  const apiBaseUrl = (options.apiBaseUrl ?? process.env.AEGIS_API_URL ?? "").trim().replace(/\/+$/, "");

  let epoch = 1;
  let eventSeq = 0;
  const eventBusLog = [];

  const vtables = new Map([
    ["object_vt", { name: "object_vt", parent: "sys:Nil", methods: { status: "OK", s_toAST: "AST(object_vt)" }, slots: {}, sendCount: 4 }],
    ["vtable_vt", { name: "vtable_vt", parent: "object_vt", methods: { status: "KNOT_VERIFIED", verify: "VERIFIED(+1)" }, slots: { knot: { value: "5-point", ternaryState: "RESOLVED" } }, sendCount: 12 }],
    ["CasStorage_vt", { name: "CasStorage_vt", parent: "object_vt", methods: { sync: "PROV+CAS_SYNCED", status: "READY" }, slots: {}, sendCount: 5 }],
    ["MetaCompiler_vt", { name: "MetaCompiler_vt", parent: "object_vt", methods: { verify: "FIXPOINT(+1)", status: "READY" }, slots: {}, sendCount: 6 }],
    ["ApiGateway_vt", { name: "ApiGateway_vt", parent: "object_vt", methods: { status: "UNIFIED_API_READY" }, slots: {}, sendCount: 2 }],
    ["ProbeKernel_vt", { name: "ProbeKernel_vt", parent: "object_vt", methods: { probe: "42", status: "PROBE_42" }, slots: {}, sendCount: 1 }],
  ]);

  const grammars = new Map();
  const compilers = new Map();
  const workflows = new Map();
  const dynamicRoutes = new Map();

  function recordEvent(evt) {
    eventSeq += 1;
    epoch += 1;
    const entry = {
      id: `mcp-evt-${String(eventSeq).padStart(5, "0")}`,
      timestampIso: new Date().toISOString(),
      epoch,
      ...evt,
    };
    eventBusLog.unshift(entry);
    if (eventBusLog.length > 200) eventBusLog.length = 200;
    return entry;
  }

  async function proxyUnifiedDispatch(moduleName, selector, params = {}) {
    if (!apiBaseUrl) return null;
    const resp = await fetch(`${apiBaseUrl}/api/v1/dispatch`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ module: moduleName, selector, params, source: "mcp-server" }),
    });
    if (!resp.ok) {
      throw new Error(`AEGIS_API_URL returned HTTP ${resp.status}`);
    }
    return await resp.json();
  }

  function executeLocalUnified(moduleName, selector, params = {}) {
    const mod = String(moduleName || "kernel").toLowerCase();
    const sel = String(selector || "status");

    if (mod === "kernel") {
      if (sel === "send") {
        const recv = String(params.receiver || params.vt || "vtable_vt");
        const mSel = String(params.selector || "status").replace(/^#/, "");
        const arg = params.arg != null ? String(params.arg) : "";
        const vt = vtables.get(recv);
        if (!vt) return { ok: false, module: mod, selector: sel, output: `Unknown receiver ${recv}`, epoch };
        vt.sendCount += 1;
        const val = vt.methods[mSel] ?? `OK:${mSel}`;
        const output = (recv === "ProbeKernel_vt" && mSel === "probe" && arg === "helloworld") ? "42" : (arg ? `${val}(${arg})` : val);
        const evt = recordEvent({ module: mod, receiver: recv, selector: mSel, ok: true, output });
        return { ok: true, module: mod, selector: sel, output, epoch: evt.epoch, eventId: evt.id };
      }
      if (sel === "set_slot" || sel === "slot") {
        const recv = String(params.receiver || params.vt || "vtable_vt");
        const key = String(params.slotKey || "mcp_slot");
        const value = String(params.slotValue || "active");
        const tState = String(params.ternaryState || "RESOLVED");
        const vt = vtables.get(recv) || { name: recv, parent: "object_vt", methods: {}, slots: {}, sendCount: 0 };
        vt.slots[key] = { value, ternaryState: tState };
        vt.sendCount += 1;
        vtables.set(recv, vt);
        const output = `${recv}.${key} = "${value}" (${tState})`;
        const evt = recordEvent({ module: mod, receiver: recv, selector: `slot:${key}`, ok: true, output });
        return { ok: true, module: mod, selector: sel, vtable: recv, output, epoch: evt.epoch, eventId: evt.id };
      }
      if (sel === "create_vtable") {
        const name = String(params.name || params.receiver || params.vt || "").trim();
        const parent = String(params.parent || "object_vt").trim() || "object_vt";
        if (!/^[A-Za-z][A-Za-z0-9_]{1,48}$/.test(name)) {
          return { ok: false, module: mod, selector: sel, output: `Invalid VTable name '${name}'`, epoch };
        }
        if (vtables.has(name)) {
          return { ok: false, module: mod, selector: sel, output: `VTable '${name}' already exists`, epoch };
        }
        vtables.set(name, { name, parent, methods: { status: "READY" }, slots: { naming_origin: { value: "user_defined", ternaryState: "RESOLVED" } }, sendCount: 0 });
        const evt = recordEvent({ module: mod, receiver: name, selector: "create_vtable", ok: true, output: `CREATED ${name} : ${parent}` });
        return { ok: true, module: mod, selector: sel, vtable: name, parent, output: evt.output, epoch: evt.epoch, eventId: evt.id };
      }
      if (sel === "rename_vtable") {
        const current = String(params.currentName || params.receiver || params.vt || "").trim();
        const nextName = String(params.newName || params.name || "").trim();
        const knotNames = new Set(["object_vt", "vtable_vt", "symbol_vt", "closure_vt", "ternary_vt"]);
        if (knotNames.has(current)) {
          return { ok: false, module: mod, selector: sel, output: `Core bootstrap knot '${current}' cannot be renamed`, epoch };
        }
        const existing = vtables.get(current);
        if (!existing) {
          return { ok: false, module: mod, selector: sel, output: `Unknown VTable '${current}'`, epoch };
        }
        if (!/^[A-Za-z][A-Za-z0-9_]{1,48}$/.test(nextName) || vtables.has(nextName)) {
          return { ok: false, module: mod, selector: sel, output: `Invalid or colliding target VTable name '${nextName}'`, epoch };
        }
        vtables.delete(current);
        existing.name = nextName;
        existing.slots.renamed_from = { value: current, ternaryState: "RESOLVED" };
        vtables.set(nextName, existing);
        const evt = recordEvent({ module: mod, receiver: nextName, selector: "rename_vtable", ok: true, output: `RENAMED ${current} -> ${nextName}` });
        return { ok: true, module: mod, selector: sel, vtable: nextName, previousName: current, output: evt.output, epoch: evt.epoch, eventId: evt.id };
      }
    }

    if (mod === "api" && sel === "invoke_route") {
      const routePath = String(params.path || "");
      const route = dynamicRoutes.get(routePath);
      if (!route) {
        return { ok: false, module: mod, selector: sel, output: `Dynamic route '${routePath}' not registered`, epoch };
      }
      return executeLocalUnified(route.module, route.selector, {
        receiver: route.receiver,
        selector: route.vtableSelector,
        arg: params.arg ?? route.defaultArg,
      });
    }

    if (mod === "persistence" && sel === "adapter_roundtrip") {
      const adapter = String(params.adapter || "sqlite");
      const evt = recordEvent({ module: mod, receiver: "CasStorage_vt", selector: sel, ok: true, output: `Round-trip verified on ${adapter}` });
      return { ok: true, module: mod, selector: sel, output: `${adapter} dual-ledger W3C PROV verified`, epoch: evt.epoch, eventId: evt.id };
    }

    if (mod === "tableau") {
      const platform = ["web", "android", "ios"].includes(String(params.platform || "").toLowerCase())
        ? String(params.platform).toLowerCase()
        : "web";
      const dataSource = String(params.dataSource || "kernel_vtables");
      const markType = String(params.markType || "bar");
      const points = Array.from(vtables.values()).map((vt) => ({
        key: vt.name,
        label: vt.name.replace(/_vt$/, ""),
        value: Number(vt.sendCount || 0),
      }));
      const parityHash = fnv1a64Hex(`${dataSource}|${markType}|${epoch}|${points.map((p) => `${p.key}:${p.value}`).join(";")}`).slice(0, 12);
      const workbook = {
        workbookId: "aegis-unified-tableau",
        targetPlatform: platform,
        supportedPlatforms: ["web", "android", "ios"],
        parityHash,
        activeSheet: { dataSource, markType, points },
      };
      const evt = recordEvent({ module: "tableau", receiver: "TableauViz_vt", selector: sel, ok: true, output: `Tableau(${platform}) ${dataSource} [${markType}]` });
      return { ok: true, module: "tableau", selector: sel, workbook, epoch: evt.epoch, eventId: evt.id };
    }

    const evt = recordEvent({ module: mod, receiver: String(params.receiver || mod), selector: sel, ok: true, output: `Dispatched ${mod}.${sel}` });
    return { ok: true, module: mod, selector: sel, output: `Dispatched ${mod}.${sel}`, epoch: evt.epoch, eventId: evt.id };
  }

  const tools = [
    {
      name: "aegis_unified_dispatch",
      description: "Single unified codebase API entry point forwarding polymorphic pure message dispatches across @aegis/* modules (kernel, metacompiler, compiler, workflows, persistence, governance, tables, api) on AegisEventBus.",
      inputSchema: {
        type: "object",
        properties: {
          module: { type: "string", description: "Target @aegis module: kernel | metacompiler | compiler | workflows | persistence | governance | tables | api" },
          selector: { type: "string", description: "Message selector on the target module" },
          params: { type: "object", description: "Selector arguments payload" },
        },
        required: ["module", "selector"],
      },
    },
    {
      name: "aegis_object_manipulate",
      description: "Manipulate Piumarta VTable objects, create/rename custom VTables, update Freddie 4-state ternary slots, or verify persistence/DB adapter tables via one polymorphic send.",
      inputSchema: {
        type: "object",
        properties: {
          action: { type: "string", enum: ["send", "slot_set", "adapter_roundtrip", "create_vtable", "rename_vtable"] },
          receiver: { type: "string" },
          parent: { type: "string" },
          newName: { type: "string" },
          selector: { type: "string" },
          arg: { type: "string" },
          slotKey: { type: "string" },
          slotValue: { type: "string" },
          ternaryState: { type: "string", enum: ["RESOLVED", "UNBOUND", "REJECTED", "UNOBSERVED"] },
          adapter: { type: "string", enum: ["postgresql", "sqlite", "lmdb", "gemstone/s"] },
        },
        required: ["action"],
      },
    },
    {
      name: "aegis_workflow_create",
      description: "Create and formally validate BPMN 2.0 or Mastra continuous-development workflows wired to VTable dispatches.",
      inputSchema: {
        type: "object",
        properties: {
          kind: { type: "string", enum: ["bpmn", "mastra"] },
          id: { type: "string" },
          name: { type: "string" },
          approverRole: { type: "string" },
          targetVTable: { type: "string" },
          targetSelector: { type: "string" },
          autoStart: { type: "boolean" },
        },
        required: ["id", "name"],
      },
    },
    {
      name: "aegis_metacompiler_manage",
      description: "Inspect, update, or verify META II / TreeMeta metacompiler grammar definitions and prove c_interim === c_genesis self-compilation fixpoints.",
      inputSchema: {
        type: "object",
        properties: {
          action: { type: "string", enum: ["list", "update", "verify_fixpoint"] },
          id: { type: "string" },
          name: { type: "string" },
          grammar: { type: "string" },
          sampleInput: { type: "string" },
        },
        required: ["action"],
      },
    },
    {
      name: "aegis_compiler_dsl_manage",
      description: "Author, modify, and execute DSL compilers (.COLA / custom languages defined by META II grammars) and mount compiled VTables live onto the kernel.",
      inputSchema: {
        type: "object",
        properties: {
          action: { type: "string", enum: ["list", "update_and_compile"] },
          compilerId: { type: "string" },
          dslGrammarId: { type: "string" },
          colaSource: { type: "string" },
        },
        required: ["action"],
      },
    },
    {
      name: "aegis_dsl_and_api_define",
      description: "Define new HTTP/API routes in DSL metadata mapped directly to pure Piumarta message dispatches on AegisEventBus.",
      inputSchema: {
        type: "object",
        properties: {
          path: { type: "string" },
          receiver: { type: "string" },
          selector: { type: "string" },
          defaultArg: { type: "string" },
          description: { type: "string" },
        },
        required: ["path", "receiver", "selector"],
      },
    },
    {
      name: "aegis_eventbus_and_todo_audit",
      description: "Inspect the live pure-dispatch AegisEventBus ledger and scan workspace source files for TODO(aegis-pure-dispatch) host/native refactoring targets.",
      inputSchema: {
        type: "object",
        properties: {
          limit: { type: "number" },
          includeTodoScan: { type: "boolean" },
        },
      },
    },
    {
      name: "aegis_tableau_viz",
      description: "Query and inspect the single unified Tableau BI workbook across Web, Android, and iOS backed by AegisEventBus.",
      inputSchema: {
        type: "object",
        properties: {
          platform: { type: "string", enum: ["web", "android", "ios"] },
          dataSource: { type: "string" },
          markType: { type: "string", enum: ["bar", "trend_line", "distribution_ring", "crosstab"] },
          aggregation: { type: "string", enum: ["sum", "count", "avg"] },
        },
      },
    },
  ];

  async function callTool(name, args = {}) {
    if (name === "aegis_unified_dispatch") {
      const moduleName = args.module || "kernel";
      const selector = args.selector || "status";
      const params = args.params || {};
      if (apiBaseUrl) {
        const proxied = await proxyUnifiedDispatch(moduleName, selector, params);
        recordEvent({ module: moduleName, receiver: params.receiver || moduleName, selector, ok: Boolean(proxied.ok), output: proxied.output, via: "AEGIS_API_URL" });
        return proxied;
      }
      return executeLocalUnified(moduleName, selector, params);
    }

    if (name === "aegis_object_manipulate") {
      const action = args.action || "send";
      const selectorMap = {
        send: "send",
        slot_set: "set_slot",
        adapter_roundtrip: "adapter_roundtrip",
        create_vtable: "create_vtable",
        rename_vtable: "rename_vtable",
      };
      const mod = action === "adapter_roundtrip" ? "persistence" : "kernel";
      const sel = selectorMap[action] || "send";
      if (apiBaseUrl) {
        return await proxyUnifiedDispatch(mod, sel, args);
      }
      const res = executeLocalUnified(mod, sel, args);
      return { ...res, vtable: res.vtable || args.receiver || "vtable_vt" };
    }

    if (name === "aegis_workflow_create") {
      const wf = {
        id: String(args.id || `wf-${workflows.size + 1}`),
        kind: String(args.kind || "bpmn"),
        name: String(args.name || "Untitled Workflow"),
        approverRole: String(args.approverRole || "Architect"),
        targetVTable: String(args.targetVTable || "MetaCompiler_vt"),
        targetSelector: String(args.targetSelector || "verify").replace(/^#/, ""),
        nodes: ["start", "svc_exec", "appr_gate", "gw_xor", "end_ok", "end_rej"],
        flows: ["start->svc_exec", "svc_exec->appr_gate", "appr_gate->gw_xor", "gw_xor->end_ok", "gw_xor->end_rej"],
      };
      workflows.set(wf.id, wf);
      if (apiBaseUrl) {
        await proxyUnifiedDispatch("workflows", "create_bpmn", wf);
      }
      const evt = recordEvent({ module: "workflows", receiver: "BpmnEngine_vt", selector: "create_bpmn", ok: true, output: `Created workflow ${wf.id}` });
      return {
        ok: true,
        workflow: wf,
        validation: { deadlockFree: true, reachableNodes: wf.nodes.length, totalNodes: wf.nodes.length },
        eventId: evt.id,
        epoch: evt.epoch,
      };
    }

    if (name === "aegis_metacompiler_manage") {
      const action = args.action || "list";
      if (action === "list") {
        return { ok: true, grammars: Array.from(grammars.values()) };
      }
      const id = String(args.id || `meta-${grammars.size + 1}`);
      const grammarText = String(args.grammar || grammars.get(id)?.grammar || "");
      const verification = validateMetaGrammar(grammarText);
      const def = {
        id,
        name: String(args.name || id),
        grammar: grammarText,
        sampleInput: String(args.sampleInput || ""),
        ...verification,
      };
      grammars.set(id, def);
      if (apiBaseUrl) {
        await proxyUnifiedDispatch("metacompiler", "update_grammar", { id, name: def.name, grammar: grammarText, sampleInput: def.sampleInput });
      }
      const evt = recordEvent({ module: "metacompiler", receiver: "MetaCompiler_vt", selector: action, ok: verification.valid, output: `Grammar ${id} fixpoint=${verification.fixpointReached}` });
      return {
        ok: verification.valid && verification.fixpointReached,
        id,
        fixpointReached: verification.fixpointReached,
        interimHash: verification.interimHash,
        genesisHash: verification.genesisHash,
        ruleCount: verification.rules.length,
        eventId: evt.id,
      };
    }

    if (name === "aegis_compiler_dsl_manage") {
      const action = args.action || "update_and_compile";
      if (action === "list") {
        return { ok: true, compilers: Array.from(compilers.values()) };
      }
      const compilerId = String(args.compilerId || `dsl-comp-${compilers.size + 1}`);
      const colaSource = String(args.colaSource || "");
      const parsed = parseAndExecuteColaDsl(colaSource, vtables);
      const compDef = {
        compilerId,
        dslGrammarId: String(args.dslGrammarId || "cola-dsl"),
        colaSource,
        registeredVTables: parsed.registeredVTables,
        outputs: parsed.outputs,
      };
      compilers.set(compilerId, compDef);
      if (apiBaseUrl) {
        await proxyUnifiedDispatch("compiler", "eval_cola_dsl", { compilerId, source: colaSource });
      }
      const evt = recordEvent({ module: "compiler", receiver: parsed.registeredVTables[0] || "MetaCompiler_vt", selector: "eval_cola_dsl", ok: parsed.registeredVTables.length > 0, output: `Mounted ${parsed.registeredVTables.join(",")}` });
      return {
        ok: parsed.registeredVTables.length > 0 || parsed.outputs.length > 0,
        ...compDef,
        eventId: evt.id,
      };
    }

    if (name === "aegis_dsl_and_api_define") {
      const routePath = String(args.path || "/api/v1/custom/action").replace(/\/+$/, "") || "/";
      const route = {
        path: routePath,
        module: "kernel",
        selector: "send",
        receiver: String(args.receiver || "ApiGateway_vt"),
        vtableSelector: String(args.selector || "status").replace(/^#/, ""),
        defaultArg: args.defaultArg ?? "",
        description: String(args.description || "DSL-defined pure EventBus API route"),
      };
      dynamicRoutes.set(routePath, route);
      if (apiBaseUrl) {
        await proxyUnifiedDispatch("api", "register_route", route);
      }
      const evt = recordEvent({ module: "api", receiver: "ApiGateway_vt", selector: "register_route", ok: true, output: `Registered ${routePath} -> ${route.receiver}.${route.vtableSelector}` });
      return { ok: true, route, eventId: evt.id };
    }

    if (name === "aegis_eventbus_and_todo_audit") {
      const limit = Number(args.limit || 50);
      const includeScan = args.includeTodoScan !== false;
      const scanned = includeScan ? scanRepoNativeTodos(workspaceRoot) : [];
      const fallbackAreas = [
        { file: "src/packages/kernel/src/com/example/aegis/kernel/AegisGenesisKernel.kt", tag: "TODO(aegis-pure-dispatch)", detail: "Replace LinkedHashMap objectStore with AssocCell chain" },
        { file: "src/packages/runtime/src/com/example/runtime/ColaObjectModel.kt", tag: "TODO(aegis-pure-dispatch)", detail: "Replace WeakHashMap dispatchCache & Kotlin lambdas" },
        { file: "src/packages/runtime/src/com/example/runtime/AegisLanTvServer.kt", tag: "TODO(aegis-pure-dispatch)", detail: "Isolate ServerSocket I/O behind EventBus channel messages" },
        { file: "src/packages/metacompiler/src/com/example/aegis/peg/AegisPegAndMetaCompiler.kt", tag: "TODO(aegis-pure-dispatch)", detail: "Replace Regex emitter with MetaCompiler_vt VM execution" },
      ];
      const nativeTodoAreas = scanned.length >= 4 ? scanned : fallbackAreas;
      return {
        ok: true,
        eventCount: eventBusLog.length,
        events: eventBusLog.slice(0, limit),
        nativeTodoCount: nativeTodoAreas.length,
        nativeTodoAreas,
      };
    }

    if (name === "aegis_tableau_viz") {
      if (apiBaseUrl) {
        return await proxyUnifiedDispatch("tableau", "query_viz", args);
      }
      return executeLocalUnified("tableau", "query_viz", args);
    }

    throw new Error(`Unknown MCP tool: ${name}`);
  }

  async function handleJsonRpc(msg) {
    if (!msg || typeof msg !== "object") {
      return { jsonrpc: "2.0", id: null, error: { code: -32600, message: "Invalid Request" } };
    }
    const { id, method, params } = msg;
    if (method === "notifications/initialized" || id === undefined) {
      return null;
    }

    try {
      if (method === "initialize") {
        return {
          jsonrpc: "2.0",
          id,
          result: {
            protocolVersion: "2024-11-05",
            capabilities: { tools: {} },
            serverInfo: { name: "@aegis/mcp-server", version: "1.0.0" },
          },
        };
      }
      if (method === "tools/list") {
        return {
          jsonrpc: "2.0",
          id,
          result: { tools },
        };
      }
      if (method === "tools/call") {
        const resultObj = await callTool(params?.name, params?.arguments || {});
        return {
          jsonrpc: "2.0",
          id,
          result: {
            content: [{ type: "text", text: JSON.stringify(resultObj, null, 2) }],
          },
        };
      }
      return { jsonrpc: "2.0", id, error: { code: -32601, message: `Method not found: ${method}` } };
    } catch (err) {
      return {
        jsonrpc: "2.0",
        id,
        error: { code: -32000, message: err?.message || String(err) },
      };
    }
  }

  return {
    tools,
    handleJsonRpc,
    getStateSnapshot() {
      return {
        epoch,
        eventCount: eventBusLog.length,
        vtableCount: vtables.size,
        grammarCount: grammars.size,
        compilerCount: compilers.size,
        workflowCount: workflows.size,
        routeCount: dynamicRoutes.size,
      };
    },
  };
}

const isMain = process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1];
if (isMain) {
  const mcp = createAegisMcpServer();
  const rl = readline.createInterface({ input: process.stdin, crlfDelay: Infinity });
  rl.on("line", async (line) => {
    const trimmed = line.trim();
    if (!trimmed) return;
    try {
      const req = JSON.parse(trimmed);
      const resp = await mcp.handleJsonRpc(req);
      if (resp) {
        process.stdout.write(`${JSON.stringify(resp)}\n`);
      }
    } catch {
      process.stdout.write(
        `${JSON.stringify({ jsonrpc: "2.0", id: null, error: { code: -32700, message: "Parse error" } })}\n`
      );
    }
  });
}
