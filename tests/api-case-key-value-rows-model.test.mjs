import test from 'node:test'
import assert from 'node:assert/strict'

import {
  addRow,
  bodyFormParamDefaults,
  buildParamBaseline,
  createRowWithDefaults,
  handleKeyValueRowInput,
  isKeyValueRowEmpty,
  paramSource,
  removeRow,
  resetRowToBaseline,
  syncRows,
  tableSelectionState,
  toggleTableSelection,
} from '../src/features/api-case-create-edit/keyValueRowsModel.ts'

test('row helpers retain one editable trailing row and remove redundant empty rows', () => {
  const rows = [
    { key: '', value: '', description: '' },
    { key: 'token', value: 'abc', description: '' },
    { key: '', value: '', description: '' },
  ]

  syncRows(rows, bodyFormParamDefaults())

  assert.equal(rows.length, 2)
  assert.equal(rows[0].key, 'token')
  assert.equal(isKeyValueRowEmpty(rows[1]), true)
  assert.equal(rows[1].encode, false)
})

test('editing the last row appends exactly one empty row', () => {
  const rows = [createRowWithDefaults({ key: 'name', value: 'Ada' })]

  handleKeyValueRowInput(rows)
  handleKeyValueRowInput(rows)

  assert.equal(rows.length, 2)
  assert.equal(isKeyValueRowEmpty(rows[1]), true)
})

test('removing the last row leaves an editable empty row', () => {
  const rows = [createRowWithDefaults({ key: 'name', value: 'Ada' })]

  removeRow(rows, 0)

  assert.equal(rows.length, 1)
  assert.equal(isKeyValueRowEmpty(rows[0]), true)
})

test('baseline status distinguishes inherited, overridden, new, and disabled rows', () => {
  const baseline = buildParamBaseline([{ key: 'token', value: 'old', description: 'secret' }])

  assert.equal(paramSource({ key: ' token ', value: 'old', description: 'secret' }, baseline), '继承')
  assert.equal(paramSource({ key: 'token', value: 'new', description: 'secret' }, baseline), '已覆盖')
  assert.equal(paramSource({ key: 'custom', value: 'x' }, baseline), '新增')
  assert.equal(paramSource({ key: 'token', enabled: false }, baseline), '停用')
})

test('resetting a row restores its baseline values and enables it', () => {
  const baseline = buildParamBaseline([{ key: 'token', value: 'old', description: 'secret' }])
  const row = { key: 'token', value: 'changed', description: '', enabled: false }

  resetRowToBaseline(row, baseline)

  assert.deepEqual(row, { key: 'token', value: 'old', description: 'secret', enabled: true })
})

test('table selection reports checked and indeterminate states and toggles every row', () => {
  const rows = [
    { key: 'a', enabled: true },
    { key: 'b', enabled: false },
  ]

  assert.deepEqual(tableSelectionState(rows), { checked: false, indeterminate: true })
  toggleTableSelection(rows, false)
  assert.deepEqual(tableSelectionState(rows), { checked: false, indeterminate: false })
  toggleTableSelection(rows, true)
  assert.deepEqual(tableSelectionState(rows), { checked: true, indeterminate: false })
})

test('adding rows uses the supplied defaults', () => {
  const rows = []

  addRow(rows, bodyFormParamDefaults())

  assert.equal(rows.length, 1)
  assert.equal(rows[0].paramType, 'string')
  assert.equal(rows[0].encode, false)
})
