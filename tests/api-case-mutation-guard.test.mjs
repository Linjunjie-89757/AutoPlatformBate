import test from 'node:test'
import assert from 'node:assert/strict'

import { createApiCaseMutationGuard } from '../src/widgets/api-interface-workspace/lib/apiCaseMutationGuard.ts'

function deferred() {
  let resolve
  let reject
  const promise = new Promise((resolvePromise, rejectPromise) => {
    resolve = resolvePromise
    reject = rejectPromise
  })
  return { promise, resolve, reject }
}

test('same-key case mutations ignore duplicate in-flight operations', async () => {
  const guard = createApiCaseMutationGuard()
  const operation = deferred()
  let calls = 0

  const first = guard('team-a:case-1', async () => {
    calls += 1
    return operation.promise
  })
  const duplicate = await guard('team-a:case-1', async () => {
    calls += 1
  })

  assert.equal(calls, 1)
  assert.equal(duplicate, undefined)

  operation.resolve('done')
  assert.equal(await first, 'done')
  assert.equal(await guard('team-a:case-1', async () => 'retried'), 'retried')
})

test('failed case mutations release their key for retry', async () => {
  const guard = createApiCaseMutationGuard()
  const expectedError = new Error('request failed')

  await assert.rejects(guard('team-a:case-2', async () => { throw expectedError }), expectedError)
  assert.equal(await guard('team-a:case-2', async () => 'retried'), 'retried')
})
