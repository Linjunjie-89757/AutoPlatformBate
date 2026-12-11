import test from 'node:test'
import assert from 'node:assert/strict'

import {
  normalizeAiGeneratedProcessors,
  normalizeAiGeneratedRequestConfig,
} from '../src/widgets/api-interface-workspace/lib/apiAiCaseNormalization.ts'

const defaultRequestConfig = {
  method: 'GET',
  path: '',
  timeoutMs: 60000,
  connectTimeoutMs: 30000,
  followRedirects: true,
  queryParams: [],
  headers: [],
  cookies: [],
  body: {
    type: 'NONE',
    rawText: null,
    jsonText: null,
    xmlText: null,
    plainText: null,
    formItems: [],
    contentType: null,
    fileName: null,
    fileSize: null,
    binaryBase64: null,
  },
  authConfig: { authType: 'NONE', basicAuth: null, digestAuth: null },
  schemaFields: [],
}

test('AI processor normalization keeps enabled processors with meaningful configuration', () => {
  const processors = [
    { processorType: 'SCRIPT', script: 'return true' },
    { processorType: 'SQL', sql: 'select 1' },
    { type: 'TIME_WAITING', delayMs: 1000 },
    { enabled: false, script: 'disabled' },
    { enabled: true, name: '', script: '', sql: '', delayMs: 0 },
  ]

  assert.deepEqual(normalizeAiGeneratedProcessors(processors), processors.slice(0, 3))
  assert.equal(processors.length, 5)
})

test('AI processor normalization accepts the supported legacy type field', () => {
  assert.deepEqual(normalizeAiGeneratedProcessors([{ type: 'SCRIPT' }, { enabled: false, type: 'SCRIPT' }]), [{ type: 'SCRIPT' }])
  assert.deepEqual(normalizeAiGeneratedProcessors(null), [])
})

test('AI request normalization applies shared defaults and formats valid JSON without mutating input', () => {
  const input = { body: { type: 'RAW_JSON', jsonText: '{"ready":true}' } }
  const normalized = normalizeAiGeneratedRequestConfig(input, defaultRequestConfig)

  assert.equal(normalized.method, 'GET')
  assert.deepEqual(normalized.queryParams, [])
  assert.equal(normalized.body.jsonText, '{\n  "ready": true\n}')
  assert.equal(normalized.body.rawText, '{\n  "ready": true\n}')
  assert.equal(input.body.jsonText, '{"ready":true}')
})
