<script setup lang="ts">
import { AppSwitch } from '@/shared/ui'

export interface ScenarioSettingsModel {
  continueOnFailure: boolean
  timeout: number
  retryCount: number
  waitTime: number
}

const settings = defineModel<ScenarioSettingsModel>({ required: true })
</script>

<template>
  <div class="api-scenario-settings">
    <div class="api-scenario-settings__panel">
      <article>
        <p><b>失败后继续执行</b><span>单步失败后继续执行后续步骤</span></p>
        <AppSwitch v-model="settings.continueOnFailure" label="失败后继续执行" size="compact" />
      </article>
      <article>
        <p><b>全局超时时间 (ms)</b><span>整个场景的最大执行时间</span></p>
        <input v-model.number="settings.timeout" type="number" />
      </article>
      <article>
        <p><b>步骤失败重试次数</b><span>单步失败时自动重试次数，0 表示不重试</span></p>
        <input v-model.number="settings.retryCount" type="number" />
      </article>
      <article>
        <p><b>步骤间默认等待 (ms)</b><span>每个步骤执行前的默认等待时间</span></p>
        <input v-model.number="settings.waitTime" type="number" />
      </article>
    </div>
  </div>
</template>

<style scoped>
.api-scenario-settings { box-sizing: border-box; width: auto; min-width: 0; min-height: 0; flex: 1; padding: 24px; background: #f4f6fa; }
.api-scenario-settings__panel { display: block; box-sizing: border-box; width: min(512px, 100%); min-height: 0; padding: 0; }
.api-scenario-settings__panel > article { display: flex; box-sizing: border-box; min-height: 74px; align-items: center; justify-content: space-between; margin: 0 0 20px; padding: 16px; border: 1px solid #e5e6eb; border-radius: 12px; background: transparent; }
.api-scenario-settings__panel > article:last-child { margin-bottom: 0; }
.api-scenario-settings__panel > article p { min-width: 0; margin: 0; padding-right: 20px; }
.api-scenario-settings__panel b { font: 500 13px/19.5px Inter, "Noto Sans SC", sans-serif; }
.api-scenario-settings__panel span { font: 400 12px/18px Inter, "Noto Sans SC", sans-serif; }
.api-scenario-settings__panel input { box-sizing: border-box; width: 96px; height: 32px; padding: 0 12px; border: 1px solid #e5e6eb; border-radius: 8px; color: #1d2129; font: 400 13px/19.5px Inter, "Noto Sans SC", sans-serif; text-align: right; }
</style>
