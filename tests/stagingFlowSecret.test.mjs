import assert from 'node:assert/strict';
import { readFileSync, readdirSync } from 'node:fs';
import test from 'node:test';
import { runInNewContext } from 'node:vm';

const dir = new URL('../.github/workflows/', import.meta.url);
const workflows = readdirSync(dir).filter(name => /\.ya?ml$/.test(name))
  .map(name => [name, readFileSync(new URL(name, dir), 'utf8')])
  .filter(([, text]) => text.includes('secrets.E2E_STAGING_CONFIG_JSON'));

test('six staging consumers and no flow token in the template', () => {
  assert.equal(workflows.length, 6);
  const template = JSON.parse(readFileSync(new URL('../.github/e2e-staging-config.example.json', import.meta.url)));
  assert.ok(!Object.hasOwn(template, 'E2E_FLOW_AUTH_TOKEN'));
});

for (const [name, text] of workflows) test(name + ' uses only the separate masked secret', () => {
  const step = text.split(/^      - name:/m).find(part => part.includes('const raw = process.env.E2E_STAGING_CONFIG_JSON'));
  assert.match(step, /env:\n +E2E_FLOW_AUTH_TOKEN: \$\{\{ secrets\.E2E_FLOW_AUTH_TOKEN \}\}/);
  assert.doesNotMatch(text, /config\.E2E_FLOW_AUTH_TOKEN|['"]E2E_FLOW_AUTH_TOKEN['"],['"]E2E_BUYER_IDENTITY/);
  const exporting = step.includes('fs.appendFileSync');
  // Stop direct consumers at masking. Exporters write only to an in-memory sink.
  const end = exporting ? 'fs.appendFileSync' : step.includes('mask(flowToken);') ? 'mask(flowToken);' : "console.log('::add-mask::";
  const start = step.indexOf('const stagingToken');
  assert.ok(start > 0 && step.indexOf(end) > start);
  const code = step.slice(start, step.indexOf('\n', step.indexOf(end))).replace("const fs = await import('node:fs');", '');
  assert.doesNotMatch(code, /fetch\(/);
  const token = 'synthetic-only-0123456789abcdef-0123456789';
  const config = {
    E2E_ENVIRONMENT: 'staging', E2E_FLOW_BUYER_EMAIL: 'test@example.invalid',
    E2E_FLOW_BUYER_PHONE: '0000000000', E2E_FLOW_SELLER_ID: 'E2E-FIXTURE-SELLER-TEST',
    E2E_FLOW_DELIVERY_AGENT_ID: 'E2E-FIXTURE-RIDER-TEST', E2E_FLOW_PROFESSIONAL_ID: 'E2E-FIXTURE-HELP-TEST',
    E2E_OTP_CAPTURE_TOKEN: 'x'.repeat(40),
    E2E_TRANSACTIONAL_FLOWS_ENABLED: true, E2E_OTP_EMAIL_SUPPRESSION_CONFIRMED: true,
    ...Object.fromEntries(['BUYER','SELLER','DELIVERY','PROVIDER','ADMIN'].map(role =>
      ['E2E_' + role + '_IDENTITY', 'test@example.invalid'])),
  };
  const originalIdentity = 'test@example.invalid';
  const fixtureKeys = ['E2E_FLOW_BUYER_PHONE', 'E2E_FLOW_SELLER_ID',
    'E2E_FLOW_DELIVERY_AGENT_ID', 'E2E_FLOW_PROFESSIONAL_ID'];
  const fixtureConfig = Object.fromEntries(fixtureKeys.map(key => [key, config[key]]));
  function run(value, extra = {}, identity = originalIdentity, event = 'pull_request', fixtures = fixtureConfig) {
    const events = [];
    const env = { E2E_STAGING_CONFIG_JSON: JSON.stringify({...config, ...extra}),
      E2E_FLOW_AUTH_TOKEN: value, E2E_STAGING_TEST_IDENTITY: identity,
      E2E_STAGING_FIXTURE_JSON: typeof fixtures === 'string' ? fixtures : JSON.stringify(fixtures),
      GITHUB_EVENT_NAME: event, RUN_TRANSACTIONAL_FLOWS: 'true',
      E2E_API_BASE_URL: 'https://kuraliupdates-bazaar.onrender.com/api/v1', EXPECTED_STAGING_COMMIT: 'a'.repeat(40) };
    runInNewContext(code + '\nrecordFixture(config);', {URL, process:{env, exit(){throw Error('exit');}},
      console:{log:line=>events.push(line),error(){throw Error('error');}},
      recordFixture:fixture=>events.push({fixture}),
      fs:{appendFileSync:(_,body)=>events.push(body)}}, {timeout:1000});
    return events;
  }
  assert.match(step, /E2E_STAGING_TEST_IDENTITY: \$\{\{ secrets\.E2E_STAGING_TEST_IDENTITY \}\}/);
  const old = {E2E_FLOW_AUTH_TOKEN: token + '-retired'};
  assert.match(step, /E2E_STAGING_FIXTURE_JSON: \$\{\{ secrets\.E2E_STAGING_FIXTURE_JSON \}\}/);
  for (const malformed of ['', '{', {}, {...fixtureConfig, E2E_TRANSACTIONAL_FLOWS_ENABLED:true},
      {...fixtureConfig, E2E_FLOW_BUYER_PHONE:'9876543210'},
      {...fixtureConfig, E2E_FLOW_SELLER_ID:'real-seller'},
      {...fixtureConfig, E2E_FLOW_DELIVERY_AGENT_ID:'E2E-FIXTURE-RIDER-TEST\nBAD'}]) {
    assert.throws(() => run(token, old, originalIdentity, 'workflow_dispatch', malformed),
      /Missing or invalid E2E_STAGING_FIXTURE_JSON|Invalid isolated staging fixture|Invalid synthetic staging/);
  }

  for (const badIdentity of ['', 'not-an-email', 'one@example.invalid\ntwo@example.invalid']) {
    assert.throws(() => run(token, old, badIdentity), /Missing or invalid separate E2E_STAGING_TEST_IDENTITY/);
  }
  const replacement = 'replacement@example.invalid';
  const mutationsOnly = ['oracle-staging-portal-handoff-concurrency.yml',
    'oracle-staging-transaction-recovery.yml', 'phase1-staging-transactional-e2e.yml'].includes(name);
  if (mutationsOnly) {
    assert.throws(() => run(token, old, replacement, 'workflow_dispatch'), /not explicitly enabled|not explicitly confirmed|not explicitly authorized|not enabled|owner-approved secret/i);
  } else {
    const events = run(token, old, replacement, 'workflow_dispatch');
    const fixture = events.at(-1).fixture;
    for (const key of ['E2E_BUYER_IDENTITY', 'E2E_SELLER_IDENTITY', 'E2E_DELIVERY_IDENTITY',
      'E2E_PROVIDER_IDENTITY', 'E2E_ADMIN_IDENTITY', 'E2E_FLOW_BUYER_EMAIL']) assert.equal(fixture[key], replacement);
    assert.equal(fixture.E2E_TRANSACTIONAL_FLOWS_ENABLED, false);
    assert.equal(fixture.E2E_OTP_EMAIL_SUPPRESSION_CONFIRMED, false);
    if (exporting) {
      const lines = events.at(-2).split('\n');
      assert.ok(lines.includes('E2E_TRANSACTIONAL_FLOWS_ENABLED=false'));
      assert.ok(lines.includes('E2E_OTP_EMAIL_SUPPRESSION_CONFIRMED=false'));
    }
  }
  const replacementFixture = {...fixtureConfig, E2E_FLOW_SELLER_ID:'E2E-FIXTURE-SELLER-NEW'};
  if (mutationsOnly) {
    assert.throws(() => run(token, old, originalIdentity, 'workflow_dispatch', replacementFixture),
      /not explicitly enabled|not explicitly confirmed|not explicitly authorized|not enabled|owner-approved secret/i);
  } else {
    const events = run(token, old, originalIdentity, 'workflow_dispatch', replacementFixture);
    const fixture = events.at(-1).fixture;
    assert.equal(fixture.E2E_FLOW_SELLER_ID, replacementFixture.E2E_FLOW_SELLER_ID);
    assert.equal(fixture.E2E_TRANSACTIONAL_FLOWS_ENABLED, false);
    assert.equal(fixture.E2E_OTP_EMAIL_SUPPRESSION_CONFIRMED, false);
    if (exporting) {
      const lines = events.at(-2).split('\n');
      assert.ok(lines.includes('E2E_TRANSACTIONAL_FLOWS_ENABLED=false'));
      assert.ok(lines.includes('E2E_OTP_EMAIL_SUPPRESSION_CONFIRMED=false'));
    }
  }
  for (const bad of [undefined, '', 'short', 'a'.repeat(64), token+'\n', 'REPLACE_WITH_RANDOM_64_HEX_CHARACTER_SHARED_FLOW_SECRET']) {
    assert.throws(()=>run(bad, old), /Missing or weak separate/);
  }
  for (const extra of [{},old]) {
    const events = run(token, extra);
    assert.ok(events.includes('::add-mask::'+token));
    assert.ok(!events.slice(0,-1).join('').includes('-retired'));
    if (exporting) {
      const lines = events.at(-2).split('\n');
      assert.deepEqual(lines.filter(line=>line.startsWith('E2E_FLOW_AUTH_TOKEN=')), ['E2E_FLOW_AUTH_TOKEN='+token]);
      if (name==='e2e-login.yml') {
        assert.ok(lines.includes('E2E_TRANSACTIONAL_FLOWS_ENABLED=false'));
        assert.ok(lines.includes('E2E_OTP_EMAIL_SUPPRESSION_CONFIRMED=false'));
      }
      assert.throws(()=>run(token,{E2E_FLOW_BUYER_PHONE:'0\nE2E_FLOW_AUTH_TOKEN=invalid'}));
    } else assert.match(step, /'X-E2E-Flow-Token': (sharedToken|flowToken)/);
  }
});

test('preflight distinguishes the flow gate from fixture identity checks without a session', async () => {
  const source = workflows.find(([name]) => name === 'staging-role-fixture-preflight.yml')[1];
  const start = source.indexOf('async function verifyFlowGate()');
  const end = source.indexOf("const runId = 'E2E-PREFLIGHT-'", start);
  assert.ok(start > 0 && end > start);
  assert.ok(source.indexOf('await verifyFlowGate();') < source.indexOf('sessionRequestsStarted += 1;'));
  const code = source.slice(start, end) + '\nverifyFlowGate()';
  const token = 'synthetic-only-0123456789abcdef-0123456789';
  const base = 'https://kuraliupdates-bazaar.onrender.com/api/v1';
  async function probe(status, message) {
    const requests = [];
    const promise = runInNewContext(code, {
      apiBase: base, sharedToken: token, AbortSignal, console: { log() {} },
      fetch: async (url, options) => {
        requests.push({ url, options });
        return { status, json: async () => ({ message }) };
      },
    });
    try { await promise; } finally {
      assert.equal(requests.length, 1);
      assert.equal(requests[0].url, base + '/e2e/auth/token');
      assert.equal(requests[0].options.body, '{}');
      assert.equal(requests[0].options.headers['X-E2E-Flow-Token'], token);
      assert.ok(!Object.hasOwn(requests[0].options.headers, 'X-E2E-Run-Id'));
    }
  }
  await probe(400, 'A test identity and role are required');
  await assert.rejects(probe(404, 'Not found'), /before identity validation/);
  await assert.rejects(probe(400, 'Wrong contract'), /Unexpected staging flow-auth/);
  await assert.rejects(probe(200, 'Wrong contract'), /Unexpected staging flow-auth/);
});
