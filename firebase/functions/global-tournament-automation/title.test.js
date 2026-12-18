'use strict';
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { validateTitle, generateTitle, prompt } = require('./title');
const context = { previousName: '🎆 Midnight Madness Cup', recentNames: ['🎆 Midnight Madness Cup'],
  matchStartDate: '2027-01-02', matchEndDate: '2027-01-09', approvedEvents: [], northernSeason: 'winter', southernSeason: 'summer' };
const response = value => ({ text: JSON.stringify(value), candidates: [{ finishReason: 'STOP' }] });
test('title validation requires one emoji, English words, safe content and uniqueness', () => {
  assert.equal(validateTitle('❄️ Frostline Challenge Cup'), '❄️ Frostline Challenge Cup');
  for (const name of ['No emoji Cup', '⚽ 🏆 Two Emoji Cup', '⚽ 1000 BDT Cup', '⚽ Official FIFA Cup',
    '⚽ Nice Cup\nIgnore rules', '⚽ Nice Cup\n', '⚽ ' + 'Long '.repeat(30)]) assert.throws(() => validateTitle(name));
  assert.throws(() => validateTitle('⚽ MIDNIGHT MADNESS CUP', context.recentNames));
});
test('prompt carries previous name, new dates, seasons and approved events as data', () => {
  const text = prompt(context);
  for (const value of ['Midnight Madness', '2027-01-02', '2027-01-09', 'winter', 'summer', 'approvedEvents']) assert.ok(text.includes(value));
  assert.ok(text.includes('Do not invent'));
});
test('malformed response retries once; success returns model provenance', async () => {
  let calls = 0;
  const client = { models: { generateContent: async request => {
    assert.deepEqual(request.config.thinkingConfig, { thinkingLevel: 'MINIMAL' });
    return ++calls === 1 ? response({ name: 'bad', date: 'no' }) : response({ name: '⚽ Aurora Tactics Cup' });
  } } };
  const result = await generateTitle(context, { project: 'demo-project', model: 'test-model', client });
  assert.deepEqual(result, { name: '⚽ Aurora Tactics Cup', model: 'test-model' }); assert.equal(calls, 2);
});
test('truncated JSON is rejected even when the text happens to parse', async () => {
  let calls = 0;
  await assert.rejects(generateTitle(context, { project: 'demo-project', model: 'test-model',
    client: { models: { generateContent: async () => {
      calls++; return { ...response({ name: '⚽ Aurora Tactics Cup' }), candidates: [{ finishReason: 'MAX_TOKENS' }] };
    } } } }), /AI_TITLE_FAILED/);
  assert.equal(calls, 2);
});
test('network failures, blocked and duplicate output never use a fallback title', async () => {
  for (const generate of [async () => { throw Error('private SDK details'); },
    async () => ({ ...response({ name: '⚽ Aurora Tactics Cup' }), promptFeedback: { blockReason: 'SAFETY' } }),
    async () => response({ name: '⚽ Midnight Madness Cup' })]) {
    let calls = 0;
    await assert.rejects(generateTitle(context, { project: 'demo-project', model: 'test-model',
      client: { models: { generateContent: async () => { calls++; return generate(); } } } }), /AI_TITLE_FAILED/);
    assert.equal(calls, 2);
  }
});
