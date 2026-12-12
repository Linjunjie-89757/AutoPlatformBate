import type {
  ApiRequestAssertionConfig,
  ApiRequestAssertionGroupConfig,
  ApiRequestAssertionItemConfig,
  ApiRequestProcessorConfig,
  ApiRequestProcessorExtractItem,
} from '@/entities/api-automation'
import type {
  FastExtractionExpressionRule,
  FastExtractionMode,
  FastExtractionResponseFormat,
} from '@/widgets/api-interface-workspace/fastExtraction'

export type AdvancedEditorKind = 'processor' | 'assertion'
export type AdvancedProcessorStage = 'pre' | 'post'

export interface AdvancedEditorRow extends ApiRequestAssertionConfig, ApiRequestProcessorConfig {
  header?: string | null
  jsonPathAssertion?: AdvancedAssertionGroup
  xpathAssertion?: AdvancedAssertionGroup
  regexAssertion?: AdvancedAssertionGroup
  assertions?: AdvancedAssertionItem[]
  variableAssertionItems?: AdvancedAssertionItem[]
  extractors?: AdvancedExtractItem[]
}

export type AdvancedAssertionItem = ApiRequestAssertionItemConfig & {
  header?: string | null
  variableName?: string | null
  responseFormat?: string | null
  expressionMatchingRule?: string | null
  resultMatchingRule?: string | null
  resultMatchingRuleNum?: number | null
}

export type AdvancedAssertionGroup = Omit<ApiRequestAssertionGroupConfig, 'assertions'> & {
  assertions?: AdvancedAssertionItem[]
}

export type AdvancedExtractItem = ApiRequestProcessorExtractItem & {
  expressionMatchingRule?: string | null
  responseFormat?: string | null
}

export const PROCESSOR_LABELS: Record<string, string> = {
  SCRIPT: '脚本处理器',
  SQL: 'SQL 查询',
  TIME_WAITING: '等待',
  EXTRACT: '变量提取',
}

export const ASSERTION_LABELS: Record<string, string> = {
  RESPONSE_CODE: '状态码',
  RESPONSE_HEADER: '响应头',
  RESPONSE_BODY: '响应体',
  RESPONSE_TIME: '响应时间',
  VARIABLE: '变量',
  SCRIPT: '脚本',
}

export const ASSERTION_CONDITION_OPTIONS = [
  { label: '等于', value: 'EQUALS' },
  { label: '不等于', value: 'NOT_EQUALS' },
  { label: '包含', value: 'CONTAINS' },
  { label: '不包含', value: 'NOT_CONTAINS' },
  { label: '为空', value: 'EMPTY' },
  { label: '不为空', value: 'NOT_EMPTY' },
  { label: '大于', value: 'GT' },
  { label: '大于等于', value: 'GT_OR_EQUALS' },
  { label: '小于', value: 'LT' },
  { label: '小于等于', value: 'LT_OR_EQUALS' },
  { label: '匹配正则', value: 'REGEX' },
]

type IdFactory = (prefix: string) => string

interface ProcessorDefaultsContext {
  stage: AdvancedProcessorStage
  scenarioRequest: boolean
  createId: IdFactory
}

interface AssertionDefaultsContext {
  scenarioRequest: boolean
  createId: IdFactory
}

export function normalizeAdvancedEditorRow(row: AdvancedEditorRow, kind: AdvancedEditorKind, createId: IdFactory) {
  if (!row.id) row.id = createId(kind)
  row.enabled = row.enabled !== false
  if (kind === 'assertion') normalizeAdvancedAssertion(row)
  else normalizeAdvancedProcessor(row)
}

export function normalizeAdvancedProcessor(row: AdvancedEditorRow) {
  row.processorType = row.processorType || 'SCRIPT'
  row.name = row.name || PROCESSOR_LABELS[row.processorType] || '处理器'
  if (row.processorType === 'SCRIPT') {
    row.scriptLanguage = row.scriptLanguage || 'JAVASCRIPT'
    row.script = row.script ?? ''
  }
  if (row.processorType === 'SQL') {
    row.script = row.script ?? row.sql ?? ''
    row.queryTimeout = row.queryTimeout ?? 30000
    row.variableNames = row.variableNames ?? ''
    row.resultVariable = row.resultVariable ?? row.fullResultVariable ?? ''
    row.extractParams =
      Array.isArray(row.extractParams) && row.extractParams.length ? row.extractParams : [{ key: '', value: '', enabled: true }]
  }
  if (row.processorType === 'TIME_WAITING') {
    row.delayMs = row.delayMs ?? 1000
  }
  if (row.processorType === 'EXTRACT') {
    row.extractors = Array.isArray(row.extractors) && row.extractors.length ? row.extractors : [createAdvancedExtractItem()]
  }
}

export function normalizeAdvancedAssertion(row: AdvancedEditorRow) {
  const rawType = row.assertionType || row.type || 'RESPONSE_CODE'
  const type = normalizeAdvancedAssertionType(rawType)
  const normalizedRawType = String(rawType || '').toUpperCase()
  row.assertionType = type
  row.type = type
  row.name = row.name || ASSERTION_LABELS[type] || '断言'
  row.condition = normalizeAdvancedCondition(
    row.condition || row.operator || (type === 'RESPONSE_TIME' ? 'LT_OR_EQUALS' : type === 'VARIABLE' ? 'NOT_EMPTY' : rawType),
  )
  row.operator = row.operator || row.condition
  row.expectedValue = row.expectedValue ?? (type === 'RESPONSE_CODE' ? '200' : type === 'RESPONSE_TIME' ? '1000' : '')
  if (type === 'RESPONSE_HEADER') {
    row.assertions =
      Array.isArray(row.assertions) && row.assertions.length
        ? row.assertions.map(normalizeAdvancedAssertionItem)
        : [
            createAdvancedAssertionItem({
              header: row.subject || row.expression || '',
              condition: normalizeAdvancedCondition(
                normalizedRawType === 'HEADER_CONTAINS' || row.operator === 'CONTAINS' ? 'CONTAINS' : row.condition || row.operator,
              ),
              expectedValue: row.expectedValue || '',
            }),
          ]
  }
  if (type === 'RESPONSE_BODY') {
    row.assertionBodyType = normalizeAdvancedAssertionExpressionType(row.assertionBodyType || row.expressionType)
    row.expressionType = row.assertionBodyType
    row.jsonPathAssertion = normalizeAdvancedAssertionGroup(row.jsonPathAssertion, row, 'JSON_PATH', rawType)
    row.xpathAssertion = normalizeAdvancedAssertionGroup(row.xpathAssertion, row, 'X_PATH', rawType)
    row.regexAssertion = normalizeAdvancedAssertionGroup(row.regexAssertion, row, 'REGEX', rawType)
  }
  if (type === 'VARIABLE') {
    row.variableAssertionItems =
      Array.isArray(row.variableAssertionItems) && row.variableAssertionItems.length
        ? row.variableAssertionItems.map(normalizeAdvancedAssertionItem)
        : [
            createAdvancedAssertionItem({
              variableName: row.subject || row.expression || '',
              condition: row.condition,
              expectedValue: row.expectedValue || '',
            }),
          ]
  }
  if (type === 'SCRIPT') {
    row.scriptLanguage = row.scriptLanguage || 'JAVASCRIPT'
    row.script = row.script ?? row.subject ?? row.expectedValue ?? ''
  }
}

export function normalizeAdvancedAssertionType(type?: string | null) {
  const value = (type || 'RESPONSE_CODE').toUpperCase()
  if (value === 'STATUS_CODE') return 'RESPONSE_CODE'
  if (value === 'HEADER' || value === 'HEADER_EQUALS' || value === 'HEADER_CONTAINS') return 'RESPONSE_HEADER'
  if (value === 'JSON_PATH' || value === 'JSONPATH' || value === 'BODY_JSONPATH_EQUALS' || value === 'BODY_JSONPATH_CONTAINS')
    return 'RESPONSE_BODY'
  if (value === 'RESPONSE_TIME_LE') return 'RESPONSE_TIME'
  return ASSERTION_LABELS[value] ? value : 'RESPONSE_CODE'
}

export function normalizeAdvancedCondition(value?: string | null) {
  const condition = (value || 'EQUALS').toUpperCase()
  if (condition === 'HEADER_CONTAINS' || condition === 'BODY_JSONPATH_CONTAINS') return 'CONTAINS'
  if (condition === 'RESPONSE_TIME_LE') return 'LT_OR_EQUALS'
  return ASSERTION_CONDITION_OPTIONS.some((item) => item.value === condition) ? condition : 'EQUALS'
}

export function normalizeAdvancedAssertionExpressionType(type?: string | null) {
  const value = (type || 'JSON_PATH').toUpperCase()
  if (value === 'XPATH') return 'X_PATH'
  if (value === 'X_PATH' || value === 'REGEX') return value
  return 'JSON_PATH'
}

export function defaultAdvancedAssertionExpression(type?: string | null) {
  if (type === 'X_PATH') return '/root'
  if (type === 'REGEX') return '.+'
  return '$.data'
}

export function normalizeAdvancedAssertionItem(item: AdvancedAssertionItem): AdvancedAssertionItem {
  return createAdvancedAssertionItem({
    ...item,
    condition: normalizeAdvancedCondition(item.condition),
    expectedValue: item.expectedValue ?? '',
  })
}

export function normalizeAdvancedAssertionGroup(
  group: AdvancedAssertionGroup | undefined,
  assertion: AdvancedEditorRow,
  type: 'JSON_PATH' | 'X_PATH' | 'REGEX',
  rawType?: string | null,
): AdvancedAssertionGroup {
  const normalizedRawType = String(rawType || '').toUpperCase()
  const isLegacyJson =
    type === 'JSON_PATH' && ['JSON_PATH', 'JSONPATH', 'BODY_JSONPATH_EQUALS', 'BODY_JSONPATH_CONTAINS'].includes(normalizedRawType)
  if (group?.assertions?.length) {
    return {
      ...group,
      responseFormat: group.responseFormat || (type === 'X_PATH' ? 'XML' : 'JSON'),
      assertions: group.assertions.map(normalizeAdvancedAssertionItem),
    }
  }
  return {
    responseFormat: group?.responseFormat || (type === 'X_PATH' ? 'XML' : 'JSON'),
    assertions: [
      createAdvancedAssertionItem({
        expression: isLegacyJson ? assertion.subject || assertion.expression || '$' : defaultAdvancedAssertionExpression(type),
        condition: isLegacyJson
          ? normalizeAdvancedCondition(
              normalizedRawType === 'BODY_JSONPATH_CONTAINS' || assertion.operator === 'CONTAINS'
                ? 'CONTAINS'
                : assertion.condition || assertion.operator,
            )
          : 'EQUALS',
        expectedValue: isLegacyJson ? assertion.expectedValue || '' : '',
      }),
    ],
  }
}

export function createAdvancedProcessor(type: string, context: ProcessorDefaultsContext): AdvancedEditorRow {
  const { stage, scenarioRequest, createId } = context
  const defaults: Record<string, Partial<AdvancedEditorRow>> = {
    SCRIPT: {
      script: '// 可使用 pm.variables.set / get\n// request / response 上下文可用\n',
    },
    SQL: {
      dataSourceName: '',
      script: "SELECT id, token FROM users WHERE username = '{{username}}' LIMIT 1",
      queryTimeout: 5000,
      extractParams: [{ key: 'db_token', value: 'token', enabled: true }],
    },
    TIME_WAITING: { delayMs: 500 },
    EXTRACT: {
      extractors: [createAdvancedExtractItem(scenarioRequest ? {} : { expression: '$.data.token', variableName: 'token' }, createId)],
    },
  }
  const row: AdvancedEditorRow = {
    id: createId(`${stage}-${type.toLowerCase()}`),
    processorType: type,
    enabled: true,
    name: PROCESSOR_LABELS[type] || '处理器',
    ...defaults[type],
  }
  if (scenarioRequest && (type === 'SCRIPT' || type === 'SQL')) {
    row.script = ''
    if (type === 'SQL') row.extractParams = []
  }
  if (scenarioRequest && type === 'TIME_WAITING') row.delayMs = 1000
  if (scenarioRequest && type === 'SQL') {
    row.name = 'SQL 处理器'
    row.queryTimeout = 30000
  }
  if (scenarioRequest && type === 'TIME_WAITING') row.name = '等待处理器'
  normalizeAdvancedProcessor(row)
  return row
}

export function createAdvancedAssertion(type: string, index: number, context: AssertionDefaultsContext): AdvancedEditorRow {
  const { scenarioRequest, createId } = context
  const defaults: Record<string, Partial<AdvancedEditorRow>> = {
    RESPONSE_CODE: { expectedValue: scenarioRequest ? '200' : '' },
    RESPONSE_HEADER: {
      assertions: [
        createAdvancedAssertionItem({
          header: 'Content-Type',
          condition: scenarioRequest ? 'EQUALS' : 'CONTAINS',
          expectedValue: scenarioRequest ? '' : 'application/json',
        }),
      ],
    },
    RESPONSE_BODY: {
      assertionBodyType: 'JSON_PATH',
      expressionType: 'JSON_PATH',
      jsonPathAssertion: {
        responseFormat: 'JSON',
        assertions: [createAdvancedAssertionItem({ expression: '$.code', expectedValue: scenarioRequest ? '0' : '' })],
      },
    },
    RESPONSE_TIME: scenarioRequest ? { condition: 'LT' } : {},
    VARIABLE: scenarioRequest ? { condition: 'EQUALS' } : {},
    SCRIPT: {
      script: scenarioRequest ? '' : '// pm.expect(pm.response.json().code).to.eql(0);\n// pm.expect(pm.response.code).to.eql(200);\n',
    },
  }
  const row: AdvancedEditorRow = {
    id: createId(`assertion-${type.toLowerCase()}`),
    assertionType: type,
    type,
    enabled: true,
    name: `${ASSERTION_LABELS[type] || '断言'}断言${scenarioRequest ? '' : ` ${index + 1}`}`,
    ...defaults[type],
  }
  normalizeAdvancedAssertion(row)
  return row
}

export function createAdvancedAssertionItem(seed: Partial<AdvancedAssertionItem> = {}): AdvancedAssertionItem {
  return {
    enabled: true,
    condition: 'EQUALS',
    expectedValue: '',
    ...seed,
  }
}

export function createAdvancedExtractItem(
  seed: Partial<AdvancedExtractItem> = {},
  createId: IdFactory = (prefix) => `${prefix}-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
): AdvancedExtractItem {
  return {
    id: createId('extract-item'),
    enabled: true,
    name: '',
    variableName: '',
    description: '',
    variableType: 'TEMPORARY',
    extractType: 'JSON_PATH',
    extractScope: 'BODY',
    expression: '',
    ...seed,
  }
}

export function activeAdvancedBodyGroup(assertion: AdvancedEditorRow): AdvancedAssertionGroup | undefined {
  if (assertion.assertionBodyType === 'X_PATH') return assertion.xpathAssertion
  if (assertion.assertionBodyType === 'REGEX') return assertion.regexAssertion
  return assertion.jsonPathAssertion
}

export function normalizeFastExpressionRule(value?: string | null): FastExtractionExpressionRule {
  return value === 'GROUP' ? 'GROUP' : 'EXPRESSION'
}

export function normalizeFastResponseFormat(value?: string | null): FastExtractionResponseFormat {
  if (value === 'HTML' || value === 'XML') return value
  return 'JSON'
}

export function normalizeFastMode(value?: string | null): FastExtractionMode {
  if (value === 'X_PATH') return 'X_PATH'
  if (value === 'REGEX') return 'REGEX'
  return 'JSON_PATH'
}

export function defaultFastExpression(value?: string | null) {
  if (value === 'X_PATH') return '/root'
  if (value === 'REGEX') return '.+'
  return '$'
}
