import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const service = fs.readFileSync(new URL('../backend-java-spring/src/main/java/com/kuraliupdates/bazaar/service/SellerReturnService.java', import.meta.url), 'utf8');

function methodBody(signature) {
  const start = service.indexOf(signature);
  assert.notEqual(start, -1, `missing method: ${signature}`);
  const next = service.indexOf('\n    @Transactional', start + signature.length);
  return service.slice(start, next === -1 ? service.length : next);
}

test('return claim locks the rider before the return case', () => {
  const body = methodBody('public Map<String,Object> claim(String returnId,UserEntity user)');
  assert.ok(body.indexOf('lockAgentForReturnMutation(agent)') < body.indexOf('locked(returnId,null)'));
});

test('return pickup and handover lock the rider before the return case', () => {
  for (const signature of [
    'public Map<String,Object> pickup(String returnId,String reference,UserEntity user)',
    'public Map<String,Object> handover(String returnId,String reference,UserEntity user)',
  ]) {
    const body = methodBody(signature);
    assert.ok(body.indexOf('lockAgentForReturnMutation(a)') < body.indexOf('locked(returnId,null)'));
  }
});

test('seller returns stay outside forward-delivery route membership', () => {
  assert.match(service, /SELLER_RETURN_CASES/);
  assert.match(service, /SELLER_RETURN_EVENTS/);
  assert.doesNotMatch(service, /DELIVERY_ROUTE_ORDERS|DELIVERY_ROUTE_STOPS|DELIVERY_ROUTES/);
});
