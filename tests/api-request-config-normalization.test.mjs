import test from 'node:test'
import assert from 'node:assert/strict'

import { normalizeApiRequestConfig } from '../src/entities/api-automation/model/requestConfig.ts'
import {
  copyScenarioApiPostProcessors,
  normalizeScenarioRequestConfig,
} from '../src/widgets/api-scenario-workspace/lib/apiScenarioStepRequestUtils.ts'

function requestDefaults(timeoutMs) {
  return {
    method: 'GET',
    path: '',
    timeoutMs,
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
    authConfig: {
      authType: 'NONE',
      basicAuth: null,
      digestAuth: null,
      bearerToken: '',
      apiKeyName: '',
      apiKeyValue: '',
      apiKeyLocation: 'header',
    },
    schemaFields: [],
  }
}

test('shared request normalizer fills missing structure and preserves explicit values', () => {
  const config = normalizeApiRequestConfig(
    {
      method: 'post',
      timeoutMs: 0,
      followRedirects: false,
      body: { type: 'RAW_JSON', rawText: '', formItems: [] },
      authConfig: { authType: 'BEARER', bearerToken: 'token' },
    },
    requestDefaults(60000),
  )

  assert.equal(config.method, 'POST')
  assert.equal(config.timeoutMs, 60000)
  assert.equal(config.connectTimeoutMs, 30000)
  assert.equal(config.followRedirects, false)
  assert.deepEqual(config.queryParams, [])
  assert.equal(config.body.type, 'RAW_JSON')
  assert.equal(config.body.rawText, '')
  assert.deepEqual(config.authConfig, {
    authType: 'BEARER',
    basicAuth: null,
    digestAuth: null,
    bearerToken: 'token',
    apiKeyName: '',
    apiKeyValue: '',
    apiKeyLocation: 'header',
  })
})

test('scenario normalizer keeps scenario defaults and legacy body/path conversions', () => {
  const config = normalizeScenarioRequestConfig({
    method: 'post',
    path: '/users/{userId}',
    timeoutMs: 0,
    body: { type: 'JSON', rawText: '{"active":true}' },
    authConfig: { authType: 'NONE' },
  })

  assert.equal(config.method, 'POST')
  assert.equal(config.path, '/users/{{userId}}')
  assert.equal(config.timeoutMs, 30000)
  assert.equal(config.connectTimeoutMs, 10000)
  assert.equal(config.followRedirects, true)
  assert.deepEqual(config.queryParams, [])
  assert.deepEqual(config.headers, [])
  assert.deepEqual(config.cookies, [])
  assert.equal(config.body.type, 'RAW_JSON')
  assert.equal(config.body.jsonText, '{"active":true}')
  assert.deepEqual(config.body.formItems, [])
  assert.deepEqual(config.authConfig.basicAuth, { userName: '', password: '' })
  assert.equal(config.authConfig.apiKeyLocation, 'header')
})

test('scenario resource copy converts valid legacy extractors to a post-processor', () => {
  const processors = copyScenarioApiPostProcessors({
    extractors: [{ name: 'token', sourceType: 'RESPONSE_BODY', expression: '$.data.token' }, { name: 'invalid legacy extractor' }],
    postProcessors: [{ processorType: 'SCRIPT', script: 'return true' }],
  })

  assert.equal(processors.length, 2)
  assert.deepEqual(processors[0], { processorType: 'SCRIPT', script: 'return true' })
  assert.deepEqual(processors[1].extractors, [
    {
      name: 'token',
      sourceType: 'RESPONSE_BODY',
      expression: '$.data.token',
      variableName: 'token',
      variableType: 'TEMPORARY',
      enabled: true,
    },
  ])
})
