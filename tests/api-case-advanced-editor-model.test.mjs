import test from 'node:test'
import assert from 'node:assert/strict'

import {
  createAdvancedAssertion,
  createAdvancedProcessor,
  normalizeAdvancedEditorRow,
  normalizeFastMode,
  normalizeFastResponseFormat,
} from '../src/features/api-case-create-edit/advancedEditorModel.ts'

function createIdFactory() {
  let sequence = 0
  return (prefix) => `${prefix}-${++sequence}`
}

test('processor defaults preserve interface and scenario-specific behavior', () => {
  const createId = createIdFactory()
  const interfaceScript = createAdvancedProcessor('SCRIPT', { stage: 'pre', scenarioRequest: false, createId })
  const scenarioScript = createAdvancedProcessor('SCRIPT', { stage: 'pre', scenarioRequest: true, createId })
  const interfaceWait = createAdvancedProcessor('TIME_WAITING', { stage: 'post', scenarioRequest: false, createId })
  const scenarioWait = createAdvancedProcessor('TIME_WAITING', { stage: 'post', scenarioRequest: true, createId })

  assert.match(interfaceScript.script || '', /pm\.variables\.set/)
  assert.equal(scenarioScript.script, '')
  assert.equal(interfaceWait.delayMs, 500)
  assert.equal(scenarioWait.delayMs, 1000)
  assert.match(interfaceWait.id || '', /^post-time_waiting-/)
  assert.equal(scenarioWait.name, '等待处理器')
})

test('processor normalization migrates SQL aliases and preserves explicit values', () => {
  const row = {
    processorType: 'SQL',
    enabled: false,
    sql: 'select 1',
    fullResultVariable: 'query_rows',
    queryTimeout: 0,
    extractParams: [],
  }

  normalizeAdvancedEditorRow(row, 'processor', createIdFactory())

  assert.equal(row.enabled, false)
  assert.equal(row.script, 'select 1')
  assert.equal(row.resultVariable, 'query_rows')
  assert.equal(row.queryTimeout, 0)
  assert.deepEqual(row.extractParams, [{ key: '', value: '', enabled: true }])
  assert.ok(row.id)
})

test('assertion factories keep scenario and interface defaults distinct', () => {
  const createId = createIdFactory()
  const interfaceAssertion = createAdvancedAssertion('RESPONSE_HEADER', 0, { scenarioRequest: false, createId })
  const scenarioAssertion = createAdvancedAssertion('RESPONSE_HEADER', 0, { scenarioRequest: true, createId })
  const interfaceScript = createAdvancedAssertion('SCRIPT', 1, { scenarioRequest: false, createId })
  const scenarioScript = createAdvancedAssertion('SCRIPT', 1, { scenarioRequest: true, createId })

  assert.equal(interfaceAssertion.assertions?.[0].condition, 'CONTAINS')
  assert.equal(interfaceAssertion.assertions?.[0].expectedValue, 'application/json')
  assert.equal(scenarioAssertion.assertions?.[0].condition, 'EQUALS')
  assert.equal(scenarioAssertion.assertions?.[0].expectedValue, '')
  assert.match(interfaceScript.script || '', /pm\.expect/)
  assert.equal(scenarioScript.script, '')
  assert.equal(scenarioAssertion.name, '响应头断言')
})

test('assertion normalization migrates legacy header and body shapes', () => {
  const header = {
    type: 'HEADER_CONTAINS',
    subject: 'Content-Type',
    expectedValue: 'application/json',
  }
  const body = {
    type: 'BODY_JSONPATH_CONTAINS',
    expression: '$.data.ready',
    expectedValue: 'true',
  }

  normalizeAdvancedEditorRow(header, 'assertion', createIdFactory())
  normalizeAdvancedEditorRow(body, 'assertion', createIdFactory())

  assert.equal(header.assertionType, 'RESPONSE_HEADER')
  assert.equal(header.assertions?.[0].header, 'Content-Type')
  assert.equal(header.assertions?.[0].condition, 'CONTAINS')
  assert.equal(body.assertionType, 'RESPONSE_BODY')
  assert.equal(body.jsonPathAssertion?.assertions?.[0].expression, '$.data.ready')
  assert.equal(body.jsonPathAssertion?.assertions?.[0].condition, 'CONTAINS')
  assert.equal(body.jsonPathAssertion?.assertions?.[0].expectedValue, 'true')
})

test('fast extraction normalizers keep their supported fallback behavior', () => {
  assert.equal(normalizeFastMode('X_PATH'), 'X_PATH')
  assert.equal(normalizeFastMode('unsupported'), 'JSON_PATH')
  assert.equal(normalizeFastResponseFormat('XML'), 'XML')
  assert.equal(normalizeFastResponseFormat('unsupported'), 'JSON')
})
