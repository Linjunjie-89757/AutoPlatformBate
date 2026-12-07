<script setup lang="ts">
import {
  Activity,
  Bug,
  CheckCircle,
  ChevronRight,
  ClipboardList,
  FileText,
  FlaskConical,
  Link2,
  Monitor,
  Play,
  Shield,
  Sparkles,
  Timer,
  TrendingUp,
  type LucideIcon,
} from '@lucide/vue'
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'

import { useSession } from '@/entities/session'

const palette = {
  primary: '#165DFF',
  success: '#00B42A',
  warning: '#FF7D00',
  danger: '#F53F3F',
  cyan: '#0FC6C2',
  purple: '#7816FF',
  border: '#E5E6EB',
  text1: '#1D2129',
  text2: '#4E5969',
  text3: '#86909C',
  text4: '#C9CDD4',
}

interface Plan {
  id: string
  no: string
  name: string
  version: string | null
  total: number
  passed: number
  failed: number
  blocked: number
  deadline: string
  urgent: boolean
  pending: boolean
  owner: string
}

interface Todo {
  id: string
  type: 'bug' | 'plan' | 'ai' | 'gate'
  pri: string | null
  title: string
  meta: string
  age: string
  urgent: boolean
  action: string
  nav: string
}

interface ActivityItem {
  actor: string
  action: string
  detail: string
  time: string
  color: string
}

const router = useRouter()
const { currentUser } = useSession()
const userName = computed(() => currentUser.value?.displayName || currentUser.value?.username || '超级管理员')
const greeting = computed(() => {
  const hour = new Date().getHours()
  return hour < 12 ? '早上好' : hour < 18 ? '下午好' : '晚上好'
})

const stats = [
  { value: '236', unit: '次', label: '今日执行', color: palette.primary },
  { value: '93.6', unit: '%', label: '通过率', color: palette.success, trend: true },
  { value: '2', unit: '个', label: '任务进行中', color: '#F59E0B' },
  { value: '8', unit: 'P0×2', label: '待处理缺陷', color: palette.danger },
  { value: '28', unit: '条', label: 'AI 待审用例', color: palette.purple },
]

const plans: Plan[] = [
  { id: 'P1', no: 'TP-001', name: 'v2.4.0 全量回归测试', version: 'v2.4.0', total: 80, passed: 58, failed: 4, blocked: 2, deadline: '今日 18:00', urgent: true, pending: false, owner: '李明' },
  { id: 'P2', no: 'TP-005', name: '风控规则引擎专项测试', version: null, total: 28, passed: 15, failed: 3, blocked: 1, deadline: '07/09', urgent: false, pending: false, owner: '陈伟' },
  { id: 'P3', no: 'TP-004', name: 'v2.3.5 发布验证', version: 'v2.3.5', total: 20, passed: 0, failed: 0, blocked: 0, deadline: '07/08', urgent: false, pending: true, owner: '张程远' },
]

const todos: Todo[] = [
  { id: 't1', type: 'bug', pri: 'P0', title: '密码找回验证码有效期判断错误', meta: 'BUG-142 · 已超 18 小时', age: '18h', urgent: true, action: '立即处理', nav: 'bugs' },
  { id: 't2', type: 'plan', pri: null, title: 'v2.3.5 发布验证 — 确认开始', meta: 'TP-004 · 计划明日发布', age: '2h', urgent: false, action: '开始计划', nav: 'testmgmt' },
  { id: 't3', type: 'ai', pri: null, title: '28 条 AI 生成用例待审核', meta: '风控规则引擎专项', age: '昨天', urgent: false, action: '去评审', nav: 'cases-ai-gen' },
  { id: 't4', type: 'bug', pri: 'P1', title: '商品超卖库存扣减并发问题', meta: 'BUG-143 · 等待修复方案', age: '1天', urgent: false, action: '查看', nav: 'bugs' },
  { id: 't5', type: 'gate', pri: null, title: 'v2.4.0 质量准出签字确认', meta: 'TP-001 · 全部指标达标', age: '今天', urgent: false, action: '确认', nav: 'testmgmt' },
]

const activities: ActivityItem[] = [
  { actor: '陈伟', action: '标记用例阻塞', detail: 'TC-006 订单批量取消操作', time: '10:40', color: '#FF9D3D' },
  { actor: '王芳', action: '新建缺陷', detail: 'BUG-143 商品超卖并发问题', time: '09:55', color: palette.danger },
  { actor: '系统', action: '定时任务触发', detail: 'v2.4.0 全量回归 · 自动启动', time: '09:00', color: palette.text4 },
  { actor: '李明', action: '标记用例通过', detail: 'TC-001 用户登录核心流程', time: '08:30', color: palette.success },
  { actor: '张程远', action: '创建测试计划', detail: 'TP-004 v2.3.5 发布验证', time: '08:10', color: palette.primary },
  { actor: '系统', action: '夜间任务完成', detail: '订单接口回归 · 92通过 6失败', time: '昨天', color: palette.text4 },
]

const scheduleItems = [
  { name: 'v2.4.0 回归截止', when: '今天', time: '18:00', urgent: true },
  { name: '每日报告推送', when: '今天', time: '18:30', urgent: false },
  { name: '订单接口全量回归', when: '明天', time: '02:00', urgent: false },
  { name: 'v2.3.5 发布验证会', when: '周四', time: '10:00', urgent: false },
]

const quickActions: Array<{ key: string; label: string; icon: LucideIcon; color: string; bg: string }> = [
  { key: 'cases-list', label: '用例中心', icon: FileText, color: palette.success, bg: '#E6FFF0' },
  { key: 'api', label: '接口自动化', icon: Link2, color: palette.warning, bg: '#FFF3E8' },
  { key: 'testmgmt', label: '测试管理', icon: FlaskConical, color: '#0EA5E9', bg: '#E0F5FE' },
  { key: 'bugs', label: '缺陷管理', icon: Bug, color: palette.danger, bg: '#FFECEC' },
  { key: 'webui', label: 'Web UI', icon: Monitor, color: palette.cyan, bg: '#E5F8FA' },
  { key: 'tasks', label: '任务中心', icon: Timer, color: '#F59E0B', bg: '#FFFBEB' },
  { key: 'reports', label: '报告中心', icon: ClipboardList, color: palette.purple, bg: '#F3EEFF' },
  { key: 'settings', label: '系统设置', icon: Shield, color: palette.text3, bg: '#F4F6FA' },
]

const quality = [
  { name: '订单中心', rate: 97, color: palette.primary },
  { name: '用户中心', rate: 91, color: '#00CC7A' },
  { name: '获客中心', rate: 100, color: palette.cyan },
  { name: '风控中心', rate: 68, color: '#FF9D3D' },
]
const activityTab = ref<'activity' | 'schedule'>('activity')

function navigateTo(key: string) {
  const routes: Record<string, string> = {
    api: '/automation/api/interfaces',
    bugs: '/bugs',
    reports: '/reports',
    testmgmt: '/automation/api/execution-suites',
    'cases-list': '/cases/manage',
    'cases-ai-gen': '/cases/ai-generate',
    webui: '/automation/web/cases',
    tasks: '/tasks',
    settings: '/config-center',
  }
  void router.push(routes[key] || '/')
}

function todoIcon(type: Todo['type']) {
  return { bug: Bug, plan: FlaskConical, ai: Sparkles, gate: CheckCircle }[type]
}

function todoColor(type: Todo['type']) {
  return { bug: palette.danger, plan: '#0D7A5F', ai: palette.purple, gate: palette.success }[type]
}

function todoBg(type: Todo['type']) {
  return { bug: '#FFECEC', plan: '#E3FFF5', ai: '#F3EEFF', gate: '#E6FFE8' }[type]
}
</script>

<template>
  <main class="dashboard-page">
    <section class="dashboard-page__hero" aria-label="工作台概览">
      <div class="dashboard-page__greeting">
        <span class="dashboard-page__eyebrow">工作台 · SUPER_ADMIN · 2026-07-07</span>
        <strong>{{ greeting }}，{{ userName }}</strong>
        <span>SUPER_ADMIN</span>
      </div>
      <span class="dashboard-page__divider" />
      <div class="dashboard-page__stats" aria-label="关键指标">
        <span v-for="stat in stats" :key="stat.label" class="dashboard-page__stat">
          <strong :style="{ color: stat.color }">{{ stat.value }}</strong>
          <small>{{ stat.unit }}</small>
          <span>{{ stat.label }}</span>
          <TrendingUp v-if="stat.trend" class="dashboard-page__trend-icon" />
        </span>
      </div>
      <div class="dashboard-page__quick-actions">
        <button v-for="action in [{ label: '执行任务', icon: Play, key: 'testmgmt' }, { label: '新建用例', icon: FileText, key: 'cases-list' }, { label: 'AI 生成', icon: Sparkles, key: 'cases-ai-gen' }, { label: '查看报告', icon: Activity, key: 'reports' }]" :key="action.label" type="button" @click="navigateTo(action.key)">
          <component :is="action.icon" />{{ action.label }}
        </button>
      </div>
    </section>

    <section class="dashboard-page__content">
      <div class="dashboard-page__left">
        <section class="dashboard-panel dashboard-panel--plans">
          <header class="dashboard-panel__header"><div><strong>进行中的测试计划</strong><small>{{ plans.length }} 个</small></div><button type="button" @click="navigateTo('testmgmt')">全部计划 <ChevronRight /></button></header>
          <div class="dashboard-plan-list">
            <article v-for="plan in plans" :key="plan.id" class="dashboard-plan" :class="{ 'is-pending': plan.pending }" :style="{ '--plan-accent': plan.urgent ? palette.danger : plan.pending ? palette.text4 : palette.success }">
              <div class="dashboard-plan__top"><div><span v-if="plan.urgent" class="dashboard-plan__badge is-danger">截止今日</span><span v-if="plan.pending" class="dashboard-plan__badge is-muted">待开始</span><span v-if="plan.version" class="dashboard-plan__badge is-green">{{ plan.version }}</span></div><strong v-if="!plan.pending" :style="{ color: plan.passed / Math.max(plan.passed + plan.failed + plan.blocked, 1) >= 0.85 ? palette.success : palette.warning }">{{ Math.round(plan.passed / Math.max(plan.passed + plan.failed + plan.blocked, 1) * 100) }}%<small>通过率</small></strong></div>
              <h3>{{ plan.name }}</h3><p>{{ plan.owner }} · {{ plan.no }} · 截止 {{ plan.deadline }}</p>
              <div class="dashboard-plan__bar"><span v-if="!plan.pending" :style="{ width: `${plan.passed / plan.total * 100}%`, background: palette.success }" /><span v-if="!plan.pending" :style="{ width: `${plan.failed / plan.total * 100}%`, background: palette.danger }" /><span v-if="!plan.pending" :style="{ width: `${plan.blocked / plan.total * 100}%`, background: palette.warning }" /></div>
              <div v-if="plan.pending" class="dashboard-plan__pending">{{ plan.total }} 条用例</div><div v-else class="dashboard-plan__legend"><span>● 通过 {{ plan.passed }}</span><span>● 失败 {{ plan.failed }}</span><span>● 阻塞 {{ plan.blocked }}</span><span>● 未执行 {{ plan.total - plan.passed - plan.failed - plan.blocked }}</span></div>
            </article>
          </div>
          <button class="dashboard-plan__new" type="button" @click="navigateTo('testmgmt')">▷ 新建测试计划</button>
        </section>
        <section class="dashboard-panel dashboard-panel--quick"><h2>快速导航</h2><div class="dashboard-quick-grid"><button v-for="action in quickActions" :key="action.key" type="button" @click="navigateTo(action.key)"><span :style="{ color: action.color, background: action.bg }"><component :is="action.icon" /></span>{{ action.label }}</button></div></section>
      </div>

      <section class="dashboard-panel dashboard-panel--todos">
        <header class="dashboard-panel__header"><div><strong>今日待办</strong><small>{{ todos.length }} 项 · 按优先级排序</small></div><span class="dashboard-p0">● P0 待处理</span></header>
        <div class="dashboard-todo-list"><article v-for="todo in todos" :key="todo.id" class="dashboard-todo" :class="{ 'is-urgent': todo.urgent }"><span class="dashboard-todo__icon" :style="{ color: todoColor(todo.type), background: todoBg(todo.type) }"><component :is="todoIcon(todo.type)" /></span><div class="dashboard-todo__body"><div><b v-if="todo.pri" :class="todo.pri === 'P0' ? 'is-p0' : 'is-p1'">{{ todo.pri }}</b><strong>{{ todo.title }}</strong></div><small>{{ todo.meta }}</small></div><div class="dashboard-todo__action"><small>{{ todo.age }}</small><button type="button" @click="navigateTo(todo.nav)">{{ todo.action }}</button></div></article></div>
      </section>

      <aside class="dashboard-page__right">
        <section class="dashboard-panel dashboard-panel--quality"><header class="dashboard-quality__header"><div><strong>质量趋势</strong><small>近 7 天通过率</small></div><div class="dashboard-quality__rate">93.6%<small>↗ 1.4%</small></div></header><div class="dashboard-chart"><svg viewBox="0 0 230 52" preserveAspectRatio="none"><path d="M0 28 C25 22,42 24,60 31 S92 22,115 19 S144 29,165 23 S195 17,230 22" fill="none" stroke="#00B42A" stroke-width="2" /><path d="M0 28 C25 22,42 24,60 31 S92 22,115 19 S144 29,165 23 S195 17,230 22 V52 H0 Z" fill="#00B42A18" /></svg></div><div class="dashboard-quality__labels"><span>07/02</span><span>07/03</span><span>07/04</span><span>07/05</span><span>07/07</span></div><div class="dashboard-quality__items"><div v-for="item in quality" :key="item.name"><span>{{ item.name }}<b :style="{ color: item.color }">{{ item.rate }}%</b></span><i><em :style="{ width: `${item.rate}%`, background: item.color }" /></i></div></div></section>
        <section class="dashboard-panel dashboard-panel--activity"><nav><button type="button" :class="{ active: activityTab === 'activity' }" @click="activityTab = 'activity'">团队动态</button><button type="button" :class="{ active: activityTab === 'schedule' }" @click="activityTab = 'schedule'">日程</button></nav><div v-if="activityTab === 'activity'" class="dashboard-activity-list"><article v-for="(item, index) in activities" :key="`${item.actor}-${item.time}`"><div class="dashboard-activity__rail"><span class="dashboard-activity__avatar" :style="{ color: item.color, background: `${item.color}15` }">{{ item.actor.slice(0, 1) }}</span><i v-if="index < activities.length - 1" /></div><div class="dashboard-activity__content"><div class="dashboard-activity__heading"><strong>{{ item.actor }}</strong><span>{{ item.action }}</span><time>{{ item.time }}</time></div><small>{{ item.detail }}</small></div></article></div><div v-else class="dashboard-schedule"><article v-for="item in scheduleItems" :key="`${item.when}-${item.time}`" class="dashboard-schedule__item" :class="{ 'is-urgent': item.urgent }"><div class="dashboard-schedule__when"><strong>{{ item.when }}</strong><span>{{ item.time }}</span></div><i /><div class="dashboard-schedule__content"><strong>{{ item.name }}</strong><small v-if="item.urgent">截止时间临近</small></div></article></div></section>
      </aside>
    </section>
  </main>
</template>

<style scoped>
.dashboard-page{display:flex;flex-direction:column;gap:10px;box-sizing:border-box;height:calc(100dvh - 42px);min-height:720px;overflow:hidden;padding:14px;background:#f4f6fa;color:#1d2129;font-family:var(--app-font-family)}
.dashboard-page__hero{display:flex;align-items:center;gap:24px;min-height:62px;padding:12px 20px;border-radius:16px;background:linear-gradient(135deg,#1d2129,#2d3748);color:#fff;overflow:hidden;font-variant-numeric:tabular-nums}
.dashboard-page__greeting{display:grid;grid-template-columns:max-content max-content;align-items:baseline;column-gap:5px;flex:0 1 400px;min-width:260px}.dashboard-page__greeting strong{font-size:16px;line-height:20px;font-weight:700;white-space:nowrap}.dashboard-page__greeting span:last-child{font-size:10px;line-height:20px;color:#ffffff85;white-space:nowrap}.dashboard-page__eyebrow{grid-column:1/-1;color:#ffffff73;font-family:var(--app-font-family-mono);font-size:9px;line-height:12px;letter-spacing:.5px;white-space:nowrap}.dashboard-page__divider{width:1px;height:28px;flex-shrink:0;background:#ffffff26}.dashboard-page__stats{display:flex;align-items:center;gap:24px;flex-shrink:0}.dashboard-page__stat{display:flex;align-items:baseline;gap:4px;white-space:nowrap}.dashboard-page__stat strong{font-size:22px;line-height:1;font-weight:800}.dashboard-page__stat small,.dashboard-page__stat span{font-size:10px;color:#ffffff8f}.dashboard-page__trend-icon{width:11px;height:11px;color:#00b42a}.dashboard-page__quick-actions{display:flex;gap:6px;flex-shrink:0;margin-left:auto}.dashboard-page__quick-actions button{display:flex;align-items:center;gap:4px;height:28px;padding:0 10px;border:1px solid #ffffff38;border-radius:8px;background:#ffffff1a;color:#fff;cursor:pointer;font-size:11px;font-weight:600;white-space:nowrap}.dashboard-page__quick-actions svg{width:11px;height:11px}
.dashboard-page__content{display:grid;grid-template-columns:380px minmax(0,1fr) 272px;gap:14px;flex:1;min-height:0;padding:0 10px 2px}.dashboard-page__left,.dashboard-page__right{display:flex;flex-direction:column;gap:14px;min-height:0}.dashboard-page__left{overflow-y:auto}.dashboard-page__right{overflow-y:auto}.dashboard-panel{overflow:hidden;border:1px solid #e5e6eb;border-radius:12px;background:#fff;box-shadow:0 1px 4px #0000000a}.dashboard-panel__header{display:flex;align-items:center;justify-content:space-between;padding:16px 20px 0}.dashboard-panel__header>div{display:flex;align-items:baseline;gap:6px}.dashboard-panel__header strong,.dashboard-panel--quick h2{font-size:13px;font-weight:700}.dashboard-panel__header small{color:#c9cdd4;font-size:11px}.dashboard-panel__header button{display:flex;align-items:center;gap:2px;border:0;background:none;color:#165dff;cursor:pointer;font-size:11px}.dashboard-panel__header button svg{width:10px;height:10px}.dashboard-panel--plans{flex-shrink:0}.dashboard-plan-list{padding:12px 0 0}.dashboard-plan{padding:12px 20px;border-top:1px solid #e5e6eb;border-left:3px solid var(--plan-accent);cursor:pointer}.dashboard-plan:first-child{border-top:0}.dashboard-plan__top{display:flex;align-items:flex-start;justify-content:space-between}.dashboard-plan__top>div{display:flex;gap:5px}.dashboard-plan__badge{padding:2px 6px;border-radius:3px;font-size:10px}.dashboard-plan__badge.is-danger{background:#ffe8e8;color:#f53f3f}.dashboard-plan__badge.is-green{background:#e8ffea;color:#00b42a}.dashboard-plan__top>strong{display:flex;flex-direction:column;align-items:flex-end;color:#00b42a;font-size:20px;line-height:1}.dashboard-plan__top>strong small{margin-top:3px;color:#c9cdd4;font-size:10px;font-weight:400}.dashboard-plan h3{margin:7px 0 3px;font-size:13px;line-height:18px}.dashboard-plan p{margin:0;color:#c9cdd4;font-size:11px;line-height:17px}.dashboard-plan__bar{display:flex;height:5px;margin-top:10px;border-radius:3px;background:#f0f2f5;overflow:hidden}.dashboard-plan__bar span{height:100%}.dashboard-plan__legend{display:flex;gap:8px;margin-top:7px;color:#86909c;font-size:10px}.dashboard-plan__legend span:first-child{color:#00b42a}.dashboard-plan__pending{margin-top:10px;color:#c9cdd4;text-align:right;font-size:10px}.dashboard-plan__new{display:block;width:calc(100% - 36px);height:29px;margin:10px auto 12px;border:1px dashed #8bb5ff;border-radius:7px;background:#fff;color:#165dff;cursor:pointer;font-size:11px}.dashboard-panel--quick{padding:16px 20px}.dashboard-panel--quick h2{margin:0 0 12px}.dashboard-quick-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:8px}.dashboard-quick-grid button{display:flex;flex-direction:column;align-items:center;gap:6px;padding:9px 4px;border:1px solid #e5e6eb;border-radius:9px;background:#fafbfe;color:#4e5969;cursor:pointer;font-size:11px}.dashboard-quick-grid button span{display:flex;align-items:center;justify-content:center;width:28px;height:28px;border-radius:7px}.dashboard-quick-grid svg{width:14px;height:14px}
.dashboard-panel--todos{display:flex;flex-direction:column;min-width:0;min-height:0}.dashboard-panel--todos .dashboard-panel__header{padding-bottom:14px;border-bottom:1px solid #e5e6eb}.dashboard-p0{padding:5px 10px;border:1px solid #f53f3f4d;border-radius:16px;background:#fff6f6;color:#f53f3f;font-size:11px}.dashboard-todo-list{display:flex;flex-direction:column;gap:6px;padding:10px 16px 14px;overflow-y:auto}.dashboard-todo{display:flex;align-items:center;gap:12px;padding:11px 14px;border:1px solid #e5e6eb;border-radius:10px;background:#fafbfe}.dashboard-todo.is-urgent{border-color:#f53f3f;background:#fff6f6}.dashboard-todo__icon{display:flex;align-items:center;justify-content:center;width:32px;height:32px;flex-shrink:0;border-radius:8px}.dashboard-todo__icon svg{width:14px;height:14px}.dashboard-todo__body{flex:1;min-width:0}.dashboard-todo__body>div{display:flex;align-items:center;gap:5px}.dashboard-todo__body b{padding:1px 5px;border-radius:3px;font-size:10px}.dashboard-todo__body b.is-p0{background:#ffe8e8;color:#f53f3f}.dashboard-todo__body b.is-p1{background:#fff3e8;color:#ff7d00}.dashboard-todo__body strong{overflow:hidden;font-size:13px;font-weight:500;text-overflow:ellipsis;white-space:nowrap}.dashboard-todo__body small{display:block;margin-top:3px;color:#86909c;font-size:11px}.dashboard-todo__action{display:flex;flex-direction:column;align-items:flex-end;gap:4px;flex-shrink:0}.dashboard-todo__action>small{color:#c9cdd4;font-size:10px}.dashboard-todo__action button{height:26px;padding:0 10px;border:1px solid #165dff35;border-radius:6px;background:#e8f3ff;color:#165dff;cursor:pointer;font-size:11px;font-weight:600}.dashboard-todo.is-urgent .dashboard-todo__action button{border-color:#f53f3f;background:#f53f3f;color:#fff}
.dashboard-panel--quality{padding:16px 20px 18px}.dashboard-quality__header{display:flex;align-items:flex-start;justify-content:space-between}.dashboard-quality__header strong{display:block;font-size:13px}.dashboard-quality__header small{display:block;margin-top:4px;color:#c9cdd4;font-size:11px}.dashboard-quality__rate{color:#00b42a;text-align:right;font-size:24px;font-weight:800;line-height:1}.dashboard-quality__rate small{margin-top:3px;color:#00b42a;font-size:10px;font-weight:600}.dashboard-chart{height:60px;margin-top:10px}.dashboard-chart svg{width:100%;height:100%}.dashboard-quality__labels{display:flex;justify-content:space-around;color:#c9cdd4;font-size:9px}.dashboard-quality__items{display:flex;flex-direction:column;gap:8px;margin-top:14px}.dashboard-quality__items>div>span{display:flex;justify-content:space-between;margin-bottom:4px;color:#4e5969;font-size:11px}.dashboard-quality__items b{font-size:11px}.dashboard-quality__items i{display:block;height:4px;border-radius:2px;background:#f0f2f5;overflow:hidden}.dashboard-quality__items em{display:block;height:100%;border-radius:inherit}.dashboard-panel--activity nav{display:flex;border-bottom:1px solid #e5e6eb}.dashboard-panel--activity nav button{flex:1;height:38px;border:0;border-bottom:2px solid transparent;background:transparent;color:#86909c;cursor:pointer;font-size:12px}.dashboard-panel--activity nav button.active{border-color:#165dff;color:#165dff;font-weight:600}.dashboard-activity-list{padding:12px 16px 14px}.dashboard-activity-list article{position:relative;display:flex;gap:10px;min-height:42px}.dashboard-activity__avatar{display:flex;align-items:center;justify-content:center;width:26px;height:26px;flex-shrink:0;border-radius:50%;font-size:11px;font-weight:700}.dashboard-activity-list article>div{flex:1;padding-top:3px;color:#4e5969;font-size:11px}.dashboard-activity-list article strong{color:#1d2129;font-size:12px}.dashboard-activity-list article small{display:block;margin-top:1px;color:#86909c;font-size:11px}.dashboard-activity-list article time{color:#c9cdd4;font-size:10px}.dashboard-activity-list article>i{position:absolute;top:29px;left:13px;width:1px;height:14px;background:#e5e6eb}.dashboard-schedule{display:flex;flex-direction:column;gap:6px;padding:12px 16px 14px}.dashboard-schedule p{display:grid;grid-template-columns:38px 42px 1fr;gap:5px;margin:0;padding:8px 10px;border:1px solid #e5e6eb;border-radius:8px;background:#fafbfe;color:#165dff;font-size:10px}.dashboard-schedule p span{color:#1d2129;font-size:11px}
.dashboard-activity-list article{position:static;min-height:0}.dashboard-activity-list article>.dashboard-activity__rail{flex:0 0 auto}
.dashboard-activity-list{padding:12px 0 14px}.dashboard-activity-list article{display:flex;gap:10px;margin:0;padding:0 16px 13px;border-radius:7px;cursor:default}.dashboard-activity-list article:last-child{padding-bottom:0}.dashboard-activity-list article:hover{background:#f7f8fb}.dashboard-activity-list article>.dashboard-activity__rail{display:flex;flex-direction:column;align-items:center;flex-shrink:0;padding-top:0}.dashboard-activity__avatar{display:flex;align-items:center;justify-content:center;width:26px;height:26px;flex-shrink:0;border-radius:50%;font-size:11px;font-weight:700}.dashboard-activity__rail>i{width:1px;flex:1;min-height:6px;margin-top:3px;background:#e5e6eb}.dashboard-activity-list article>.dashboard-activity__content{flex:1;min-width:0;padding-top:3px;color:#4e5969;font-size:11px}.dashboard-activity__heading{display:flex;align-items:baseline;gap:4px;flex-wrap:wrap}.dashboard-activity__heading strong{color:#1d2129;font-size:12px;font-weight:600}.dashboard-activity__heading span{color:#4e5969;font-size:11px}.dashboard-activity__heading time{margin-left:auto;color:#c9cdd4;font-size:10px;white-space:nowrap}.dashboard-activity__content small{display:block;margin-top:1px;color:#86909c;font-size:11px}.dashboard-schedule{display:flex;flex-direction:column;gap:6px;padding:12px 16px 14px}.dashboard-schedule__item{display:flex;align-items:center;gap:10px;padding:8px 10px;border:1px solid #e5e6eb;border-radius:8px;background:#f9fafc;cursor:default}.dashboard-schedule__item:hover{background:#f0f2f7}.dashboard-schedule__item.is-urgent{border-color:#f53f3f35;background:#fff6f6}.dashboard-schedule__item.is-urgent:hover{background:#fff0f0}.dashboard-schedule__when{flex-shrink:0;text-align:center;line-height:1.3}.dashboard-schedule__when strong,.dashboard-schedule__when span{display:block;font-size:10px}.dashboard-schedule__when strong{color:#165dff}.dashboard-schedule__when span{margin-top:1px;color:#86909c}.dashboard-schedule__item.is-urgent .dashboard-schedule__when strong,.dashboard-schedule__item.is-urgent .dashboard-schedule__when span{color:#f53f3f}.dashboard-schedule__item>i{width:1px;height:24px;flex-shrink:0;background:#e5e6eb}.dashboard-schedule__item.is-urgent>i{background:#f53f3f30}.dashboard-schedule__content{flex:1;min-width:0}.dashboard-schedule__content strong{display:block;overflow:hidden;color:#1d2129;font-size:12px;font-weight:500;text-overflow:ellipsis;white-space:nowrap}.dashboard-schedule__content small{display:block;margin-top:1px;color:#f53f3f;font-size:10px}
@media (max-width:1280px){.dashboard-page{height:auto;overflow:visible}.dashboard-page__hero{flex-wrap:wrap}.dashboard-page__stats{order:3;width:100%;flex-basis:100%;flex-wrap:wrap}.dashboard-page__content{grid-template-columns:minmax(0,1fr)}.dashboard-page__right{display:grid;grid-template-columns:repeat(2,minmax(0,1fr))}.dashboard-page__left{overflow:visible}}
@media (max-width:760px){.dashboard-page__hero{align-items:flex-start;flex-direction:column}.dashboard-page__divider{display:none}.dashboard-page__quick-actions,.dashboard-page__stats,.dashboard-page__right{width:100%;display:grid;grid-template-columns:repeat(2,minmax(0,1fr));margin-left:0}.dashboard-page__content{padding:0}.dashboard-quick-grid{grid-template-columns:repeat(2,minmax(0,1fr))}}
</style>
