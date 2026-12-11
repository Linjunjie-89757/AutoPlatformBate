import test from 'node:test'
import assert from 'node:assert/strict'

import {
  appendScenarioTestDatasetColumn,
  appendScenarioTestDatasetRow,
  buildScenarioTestDatasetPayload,
  getVisibleScenarioTestDatasetRows,
  hasInvalidScenarioTestDatasetRows,
  mapScenarioTestDataset,
  removeScenarioTestDatasetColumn,
  removeScenarioTestDatasetRow,
  toggleScenarioTestDatasetRow,
} from '../src/widgets/api-scenario-workspace/lib/apiScenarioTestDataset.ts'

function dataset() {
  return {
    id: 'local-1',
    name: '注册数据',
    enabled: true,
    columns: ['用例描述', 'email'],
    columnDefinitions: [
      { name: '用例描述', key: 'caseDesc', type: 'STRING', required: true },
      { name: 'email', key: 'email', type: 'STRING', required: false },
    ],
    rows: [
      ['', 'a@example.com'],
      ['创建用户', 'b@example.com'],
    ],
    rowEnabled: [true, true],
  }
}

test('dataset mapping preserves columns, values, and required metadata', () => {
  const mapped = mapScenarioTestDataset({
    id: 7,
    scenarioId: 2,
    datasetName: '注册数据',
    enabled: true,
    sourceType: 'MANUAL',
    sourceFileId: null,
    caseDescColumn: '用例描述',
    rowCount: 1,
    columns: [
      { name: '用例描述', required: true },
      { name: 'email', required: false },
    ],
    rows: [{ rowIndex: 1, values: { 用例描述: '创建用户', email: 'a@example.com' } }],
    createdAt: null,
    updatedAt: null,
  })
  assert.deepEqual(mapped.columns, ['用例描述', 'email'])
  assert.deepEqual(mapped.rows, [['创建用户', 'a@example.com']])
  assert.equal(mapped.columnDefinitions?.[0].required, true)
})

test('dataset validation and filtering operate on the displayed row model', () => {
  const value = dataset()
  assert.equal(hasInvalidScenarioTestDatasetRows(value), true)
  assert.deepEqual(getVisibleScenarioTestDatasetRows(value, 'b@example'), [
    { values: ['创建用户', 'b@example.com'], index: 1, enabled: true },
  ])
})

test('dataset row and column mutations keep parallel arrays aligned', () => {
  const value = dataset()
  appendScenarioTestDatasetColumn(value, { name: '年龄', key: 'age', type: 'NUMBER', required: false })
  assert.deepEqual(value.rows, [
    ['', 'a@example.com', ''],
    ['创建用户', 'b@example.com', ''],
  ])
  appendScenarioTestDatasetRow(value)
  assert.equal(value.rows.length, 3)
  toggleScenarioTestDatasetRow(value, 2)
  assert.equal(value.rowEnabled[2], false)
  assert.equal(removeScenarioTestDatasetRow(value, 2), true)
  assert.equal(removeScenarioTestDatasetColumn(value, 2), true)
  assert.deepEqual(value.columns, ['用例描述', 'email'])
})

test('dataset payload uses normalized columns and preserves row indexes', () => {
  const payload = buildScenarioTestDatasetPayload(dataset())
  assert.deepEqual(payload.columns, [
    { name: '用例描述', required: true },
    { name: 'email', required: false },
  ])
  assert.deepEqual(payload.rows[1], {
    rowIndex: 2,
    values: { 用例描述: '创建用户', email: 'b@example.com' },
  })
})
