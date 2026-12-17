import test from 'node:test'
import assert from 'node:assert/strict'

import {
  isCurrentApiDefinitionWorkspaceRequest,
  resolveApiDefinitionWorkspaceCode,
} from '../src/widgets/api-interface-workspace/lib/apiDefinitionRequest.ts'

test('definition workspace takes precedence over the current all-workspaces view', () => {
  assert.equal(resolveApiDefinitionWorkspaceCode('team-a', 'ALL'), 'team-a')
})

test('current workspace is used when a definition has no workspace', () => {
  assert.equal(resolveApiDefinitionWorkspaceCode(null, 'team-a'), 'team-a')
})

test('definition request remains valid in the all-workspaces view', () => {
  assert.equal(isCurrentApiDefinitionWorkspaceRequest({
    requestedWorkspaceCode: 'team-a',
    currentWorkspaceCode: 'ALL',
  }), true)
})

test('definition request is invalid after switching workspaces', () => {
  assert.equal(isCurrentApiDefinitionWorkspaceRequest({
    requestedWorkspaceCode: 'team-a',
    currentWorkspaceCode: 'team-b',
  }), false)
})
