import test from 'node:test';
import assert from 'node:assert/strict';
import { evaluateRipple } from './ripple-audit-check.mjs';

test('blocks upstream kernel change when downstream tests and docs are missing', () => {
  const report = evaluateRipple(['src/packages/kernel/src/com/example/aegis/kernel/AegisEpistemicFederationEngine.kt']);
  assert.equal(report.blocked, true);
  assert.equal(report.findings.length, 1);
  assert.deepEqual(report.findings[0].missingDownstream, ['tests', 'docs']);
});

test('passes when upstream kernel change includes both downstream test and doc reconciliation', () => {
  const report = evaluateRipple([
    'src/packages/kernel/src/com/example/aegis/kernel/AegisEpistemicFederationEngine.kt',
    'src/packages/runtime/test/com/example/AegisP9ToP11Test.kt',
    'docs/roadmap.md',
  ]);
  assert.equal(report.blocked, false);
  assert.equal(report.findings[0].status, 'RECONCILED');
});

test('honors explicit [ripple-reconciled] audit override in PR description', () => {
  const report = evaluateRipple(
    ['src/packages/boot/src/com/example/aegis/boot/AegisHardwareAttestation.kt'],
    'Refactor internal helper [ripple-reconciled]',
  );
  assert.equal(report.blocked, false);
  assert.equal(report.findings[0].status, 'OVERRIDE_ACCEPTED');
});
