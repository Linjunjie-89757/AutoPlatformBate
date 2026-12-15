import test from 'node:test'
import assert from 'node:assert/strict'

import {
  resolveSavedDefinitionEditorState,
  shouldRefreshSavedDefinitionDirectory,
} from '../src/widgets/api-interface-workspace/lib/apiRequestSaveState.ts'

function cloneDetail(detail) {
  return JSON.parse(JSON.stringify(detail))
}

test('save response preserves edits made while the request was in flight', () => {
  const submittedDetail = {
    id: 0,
    name: 'Draft request',
    requestConfig: { path: '/before' },
  }
  const currentDetail = {
    ...submittedDetail,
    requestConfig: { path: '/after' },
  }
  const savedDetail = {
    id: 42,
    name: 'Draft request',
    requestConfig: { path: '/before' },
    updatedAt: '2026-12-15T00:00:00Z',
  }

  const result = resolveSavedDefinitionEditorState(currentDetail, submittedDetail, savedDetail, cloneDetail)

  assert.equal(result.dirty, true)
  assert.equal(result.detail.id, 42)
  assert.equal(result.detail.requestConfig.path, '/after')
  assert.equal(result.detail.updatedAt, undefined)
})

test('unchanged editor adopts the canonical detail returned by the save', () => {
  const submittedDetail = {
    id: 42,
    name: 'Request',
    requestConfig: { path: '/items' },
  }
  const savedDetail = {
    ...submittedDetail,
    name: 'Canonical request',
    updatedAt: '2026-12-15T00:00:00Z',
  }

  const result = resolveSavedDefinitionEditorState(
    cloneDetail(submittedDetail),
    submittedDetail,
    savedDetail,
    cloneDetail,
  )

  assert.equal(result.dirty, false)
  assert.deepEqual(result.detail, savedDetail)
  assert.notEqual(result.detail, savedDetail)
})

test('save refresh remains valid in the same ready workspace', () => {
  assert.equal(shouldRefreshSavedDefinitionDirectory({
    workspaceReady: true,
    currentWorkspaceCode: 'team-a',
    savedWorkspaceCode: 'team-a',
  }), true)
})

test('save refresh is skipped after switching to another workspace', () => {
  assert.equal(shouldRefreshSavedDefinitionDirectory({
    workspaceReady: true,
    currentWorkspaceCode: 'team-b',
    savedWorkspaceCode: 'team-a',
  }), false)
})

test('save refresh is allowed in the all-workspaces view', () => {
  assert.equal(shouldRefreshSavedDefinitionDirectory({
    workspaceReady: true,
    currentWorkspaceCode: 'ALL',
    savedWorkspaceCode: 'team-a',
  }), true)
})

test('save refresh is skipped while workspace context is not ready', () => {
  assert.equal(shouldRefreshSavedDefinitionDirectory({
    workspaceReady: false,
    currentWorkspaceCode: 'team-a',
    savedWorkspaceCode: 'team-a',
  }), false)
})
