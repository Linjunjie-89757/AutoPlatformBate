import type { ApiKeyValueInput } from '@/entities/api-automation'

export type ParamBaseline = Map<string, { value: string; description: string }>

export function buildParamBaseline(rows: ApiKeyValueInput[]): ParamBaseline {
  return new Map(
    rows
      .filter((row) => String(row.key || '').trim())
      .map(
        (row) =>
          [
            String(row.key).trim(),
            {
              value: String(row.value ?? ''),
              description: String(row.description ?? ''),
            },
          ] as const,
      ),
  )
}

export function paramSource(row: ApiKeyValueInput, baseline: ParamBaseline) {
  if (row.enabled === false) return '停用'
  if (isKeyValueRowEmpty(row)) return '新增'
  const original = baseline.get(String(row.key || '').trim())
  if (!original) return '新增'
  return original.value === String(row.value ?? '') && original.description === String(row.description ?? '') ? '继承' : '已覆盖'
}

export function paramSourceClass(row: ApiKeyValueInput, baseline: ParamBaseline) {
  return {
    继承: 'inherited',
    已覆盖: 'overridden',
    新增: 'new',
    停用: 'disabled',
  }[paramSource(row, baseline)]
}

export function resetRowToBaseline(row: ApiKeyValueInput, baseline: ParamBaseline) {
  const original = baseline.get(String(row.key || '').trim())
  if (!original) return
  row.value = original.value
  row.description = original.description
  row.enabled = true
}

export function createEmptyRow(): ApiKeyValueInput {
  return {
    key: '',
    value: '',
    description: '',
    enabled: true,
    paramType: 'string',
    required: false,
    encode: true,
    minLength: null,
    maxLength: null,
  }
}

export function createRowWithDefaults(defaults: Partial<ApiKeyValueInput> = {}): ApiKeyValueInput {
  return {
    ...createEmptyRow(),
    ...defaults,
  }
}

export function headerParamDefaults(): Partial<ApiKeyValueInput> {
  return { paramType: '', required: false, encode: false }
}

export function queryParamDefaults(): Partial<ApiKeyValueInput> {
  return { paramType: 'string', required: false, encode: false }
}

export function bodyFormParamDefaults(): Partial<ApiKeyValueInput> {
  return { paramType: 'string', required: false, encode: false }
}

export function isKeyValueRowEmpty(row: ApiKeyValueInput) {
  return ![row.key, row.value, row.description, row.fileName, row.fileBase64].some((value) => String(value ?? '').trim())
}

export function syncRows(rows: ApiKeyValueInput[], defaults: Partial<ApiKeyValueInput> = {}) {
  const normalizedRows = rows
    .map((row) => ({ ...createRowWithDefaults(defaults), ...row }))
    .filter((row, index, allRows) => !isKeyValueRowEmpty(row) || index === allRows.length - 1)
  rows.splice(0, rows.length, ...normalizedRows)
  if (!rows.length) {
    rows.push(createRowWithDefaults(defaults))
    return
  }
  if (!isKeyValueRowEmpty(rows[rows.length - 1])) {
    rows.push(createRowWithDefaults(defaults))
  }
}

export function ensureTrailingRow(rows: ApiKeyValueInput[], defaults: Partial<ApiKeyValueInput> = {}) {
  rows.forEach((row) => {
    Object.assign(row, { ...createRowWithDefaults(defaults), ...row })
  })
  if (!rows.length || !isKeyValueRowEmpty(rows[rows.length - 1])) {
    rows.push(createRowWithDefaults(defaults))
  }
}

export function addRow(rows: ApiKeyValueInput[], defaults: Partial<ApiKeyValueInput> = {}) {
  rows.push(createRowWithDefaults(defaults))
}

export function removeRow(rows: ApiKeyValueInput[], index: number, defaults: Partial<ApiKeyValueInput> = {}) {
  rows.splice(index, 1)
  syncRows(rows, defaults)
}

export function handleKeyValueRowInput(rows: ApiKeyValueInput[], defaults: Partial<ApiKeyValueInput> = {}) {
  ensureTrailingRow(rows, defaults)
}

export function tableSelectionState(rows: ApiKeyValueInput[]) {
  const total = rows.length
  const enabled = rows.filter((row) => row.enabled !== false).length
  return {
    checked: total > 0 && enabled === total,
    indeterminate: enabled > 0 && enabled < total,
  }
}

export function toggleTableSelection(rows: ApiKeyValueInput[], enabled: boolean) {
  rows.forEach((row) => {
    row.enabled = enabled
  })
}
