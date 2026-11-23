#!/usr/bin/env node
/**
 * P11 CI-Enforced Ripple Audit Gate (Zero-Dependency Node.js).
 * Detects upstream architectural/ontology/kernel changes and verifies that downstream
 * living docs and sealed BDD / unit tests were reconciled before allowing PR merge.
 *
 * Usage:
 *   node scripts/ripple-audit-check.mjs --files "src/packages/kernel/...,docs/roadmap.md"
 *   node scripts/ripple-audit-check.mjs --base origin/main --head HEAD
 */
import { execSync } from 'node:child_process';

const UPSTREAM_RULES = [
  {
    id: 'RIP-KERNEL',
    label: 'Kernel / Epoch 0 / Epistemic Logic',
    match: (f) => f.startsWith('src/packages/kernel/') || f.startsWith('src/packages/metacompiler/'),
    requiredDownstream: [
      { kind: 'tests', match: (f) => f.includes('/test/') || f.endsWith('Test.kt') },
      { kind: 'docs', match: (f) => f.startsWith('docs/') || f.includes('Governance') || f.includes('Catalog') },
    ],
  },
  {
    id: 'RIP-BOOT',
    label: 'Boot / Crypto / Hardware Attestation / System Manifest',
    match: (f) => f.startsWith('src/packages/boot/') || f.startsWith('infra/uki-pipeline/'),
    requiredDownstream: [
      { kind: 'tests', match: (f) => f.includes('/test/') || f.endsWith('Test.kt') },
    ],
  },
  {
    id: 'RIP-GOVERNANCE',
    label: 'Governance / ADRs / Open Interop / Workflows',
    match: (f) => f.startsWith('src/packages/governance/') || f.startsWith('src/packages/workflows/'),
    requiredDownstream: [
      { kind: 'tests', match: (f) => f.includes('/test/') || f.endsWith('Test.kt') },
    ],
  },
];

function parseArgs(argv) {
  const args = { files: null, base: null, head: 'HEAD', prBody: process.env.PR_BODY || '' };
  for (let i = 2; i < argv.length; i++) {
    if (argv[i] === '--files' && argv[i + 1]) {
      args.files = argv[++i].split(',').map((s) => s.trim()).filter(Boolean);
    } else if (argv[i] === '--base' && argv[i + 1]) {
      args.base = argv[++i];
    } else if (argv[i] === '--head' && argv[i + 1]) {
      args.head = argv[++i];
    } else if (argv[i] === '--pr-body' && argv[i + 1]) {
      args.prBody = argv[++i];
    }
  }
  return args;
}

function getChangedFiles(args) {
  if (args.files) return args.files;
  try {
    const range = args.base ? `${args.base}...${args.head}` : 'HEAD~1...HEAD';
    const out = execSync(`git diff --name-only ${range}`, { encoding: 'utf8' });
    return out.split(/\r?\n/).map((s) => s.trim()).filter(Boolean);
  } catch {
    return [];
  }
}

export function evaluateRipple(changedFiles, prBody = '') {
  const reconciledTag = /\[ripple-reconciled\]/i.test(prBody);
  const findings = [];

  for (const rule of UPSTREAM_RULES) {
    const triggeredBy = changedFiles.filter(rule.match);
    if (triggeredBy.length === 0) continue;

    const missing = [];
    for (const req of rule.requiredDownstream) {
      if (!changedFiles.some(req.match)) {
        missing.push(req.kind);
      }
    }
    findings.push({
      ruleId: rule.id,
      label: rule.label,
      triggeredCount: triggeredBy.length,
      triggeredSample: triggeredBy.slice(0, 3),
      missingDownstream: missing,
      status: missing.length === 0 ? 'RECONCILED' : reconciledTag ? 'OVERRIDE_ACCEPTED' : 'BLOCKED',
    });
  }

  const blocked = findings.some((f) => f.status === 'BLOCKED');
  return { changedCount: changedFiles.length, reconciledTag, blocked, findings };
}

const isMain = process.argv[1] && process.argv[1].endsWith('ripple-audit-check.mjs');
if (isMain) {
  const args = parseArgs(process.argv);
  const files = getChangedFiles(args);
  const report = evaluateRipple(files, args.prBody);

  console.log('=== Aegis P11 Ripple Audit CI Report ===');
  console.log(`Changed files inspected: ${report.changedCount}`);
  if (report.findings.length === 0) {
    console.log('Status: PASS (no upstream kernel/boot/governance ripple triggered).');
    process.exit(0);
  }
  for (const f of report.findings) {
    console.log(
      `- [${f.status}] ${f.ruleId} (${f.label}): ${f.triggeredCount} file(s) changed` +
        (f.missingDownstream.length ? ` | missing downstream: ${f.missingDownstream.join(', ')}` : ' | downstream reconciled')
    );
  }
  if (report.blocked) {
    console.error('\nRIPPLE GATE BLOCKED: Update corresponding downstream tests/docs or include [ripple-reconciled] with rationale in the PR description.');
    process.exit(1);
  }
  console.log('\nRIPPLE GATE PASSED.');
}
