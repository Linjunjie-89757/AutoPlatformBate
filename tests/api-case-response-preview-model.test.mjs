import test from 'node:test'
import assert from 'node:assert/strict'

import {
  formatResponseSize,
  inferResponseBodyLanguage,
  isAssertionResultEmpty,
  pickPreferredRunStep,
  responseAssertionCondition,
  responseAssertionName,
  responseAssertionResultLabel,
  responseAssertionResultTone,
  responseAssertionSubject,
  toPrettyJson,
} from '../src/features/api-case-create-edit/responsePreviewModel.ts'

test('response preview picks the first step that has response content or a result', () => {
  const first = { stepOrder: 1 }
  const response = { stepOrder: 2, response: { body: 'ok' } }

  assert.equal(pickPreferredRunStep([]), null)
  assert.equal(pickPreferredRunStep([first, response]), response)
  assert.equal(pickPreferredRunStep([first]), first)
})

test('response body formatting preserves empty and invalid text while pretty-printing JSON', () => {
  assert.equal(toPrettyJson(null), '')
  assert.equal(toPrettyJson(''), '')
  assert.equal(toPrettyJson('not json'), 'not json')
  assert.equal(toPrettyJson('{"ok":true}'), '{\n  "ok": true\n}')
  assert.equal(toPrettyJson({ ok: true }), '{\n  "ok": true\n}')
})

test('response size uses UTF-8 byte length and formats larger units', () => {
  assert.equal(formatResponseSize(null), '0 B')
  assert.equal(formatResponseSize('测试'), '6 B')
  assert.equal(formatResponseSize('a'.repeat(1024)), '1.0 KB')
})

test('response body language follows content type and common body prefixes', () => {
  assert.equal(inferResponseBodyLanguage('application/json', ''), 'json')
  assert.equal(inferResponseBodyLanguage('text/plain', ' [1, 2]'), 'json')
  assert.equal(inferResponseBodyLanguage(null, '<root />'), 'xml')
  assert.equal(inferResponseBodyLanguage('text/plain', 'plain text'), 'text')
})

test('assertion preview maps fields and result states', () => {
  const passed = { type: 'RESPONSE_CODE', name: '状态码', subject: '200', condition: 'EQUALS', success: true }
  const failed = { type: 'RESPONSE_BODY', success: false }
  const notRun = { type: 'RESPONSE_TIME', success: undefined }

  assert.equal(responseAssertionName(passed), '状态码')
  assert.equal(responseAssertionSubject(passed), '200')
  assert.equal(responseAssertionCondition(passed), 'EQUALS')
  assert.equal(responseAssertionResultLabel(passed), '通过')
  assert.equal(responseAssertionResultTone(passed), 'passed')
  assert.equal(responseAssertionResultLabel(failed), '失败')
  assert.equal(responseAssertionResultTone(failed), 'failed')
  assert.equal(responseAssertionResultLabel(notRun), '未执行')
  assert.equal(responseAssertionResultTone(notRun), 'no-assertion')
})

test('assertion preview excludes rows without displayable data and retains populated rows', () => {
  assert.equal(isAssertionResultEmpty({ type: '', success: false }), true)
  assert.equal(isAssertionResultEmpty({ type: 'SCRIPT', success: false }), false)
  assert.equal(isAssertionResultEmpty({ type: '', message: '执行失败', success: false }), false)
})
