import test from 'node:test'
import assert from 'node:assert/strict'

import {
  isApiDirectoryWorkspaceContextCurrent,
  isCurrentApiDirectoryRequest,
  isSameApiWorkspaceContext,
} from '../src/widgets/api-interface-workspace/lib/apiDirectoryRequest.ts'

function requestState(overrides = {}) {
  return {
    requestSequence: 4,
    currentRequestSequence: 4,
    requestedWorkspaceCode: 'team-a',
    currentWorkspaceCode: 'team-a',
    ...overrides,
  }
}

test('current directory request stays scoped to its workspace', () => {
  assert.equal(isCurrentApiDirectoryRequest(requestState()), true)
})

test('older directory request sequence cannot update current state', () => {
  assert.equal(isCurrentApiDirectoryRequest(requestState({ currentRequestSequence: 5 })), false)
})

test('directory requests from a previous workspace cannot update current state', () => {
  assert.equal(isCurrentApiDirectoryRequest(requestState({ currentWorkspaceCode: 'team-b' })), false)
})

test('directory refresh remains valid in its ready workspace', () => {
  assert.equal(isApiDirectoryWorkspaceContextCurrent({
    workspaceReady: true,
    requestedWorkspaceCode: 'team-a',
    currentWorkspaceCode: 'team-a',
  }), true)
})

test('directory refresh remains valid in the all-workspaces view', () => {
  assert.equal(isApiDirectoryWorkspaceContextCurrent({
    workspaceReady: true,
    requestedWorkspaceCode: 'team-a',
    currentWorkspaceCode: 'ALL',
  }), true)
})

test('directory refresh is rejected after switching to another workspace', () => {
  assert.equal(isApiDirectoryWorkspaceContextCurrent({
    workspaceReady: true,
    requestedWorkspaceCode: 'team-a',
    currentWorkspaceCode: 'team-b',
  }), false)
})

test('directory refresh is rejected while the workspace is not ready', () => {
  assert.equal(isApiDirectoryWorkspaceContextCurrent({
    workspaceReady: false,
    requestedWorkspaceCode: 'team-a',
    currentWorkspaceCode: 'team-a',
  }), false)
})

test('workspace-scoped dialog result remains valid in its original workspace', () => {
  assert.equal(isSameApiWorkspaceContext({
    workspaceReady: true,
    requestedWorkspaceCode: 'team-a',
    currentWorkspaceCode: 'team-a',
  }), true)
})

test('workspace-scoped dialog result is rejected after a workspace switch', () => {
  assert.equal(isSameApiWorkspaceContext({
    workspaceReady: true,
    requestedWorkspaceCode: 'team-a',
    currentWorkspaceCode: 'team-b',
  }), false)
})

test('workspace-scoped dialog result is rejected while the workspace is not ready', () => {
  assert.equal(isSameApiWorkspaceContext({
    workspaceReady: false,
    requestedWorkspaceCode: 'team-a',
    currentWorkspaceCode: 'team-a',
  }), false)
})
