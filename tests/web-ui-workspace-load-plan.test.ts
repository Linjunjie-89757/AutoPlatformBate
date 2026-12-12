import test from 'node:test'
import assert from 'node:assert/strict'

import { getWorkspaceDataLoadPlan } from '../src/widgets/web-ui-case-workspace/workspaceDataLoadPlan.ts'

test('case mode loads case data and run configuration options', () => {
  assert.deepEqual(getWorkspaceDataLoadPlan('cases'), [
    'cases',
    'caseStats',
    'environments',
    'variableSets',
  ])
})

test('template mode loads templates without unrelated workspace lists', () => {
  assert.deepEqual(getWorkspaceDataLoadPlan('templates'), ['templates'])
})

test('run mode loads only run records', () => {
  assert.deepEqual(getWorkspaceDataLoadPlan('runs'), ['runs'])
})

test('batch mode keeps CI environment and variable options with batch records', () => {
  assert.deepEqual(getWorkspaceDataLoadPlan('batches'), [
    'environments',
    'variableSets',
    'batches',
  ])
})
