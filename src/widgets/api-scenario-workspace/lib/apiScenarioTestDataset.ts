import type { ApiScenarioTestDatasetDetail, ApiScenarioTestDatasetSavePayload } from '@/entities/api-automation'

export type DatasetColumnType = 'STRING' | 'NUMBER' | 'BOOLEAN' | 'JSON'

export type DatasetColumnDefinition = {
  name: string
  key: string
  type: DatasetColumnType
  required: boolean
}

export type ScenarioTestDataset = {
  id: string | number
  name: string
  description?: string
  enabled: boolean
  columns: string[]
  columnDefinitions?: DatasetColumnDefinition[]
  rows: string[][]
  rowEnabled: boolean[]
  source?: ApiScenarioTestDatasetDetail
}

export type ScenarioTestDatasetVisibleRow = {
  values: string[]
  index: number
  enabled: boolean
}

export function mapScenarioTestDataset(item: ApiScenarioTestDatasetDetail): ScenarioTestDataset {
  const columns = item.columns.map((column) => column.name)
  return {
    id: item.id,
    name: item.datasetName,
    description: '',
    enabled: item.enabled,
    columns,
    columnDefinitions: item.columns.map((column) => ({
      name: column.name,
      key: column.name,
      type: 'STRING',
      required: typeof column.required === 'boolean' ? column.required : column.name === (item.caseDescColumn || columns[0]),
    })),
    rows: item.rows.map((row) => columns.map((column) => row.values[column] ?? '')),
    rowEnabled: item.rows.map(() => true),
    source: item,
  }
}

export function isScenarioTestDatasetCellRequired(dataset: ScenarioTestDataset, columnIndex: number): boolean {
  return Boolean(dataset.columnDefinitions?.[columnIndex]?.required)
}

export function isScenarioTestDatasetCellInvalid(dataset: ScenarioTestDataset, rowIndex: number, columnIndex: number): boolean {
  return isScenarioTestDatasetCellRequired(dataset, columnIndex) && !String(dataset.rows[rowIndex]?.[columnIndex] || '').trim()
}

export function hasInvalidScenarioTestDatasetRows(dataset: ScenarioTestDataset): boolean {
  return dataset.rows.some((_, rowIndex) =>
    dataset.columns.some((_, columnIndex) => isScenarioTestDatasetCellInvalid(dataset, rowIndex, columnIndex)),
  )
}

export function getScenarioTestDatasetColumnWidth(dataset: ScenarioTestDataset, columnIndex: number): string {
  const column = dataset.columnDefinitions?.[columnIndex]
  const values = dataset.rows.slice(0, 100).map((row) => row[columnIndex] || '')
  const contentWidth = Math.max(
    ...[column?.name || dataset.columns[columnIndex] || '', ...values].map((value) =>
      Array.from(value).reduce((width, char) => width + (char.charCodeAt(0) > 255 ? 12 : 7), 0),
    ),
  )
  return `${Math.min(320, Math.max(120, contentWidth + 48))}px`
}

export function getVisibleScenarioTestDatasetRows(
  dataset: ScenarioTestDataset | undefined,
  search: string,
): ScenarioTestDatasetVisibleRow[] {
  if (!dataset) return []
  const query = search.trim().toLocaleLowerCase()
  return dataset.rows
    .map((values, index) => ({ values, index, enabled: dataset.rowEnabled[index] !== false }))
    .filter(({ values }) => !query || values.some((value) => value.toLocaleLowerCase().includes(query)))
}

export function buildScenarioTestDatasetPayload(dataset: ScenarioTestDataset): ApiScenarioTestDatasetSavePayload {
  const columns = dataset.columns.map((column) => column.trim()).filter(Boolean)
  return {
    datasetName: dataset.name.trim() || '未命名数据集',
    enabled: dataset.enabled,
    sourceType: dataset.source?.sourceType || 'MANUAL',
    sourceFileId: dataset.source?.sourceFileId ?? null,
    caseDescColumn: dataset.source?.caseDescColumn || columns[0] || null,
    columns: columns.map((name, index) => ({
      name,
      required: dataset.columnDefinitions?.[index]?.required ?? index === 0,
    })),
    rows: dataset.rows.map((row, rowIndex) => ({
      rowIndex: rowIndex + 1,
      values: Object.fromEntries(columns.map((column, columnIndex) => [column, row[columnIndex] ?? ''])),
    })),
  }
}

export function appendScenarioTestDatasetColumn(dataset: ScenarioTestDataset, definition: DatasetColumnDefinition): void {
  dataset.columns.push(definition.name)
  dataset.columnDefinitions ||= dataset.columns.slice(0, -1).map((name) => ({
    name,
    key: name,
    type: 'STRING',
    required: false,
  }))
  dataset.columnDefinitions.push({ ...definition })
  dataset.rows.forEach((row) => row.push(''))
}

export function removeScenarioTestDatasetColumn(dataset: ScenarioTestDataset, index: number): boolean {
  if (dataset.columns.length <= 1 || index < 0 || index >= dataset.columns.length) return false
  dataset.columns.splice(index, 1)
  dataset.columnDefinitions?.splice(index, 1)
  dataset.rows.forEach((row) => row.splice(index, 1))
  return true
}

export function appendScenarioTestDatasetRow(dataset: ScenarioTestDataset): void {
  dataset.rows.push(dataset.columns.map(() => ''))
  dataset.rowEnabled.push(true)
}

export function removeScenarioTestDatasetRow(dataset: ScenarioTestDataset, index: number): boolean {
  if (index < 0 || index >= dataset.rows.length) return false
  dataset.rows.splice(index, 1)
  dataset.rowEnabled.splice(index, 1)
  return true
}

export function toggleScenarioTestDatasetRow(dataset: ScenarioTestDataset, index: number): boolean {
  if (index < 0 || index >= dataset.rows.length) return false
  dataset.rowEnabled[index] = dataset.rowEnabled[index] === false
  return true
}
