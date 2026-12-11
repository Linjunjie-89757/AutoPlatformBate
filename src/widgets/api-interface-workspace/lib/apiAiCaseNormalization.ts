import type { ApiRequestProcessorConfig } from '@/entities/api-automation'
import type { ApiRequestConfigInput } from '@/entities/api-automation'
import { normalizeApiRequestConfig } from '../../../entities/api-automation/model/requestConfig.ts'

export function normalizeAiGeneratedRequestConfig(
  config: Parameters<typeof normalizeApiRequestConfig>[0],
  defaults: ApiRequestConfigInput,
): ApiRequestConfigInput {
  const normalized = normalizeApiRequestConfig(config, defaults)
  const body = normalized.body

  if (body.type === 'RAW_JSON') {
    const text = body.jsonText || body.rawText || ''
    try {
      const formatted = JSON.stringify(JSON.parse(text), null, 2)
      body.jsonText = formatted
      body.rawText = formatted
    } catch {
      body.jsonText = text
      body.rawText = text
    }
  }

  return normalized
}

function hasMeaningfulAiProcessor(processor: ApiRequestProcessorConfig): boolean {
  if (processor.enabled === false) return false

  return Boolean(
    processor.name ||
    processor.script ||
    processor.sql ||
    processor.expression ||
    processor.variableName ||
    processor.delayMs ||
    processor.processorType ||
    processor.type,
  )
}

export function normalizeAiGeneratedProcessors(processors: ApiRequestProcessorConfig[] | null | undefined): ApiRequestProcessorConfig[] {
  return (processors || []).filter(hasMeaningfulAiProcessor)
}
