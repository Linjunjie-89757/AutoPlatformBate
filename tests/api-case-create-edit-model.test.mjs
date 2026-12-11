import test from 'node:test'
import assert from 'node:assert/strict'

import { createApiCaseFormFromDetail, createApiCaseFormFromSummary } from '../src/features/api-case-create-edit/model.ts'

const caseSummary = {
  id: 12,
  workspaceCode: 'team-a',
  workspaceName: 'Team A',
  definitionId: 34,
  definitionName: 'Create order',
  name: 'Valid request',
  method: 'POST',
  path: '/orders',
  description: null,
  tags: [],
  lastRunResult: null,
  lastRunAt: null,
  updatedAt: null,
}

test('case summary maps both current and legacy priority/status field names', () => {
  const current = createApiCaseFormFromSummary({ ...caseSummary, casePriority: 'P1', caseStatus: '已完成' }, null)
  const legacy = createApiCaseFormFromSummary({ ...caseSummary, priority: 'P2', status: '进行中' }, null)

  assert.equal(current.priority, 'P1')
  assert.equal(current.status, '已完成')
  assert.equal(legacy.priority, 'P2')
  assert.equal(legacy.status, '进行中')
})

test('case detail maps compatible fields and retains defaults when optional fields are absent', () => {
  const form = createApiCaseFormFromDetail({
    ...caseSummary,
    directoryName: 'orders',
    priority: 'P3',
    status: '已停用',
    requestConfig: {
      method: 'POST',
      path: '/orders',
      timeoutMs: 60000,
      queryParams: [],
      headers: [],
      cookies: [],
      body: { type: 'NONE', formItems: [] },
      authConfig: { authType: 'NONE' },
    },
    assertions: [],
    extractors: [],
    preProcessors: [],
    postProcessors: [],
    createdAt: null,
  })

  assert.equal(form.directoryName, 'orders')
  assert.equal(form.priority, 'P3')
  assert.equal(form.status, '已停用')
  assert.equal(form.timeoutMs, '60000')
})
