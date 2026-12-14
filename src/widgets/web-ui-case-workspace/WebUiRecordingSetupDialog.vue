<script setup lang="ts">
import { Edit2, Monitor as LucideMonitor, Sparkles, X } from '@lucide/vue'
import AppSwitch from '@/shared/ui/app-switch/AppSwitch.vue'
import type { WebUiRecordingConfig } from './webUiRecordingTypes'

const props = defineProps<{
  recordingConfigValid: boolean
  recordingDraftCreating: boolean
}>()

const visible = defineModel<boolean>({ default: false })
const recordingConfig = defineModel<WebUiRecordingConfig>('recordingConfig', { required: true })
const emit = defineEmits<{
  start: []
}>()
</script>

<template>
  <div v-if="visible" class="web-ui-record-config">
    <div class="web-ui-record-config__mask" @click="visible = false" />
    <section class="web-ui-record-config__panel">
      <aside class="web-ui-record-config__intro">
        <header>
          <span />
          <strong>用例录制</strong>
        </header>
        <p>平台将打开指定浏览器并启动录制代理。在浏览器中的每次操作都会被自动捕获为测试步骤，无需手动编写代码。</p>
        <div class="web-ui-record-config__tips">
          <article>
            <LucideMonitor />
            <div><strong>自动捕获操作</strong><span>点击、输入、导航均自动转为步骤</span></div>
          </article>
          <article>
            <Sparkles />
            <div><strong>AI 智能优化</strong><span>自动生成步骤名称和断言建议</span></div>
          </article>
          <article>
            <Edit2 />
            <div><strong>录制后可编辑</strong><span>录完即可删除、调序、修改步骤</span></div>
          </article>
        </div>
        <small>录制期间浏览器将以有头模式运行（headed），完成后自动转为用例步骤。</small>
      </aside>

      <main class="web-ui-record-config__form">
        <header>
          <h3>录制配置</h3>
          <button type="button" aria-label="关闭录制配置" @click="visible = false"><X /></button>
        </header>
        <div class="web-ui-record-config__fields">
          <label class="web-ui-record-field is-full">
            <span><em>*</em>用例名称</span>
            <input v-model="recordingConfig.name" class="web-ui-record-input" placeholder="例：用户登录正常流程" />
          </label>
          <label class="web-ui-record-field">
            <span><em>*</em>所属目录</span>
            <input v-model="recordingConfig.directory" class="web-ui-record-input" />
          </label>
          <label class="web-ui-record-field">
            <span><em>*</em>目标环境</span>
            <input v-model="recordingConfig.environment" class="web-ui-record-input" />
          </label>
          <label class="web-ui-record-field is-full">
            <span><em>*</em>起始 URL</span>
            <input v-model="recordingConfig.startUrl" class="web-ui-record-input is-mono" placeholder="https://test.example.com" />
          </label>
          <div class="web-ui-record-field is-full">
            <span>浏览器</span>
            <div class="web-ui-record-browser-options">
              <button
                v-for="browser in ['Chrome (headed)', 'Firefox (headed)', 'Safari']"
                :key="browser"
                type="button"
                :class="{ 'is-active': recordingConfig.browser === browser }"
                @click="recordingConfig.browser = browser"
              >
                {{ browser }}
              </button>
            </div>
          </div>
          <section class="web-ui-record-ai-options">
            <h4>AI 辅助选项</h4>
            <label>
              <AppSwitch v-model="recordingConfig.autoCapture" label="自动采集页面元素" />
              <span><strong>自动采集页面元素</strong><small>录制过程中自动识别并采集页面元素，录制完成后同步到元素库</small></span>
            </label>
            <label>
              <AppSwitch v-model="recordingConfig.autoAssert" label="自动生成断言建议" />
              <span><strong>自动生成断言建议</strong><small>AI 根据页面状态变化推荐断言规则，在步骤确认页显示</small></span>
            </label>
          </section>
        </div>
        <footer>
          <button type="button" class="web-ui-record-config__cancel" @click="visible = false">取消</button>
          <button
            type="button"
            class="web-ui-record-config__start"
            :disabled="!props.recordingConfigValid || props.recordingDraftCreating"
            @click="emit('start')"
          >
            <i />开始录制
          </button>
        </footer>
      </main>
    </section>
  </div>
</template>

<style scoped>
.web-ui-record-config {
  position: fixed;
  z-index: 60;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: clip;
  overscroll-behavior: none;
}

.web-ui-record-config__mask {
  position: absolute;
  inset: 0;
  background: rgba(29, 33, 41, 0.5);
}

.web-ui-record-config__panel {
  position: relative;
  display: flex;
  width: 840px;
  min-height: 558px;
  height: 558px;
  max-height: 558px;
  max-width: calc(100vw - 48px);
  overflow: hidden;
  border-radius: 16px;
  background: #ffffff;
  box-shadow: 0 24px 64px rgba(0, 0, 0, 0.22);
}

.web-ui-record-config__intro {
  display: flex;
  width: 280px;
  flex: 0 0 auto;
  flex-direction: column;
  padding: 21px;
  background: #0f1923;
}

.web-ui-record-config__intro header {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 21px;
}

.web-ui-record-config__intro header span {
  width: 10px;
  height: 10px;
  border-radius: 999px;
  background: #f53f3f;
  animation: web-ui-record-pulse 1.1s ease-in-out infinite;
}

.web-ui-record-config__intro header strong {
  color: #e5eaf0;
  font-size: 13px;
  font-weight: 600;
}

.web-ui-record-config__intro p {
  margin: 0;
  color: #6b7d93;
  font-size: 12px;
  line-height: 20px;
}

.web-ui-record-config__tips {
  display: grid;
  gap: 12px;
  margin-top: 24px;
}

.web-ui-record-config__tips article {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 8px;
  background: #1a2635;
}

.web-ui-record-config__tips svg {
  width: 13px;
  height: 13px;
  flex: 0 0 auto;
  margin-top: 2px;
  color: #0fc6c2;
}

.web-ui-record-config__tips strong {
  display: block;
  color: #c5d3e0;
  font-size: 12px;
  font-weight: 600;
  line-height: 18px;
}

.web-ui-record-config__tips span {
  color: #6b7d93;
  font-size: 11px;
  line-height: 16.5px;
}

.web-ui-record-config__intro small {
  margin-top: auto;
  padding: 10px 12px;
  border: 1px solid rgba(255, 125, 0, 0.18);
  border-radius: 8px;
  background: #1a2635;
  color: #ff7d00;
  font-size: 11px;
  line-height: 16.5px;
}

.web-ui-record-config__form {
  display: flex;
  min-width: 0;
  min-height: 0;
  flex: 1;
  flex-direction: column;
}

.web-ui-record-config__form > header {
  display: flex;
  height: 53.5px;
  flex: 0 0 auto;
  align-items: center;
  justify-content: space-between;
  padding: 0 21px;
  border-bottom: 1px solid #e5e6eb;
}

.web-ui-record-config__form h3 {
  margin: 0;
  color: #1d2129;
  font-size: 15px;
  font-weight: 600;
  line-height: 23px;
}

.web-ui-record-config__form > header button {
  display: inline-flex;
  width: 24.5px;
  height: 24.5px;
  align-items: center;
  justify-content: center;
  border: 0;
  border-radius: 7px;
  background: transparent;
  color: #c9cdd4;
  cursor: pointer;
}

.web-ui-record-config__form > header button svg {
  width: 15px;
  height: 15px;
}

.web-ui-record-config__form > header button:hover {
  background: #f4f6fa;
}

.web-ui-record-config__fields {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  align-content: start;
  gap: 14px;
  min-height: 0;
  flex: 1;
  overflow: hidden;
  padding: 17.5px 21px;
}

.web-ui-record-field {
  display: grid;
  gap: 6px;
}

.web-ui-record-field.is-full,
.web-ui-record-ai-options {
  grid-column: 1 / -1;
}

.web-ui-record-field > span {
  color: #4e5969;
  font-size: 12px;
  font-weight: 500;
  line-height: 18px;
}

.web-ui-record-field em {
  margin-right: 2px;
  color: #f53f3f;
  font-style: normal;
}

.web-ui-record-input {
  box-sizing: border-box;
  width: 100%;
  height: 31.5px;
  min-height: 31.5px;
  padding: 0 11px;
  border: 1px solid #e5e6eb;
  border-radius: 7px;
  outline: 0;
  background: #ffffff;
  color: #1d2129;
  font:
    400 13px/19.5px Inter,
    'Noto Sans SC',
    sans-serif;
}

.web-ui-record-input::placeholder {
  color: rgba(29, 33, 41, 0.5);
}

.web-ui-record-input:focus {
  border-color: #0fc6c2;
  box-shadow: 0 0 0 2px rgba(15, 198, 194, 0.09);
}

.web-ui-record-input.is-mono {
  font-family: 'JetBrains Mono', monospace;
}

.web-ui-record-browser-options {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 7px;
}

.web-ui-record-browser-options button {
  height: 31.5px;
  border: 1px solid #e5e6eb;
  border-radius: 7px;
  background: #ffffff;
  color: #4e5969;
  cursor: pointer;
  font-size: 12px;
  font-weight: 500;
}

.web-ui-record-browser-options button.is-active {
  border-color: #0fc6c2;
  background: rgba(15, 198, 194, 0.03);
  color: #0fc6c2;
}

.web-ui-record-ai-options {
  display: grid;
  gap: 12px;
  padding: 14px;
  border-radius: 11px;
  background: #f7f8fa;
}

.web-ui-record-ai-options h4 {
  margin: 0;
  color: #86909c;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.08em;
}

.web-ui-record-ai-options label {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.web-ui-record-ai-options strong {
  display: block;
  color: #1d2129;
  font-size: 12px;
  font-weight: 500;
  line-height: 18px;
}

.web-ui-record-ai-options small {
  color: #86909c;
  font-size: 11px;
  line-height: 16.5px;
}

.web-ui-record-config__form footer {
  display: flex;
  justify-content: flex-end;
  gap: 7px;
  padding: 14px 21px;
  border-top: 1px solid #e5e6eb;
}

.web-ui-record-config__cancel {
  height: 28px;
  padding: 0 11px;
  border: 1px solid #e5e6eb;
  border-radius: 7px;
  background: #ffffff;
  color: #4e5969;
  cursor: pointer;
  font:
    500 13px/19.5px Inter,
    'Noto Sans SC',
    sans-serif;
}

.web-ui-record-config__cancel:hover {
  background: #f4f6fa;
}

.web-ui-record-config__start {
  display: inline-flex;
  height: 28px;
  align-items: center;
  gap: 8px;
  padding: 0 14px;
  border: 0;
  border-radius: 7px;
  background: #f53f3f;
  color: #ffffff;
  cursor: pointer;
  font-size: 13px;
  font-weight: 600;
  line-height: 20px;
}

.web-ui-record-config__start:hover:not(:disabled) {
  background: #e13a3a;
}

.web-ui-record-config__start:disabled {
  background: #c9cdd4;
  cursor: not-allowed;
}

.web-ui-record-config__start i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #ffffff;
}

@keyframes web-ui-record-pulse {
  0%,
  100% {
    opacity: 1;
  }
  50% {
    opacity: 0.42;
  }
}
</style>
