import type {
  ApiRequestProcessorConfig,
  ApiRequestProcessorExtractItem,
  ApiRequestProcessorSqlExtractParam,
} from '@/entities/api-automation'

export interface ApiProcessorOption {
  label: string
  value: string
}

export type ApiProcessorSqlExtractParamRow = ApiRequestProcessorSqlExtractParam
export type ApiProcessorExtractItemRow = ApiRequestProcessorExtractItem
export type ApiProcessorPanelRow = ApiRequestProcessorConfig
