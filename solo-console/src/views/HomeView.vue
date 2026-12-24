<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import {
  getHomeMediaServersApi,
  getHomeOverviewApi,
  getHomeStreamStatsDetailApi,
  getHomeStreamStatsSummaryApi,
} from '@/api/home'
import { useAuthStore } from '@/stores/auth'
import type {
  HomeOverview,
  MediaServer,
  MediaServerStreamStatsSummary,
  StreamStatsGbItem,
  StreamStatsOnvifItem,
  StreamStatsProxyItem,
  StreamStatsPushItem,
  StreamStatsTabKey,
} from '@/types/api'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import BaseTable from '@/components/aura/BaseTable.vue'
import ToggleSwitch from '@/components/aura/ToggleSwitch.vue'

const REFRESH_INTERVAL = 5000

const router = useRouter()
const auth = useAuthStore()

const overview = ref<HomeOverview>({
  gbDeviceTotal: 0,
  gbDeviceOnline: 0,
  gbChannelTotal: 0,
  gbChannelOnline: 0,
  onvifDeviceTotal: 0,
  onvifDeviceOnline: 0,
  mediaServerTotal: 0,
  mediaServerOnline: 0,
})

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const displayName = computed(() => auth.user?.nickname || auth.user?.username || '管理员')

const todayText = computed(() => {
  const d = new Date()
  const weekdays = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六']
  return `${d.getFullYear()}年${d.getMonth() + 1}月${d.getDate()}日 ${weekdays[d.getDay()]}`
})

const overviewCards = computed(() => {
  const o = overview.value
  return [
    {
      label: '国标设备',
      online: o.gbDeviceOnline,
      total: o.gbDeviceTotal,
      icon: 'IconDevices',
      tone: 'indigo',
      path: '/gb28181/device',
    },
    {
      label: '国标通道',
      online: o.gbChannelOnline,
      total: o.gbChannelTotal,
      icon: 'IconVideo',
      tone: 'sky',
      path: '/gb28181/device-channel',
    },
    {
      label: 'ONVIF 设备',
      online: o.onvifDeviceOnline,
      total: o.onvifDeviceTotal,
      icon: 'IconDeviceCctv',
      tone: 'violet',
      path: '/onvif/device',
    },
    {
      label: '媒体节点',
      online: o.mediaServerOnline,
      total: o.mediaServerTotal,
      icon: 'database',
      tone: 'teal',
      path: '/media/server',
    },
  ]
})

/* ------------------------------------------------------------------ */
/* 媒体节点流统计                                                      */
/* ------------------------------------------------------------------ */
const servers = ref<MediaServer[]>([])
const serversLoaded = ref(false)
const serverId = ref('')
const realtime = ref(true)
const activeTab = ref<StreamStatsTabKey>('gb')
const summary = ref<MediaServerStreamStatsSummary | null>(null)

const gbSessions = ref<StreamStatsGbItem[]>([])
const pushItems = ref<StreamStatsPushItem[]>([])
const proxyItems = ref<StreamStatsProxyItem[]>([])
const onvifSessions = ref<StreamStatsOnvifItem[]>([])

const tabLoading = ref<Record<StreamStatsTabKey, boolean>>({
  gb: false,
  push: false,
  proxy: false,
  onvif: false,
})
const tabLoaded = ref<Record<StreamStatsTabKey, boolean>>({
  gb: false,
  push: false,
  proxy: false,
  onvif: false,
})

const lastRefreshAt = ref<Date | null>(null)
let timer: ReturnType<typeof setInterval> | null = null
let silent = false

const kpis = computed(() => {
  const s = summary.value
  if (!s) return []
  return [
    { label: '国标流', value: s.gbStreamCount },
    { label: '推流数', value: s.pushStreamCount },
    { label: '拉流数', value: s.proxyStreamCount },
    { label: 'ONVIF 流', value: s.onvifStreamCount },
    { label: '总数', value: s.total, highlight: true },
  ]
})

const tabs = computed(() => {
  const s = summary.value
  return [
    { key: 'gb' as const, label: '国标会话', count: s?.gbStreamCount ?? 0 },
    { key: 'push' as const, label: '推流', count: s?.pushStreamCount ?? 0 },
    { key: 'proxy' as const, label: '拉流代理', count: s?.proxyStreamCount ?? 0 },
    { key: 'onvif' as const, label: 'ONVIF 会话', count: s?.onvifStreamCount ?? 0 },
  ]
})

const gbRows = computed(() => gbSessions.value.map((item) => ({ ...item, id: item.streamId })))
const pushRows = computed(() =>
  pushItems.value.map((item) => ({ ...item, id: `${item.app}/${item.stream}` })),
)
const proxyRows = computed(() =>
  proxyItems.value.map((item) => ({ ...item, id: `${item.app}/${item.stream}` })),
)
const onvifRows = computed(() =>
  onvifSessions.value.map((item) => ({ ...item, id: item.streamId })),
)

const gbColumns = [
  { key: 'streamId', label: 'streamId' },
  { key: 'sessionType', label: '类型' },
  { key: 'status', label: '状态' },
  { key: 'startTime', label: '开始时间' },
]
const pushColumns = [
  { key: 'app', label: 'app' },
  { key: 'stream', label: 'stream' },
  { key: 'originType', label: '协议' },
  { key: 'pushTime', label: '推流开始时间' },
]
const proxyColumns = [
  { key: 'app', label: 'app' },
  { key: 'stream', label: 'stream' },
  { key: 'srcUrl', label: '源地址' },
  { key: 'status', label: '状态' },
]
const onvifColumns = [
  { key: 'streamId', label: 'streamId' },
  { key: 'deviceId', label: '设备 ID' },
  { key: 'proxyKey', label: 'proxyKey' },
  { key: 'startTime', label: '开始时间' },
]

async function loadSummary(id: string) {
  try {
    const res = await getHomeStreamStatsSummaryApi(id)
    summary.value = res.data
  } catch (e) {
    if (!silent) console.warn('[流统计] summary 加载失败', e)
  }
}

async function loadTab(key: StreamStatsTabKey, force = false) {
  if (!summary.value) return
  if (!force && (tabLoaded.value[key] || tabLoading.value[key])) return
  tabLoading.value[key] = true
  try {
    const id = summary.value.serverId
    if (key === 'gb') {
      gbSessions.value = (await getHomeStreamStatsDetailApi<StreamStatsGbItem>(id, 'gb')).data
    } else if (key === 'push') {
      pushItems.value = (await getHomeStreamStatsDetailApi<StreamStatsPushItem>(id, 'push')).data
    } else if (key === 'proxy') {
      proxyItems.value = (await getHomeStreamStatsDetailApi<StreamStatsProxyItem>(id, 'proxy')).data
    } else {
      onvifSessions.value = (
        await getHomeStreamStatsDetailApi<StreamStatsOnvifItem>(id, 'onvif')
      ).data
    }
    tabLoaded.value[key] = true
  } catch (e) {
    if (!silent) console.warn(`[流统计] ${key} 明细加载失败`, e)
  } finally {
    tabLoading.value[key] = false
  }
}

async function refreshAll() {
  if (!summary.value) return
  const wasSilent = silent
  silent = true
  try {
    await loadSummary(summary.value.serverId)
    if (summary.value) await loadTab(activeTab.value, true)
  } finally {
    silent = wasSilent
  }
  lastRefreshAt.value = new Date()
}

async function manualRefresh() {
  if (!serverId.value) {
    await loadServers()
    return
  }
  await Promise.all([loadOverview(), refreshAll()])
}

function startTimer() {
  if (timer) return
  timer = setInterval(() => void refreshAll(), REFRESH_INTERVAL)
}

function stopTimer() {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
}

async function loadOverview() {
  try {
    overview.value = (await getHomeOverviewApi()).data
  } catch {
    // 统计失败不阻塞页面
  }
}

async function loadServers() {
  try {
    servers.value = (await getHomeMediaServersApi()).data
    const preferred = servers.value.find((s) => s.status === 1) ?? servers.value[0]
    if (preferred) serverId.value = preferred.serverId
  } catch {
    // 节点列表加载失败留空态
  } finally {
    serversLoaded.value = true
  }
}

watch(serverId, async (id) => {
  if (!id) return
  summary.value = null
  activeTab.value = 'gb'
  gbSessions.value = []
  pushItems.value = []
  proxyItems.value = []
  onvifSessions.value = []
  tabLoaded.value = { gb: false, push: false, proxy: false, onvif: false }
  await loadSummary(id)
  if (summary.value) {
    lastRefreshAt.value = new Date()
    await loadTab('gb')
  }
})

watch(activeTab, (key) => {
  void loadTab(key)
})

watch(realtime, (on) => {
  if (on) startTimer()
  else stopTimer()
})

function formatTime(d: Date) {
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

onMounted(async () => {
  void loadOverview()
  await loadServers()
  if (realtime.value) startTimer()
})

onBeforeUnmount(stopTimer)
</script>

<template>
  <div class="page dashboard">
    <!-- 欢迎卡片 -->
    <section class="welcome card">
      <div class="welcome__text">
        <h1 class="welcome__title">{{ greeting }}，{{ displayName }}</h1>
        <p class="welcome__desc">
          {{ todayText }}。当前国标设备在线 {{ overview.gbDeviceOnline }} / {{ overview.gbDeviceTotal }}，
          ONVIF 设备在线 {{ overview.onvifDeviceOnline }} / {{ overview.onvifDeviceTotal }}，媒体节点在线
          {{ overview.mediaServerOnline }} / {{ overview.mediaServerTotal }}。
        </p>
      </div>
      <div class="welcome__actions">
        <el-button @click="router.push('/gb28181/device')">设备管理</el-button>
        <el-button type="primary" @click="manualRefresh">
          <template #icon><BaseIcon name="refresh" :size="15" /></template>
          刷新概览
        </el-button>
      </div>
    </section>

    <!-- 接入概览 -->
    <section class="stats" aria-label="接入概览">
      <article
        v-for="item in overviewCards"
        :key="item.label"
        class="stat card stat--link"
        role="button"
        tabindex="0"
        @click="router.push(item.path)"
        @keydown.enter="router.push(item.path)"
      >
        <div class="stat__head">
          <span class="stat__label">{{ item.label }}</span>
          <span class="stat__icon" :class="`tone-${item.tone}`">
            <BaseIcon :name="item.icon" :size="18" />
          </span>
        </div>
        <div class="stat__value">
          <strong :class="{ 'is-online': item.online > 0 }">{{ item.online }}</strong>
          <span>/ {{ item.total }}</span>
        </div>
        <div class="stat__foot">
          <span class="stat__trend" :class="{ 'is-down': item.online === 0 && item.total > 0 }">
            <BaseIcon name="activity" :size="13" />
            在线 {{ item.online }}
          </span>
          <span class="stat__hint">总数 {{ item.total }}</span>
        </div>
      </article>
    </section>

    <!-- 媒体节点流统计 -->
    <section class="panel card stats-panel">
      <header class="panel__head">
        <h2 class="panel__title">媒体节点流统计</h2>

        <el-select
          v-if="servers.length > 1"
          v-model="serverId"
          class="panel__select"
          placeholder="选择节点"
          aria-label="选择媒体节点"
          filterable
        >
          <el-option
            v-for="s in servers"
            :key="s.serverId"
            :label="`${s.name || s.serverId}（${s.hostIp}:${s.httpPort}）`"
            :value="s.serverId"
          />
        </el-select>

        <template v-if="summary">
          <span v-if="servers.length <= 1" class="panel__server">
            {{ summary.serverName || summary.serverId }}
          </span>
          <span
            class="tag-pill"
            :class="summary.status === 1 ? 'tag-pill--success' : 'tag-pill--muted'"
          >
            {{ summary.status === 1 ? '在线' : '离线' }}
          </span>
          <span class="panel__addr">{{ summary.hostIp }}:{{ summary.httpPort }}</span>
        </template>

        <div class="panel__spacer" />

        <div class="panel__realtime">
          <ToggleSwitch v-model="realtime" label="实时刷新" />
          <span>实时</span>
        </div>
        <span v-if="lastRefreshAt" class="panel__time">{{ formatTime(lastRefreshAt) }}</span>
        <el-button plain type="primary" size="small" @click="manualRefresh">
          <template #icon><BaseIcon name="refresh" :size="14" /></template>
          刷新
        </el-button>
      </header>

      <div v-if="summary" class="stats-panel__body">
        <!-- KPI -->
        <div class="kpi-row">
          <div
            v-for="kpi in kpis"
            :key="kpi.label"
            class="kpi"
            :class="{ 'kpi--highlight': kpi.highlight }"
          >
            <strong class="kpi__value">{{ kpi.value }}</strong>
            <span class="kpi__label">{{ kpi.label }}</span>
          </div>
        </div>

        <!-- 明细页签 -->
        <el-tabs v-model="activeTab" class="stats-tabs">
          <el-tab-pane
            v-for="tab in tabs"
            :key="tab.key"
            :label="`${tab.label} (${tab.count})`"
            :name="tab.key"
            lazy
          >
            <div class="stats-table">
              <BaseTable
                v-if="tab.key === 'gb'"
                embedded
                row-key="id"
                :rows="gbRows"
                :columns="gbColumns"
                :loading="tabLoading.gb"
                :finished="true"
              >
                <template #streamId="{ row }">
                  <span class="cell-mono" :title="row.streamId">{{ row.streamId }}</span>
                </template>
                <template #sessionType="{ row }">
                  <span
                    class="tag-pill"
                    :class="row.sessionType === 'PLAYBACK' ? 'tag-pill--info' : 'tag-pill--muted'"
                  >
                    {{ row.sessionType || '—' }}
                  </span>
                </template>
                <template #status="{ row }">
                  <span
                    class="tag-pill"
                    :class="row.status === 'READY' ? 'tag-pill--success' : 'tag-pill--muted'"
                  >
                    {{ row.status || '—' }}
                  </span>
                </template>
                <template #startTime="{ row }">
                  <span class="cell-mono">{{ row.startTime || '—' }}</span>
                </template>
                <template #empty>
                  <span class="table-empty">无国标会话</span>
                </template>
              </BaseTable>

              <BaseTable
                v-else-if="tab.key === 'push'"
                embedded
                row-key="id"
                :rows="pushRows"
                :columns="pushColumns"
                :loading="tabLoading.push"
                :finished="true"
              >
                <template #app="{ row }">
                  <span class="cell-mono">{{ row.app }}</span>
                </template>
                <template #stream="{ row }">
                  <span class="cell-mono">{{ row.stream }}</span>
                </template>
                <template #originType="{ row }">
                  <span class="cell-muted">{{ row.originType || '—' }}</span>
                </template>
                <template #pushTime="{ row }">
                  <span class="cell-mono">{{ row.pushTime || '—' }}</span>
                </template>
                <template #empty>
                  <span class="table-empty">无第三方推流</span>
                </template>
              </BaseTable>

              <BaseTable
                v-else-if="tab.key === 'proxy'"
                embedded
                row-key="id"
                :rows="proxyRows"
                :columns="proxyColumns"
                :loading="tabLoading.proxy"
                :finished="true"
              >
                <template #app="{ row }">
                  <span class="cell-mono">{{ row.app }}</span>
                </template>
                <template #stream="{ row }">
                  <span class="cell-mono">{{ row.stream }}</span>
                </template>
                <template #srcUrl="{ row }">
                  <span class="cell-mono" :title="row.srcUrl">{{ row.srcUrl }}</span>
                </template>
                <template #status="{ row }">
                  <span
                    class="tag-pill"
                    :class="row.status === 1 ? 'tag-pill--success' : 'tag-pill--muted'"
                  >
                    {{ row.status === 1 ? '运行中' : '未启动' }}
                  </span>
                </template>
                <template #empty>
                  <span class="table-empty">无拉流代理</span>
                </template>
              </BaseTable>

              <BaseTable
                v-else
                embedded
                row-key="id"
                :rows="onvifRows"
                :columns="onvifColumns"
                :loading="tabLoading.onvif"
                :finished="true"
              >
                <template #streamId="{ row }">
                  <span class="cell-mono" :title="row.streamId">{{ row.streamId }}</span>
                </template>
                <template #deviceId="{ row }">
                  <span class="cell-mono">{{ row.deviceId ?? '—' }}</span>
                </template>
                <template #proxyKey="{ row }">
                  <span class="cell-mono">{{ row.proxyKey || '—' }}</span>
                </template>
                <template #startTime="{ row }">
                  <span class="cell-mono">{{ row.startTime || '—' }}</span>
                </template>
                <template #empty>
                  <span class="table-empty">无 ONVIF 会话</span>
                </template>
              </BaseTable>
            </div>
          </el-tab-pane>
        </el-tabs>
      </div>

      <div v-else-if="serversLoaded && servers.length === 0" class="panel__empty">
        <BaseIcon name="database" :size="22" />
        <span>还未配置媒体节点</span>
        <el-button plain type="primary" size="small" @click="router.push('/media/server')">
          前往节点管理
        </el-button>
      </div>
      <div v-else class="panel__empty">
        <BaseIcon name="refresh" :size="20" class="is-spinning" />
        <span>正在加载流统计…</span>
      </div>
    </section>
  </div>
</template>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

/* ---------- 欢迎卡片 ---------- */
.welcome {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px 24px;
  flex-wrap: wrap;
  padding: 16px 20px;
}

.welcome__text {
  min-width: 0;
}

.welcome__title {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
  color: var(--text-1);
  line-height: 1.4;
}

.welcome__desc {
  margin: 4px 0 0;
  font-size: 13px;
  line-height: 1.6;
  color: var(--text-3);
}

.welcome__actions {
  display: flex;
  align-items: center;
  flex-shrink: 0;
}

/* ---------- 指标卡 ---------- */
.stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.stat {
  padding: 16px;
}

.stat--link {
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease;
}

.stat--link:hover {
  border-color: rgba(var(--primary-rgb), 0.4);
  background: var(--primary-softer);
}

.stat__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.stat__label {
  font-size: 13px;
  color: var(--text-2);
}

.stat__icon {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: var(--radius-sm);
  color: var(--tone);
  background: var(--tone-soft);
}

.stat__value {
  display: flex;
  align-items: baseline;
  gap: 5px;
  margin-top: 6px;
  color: var(--text-3);
  font-size: 14px;
  font-variant-numeric: tabular-nums;
}

.stat__value strong {
  font-size: 26px;
  font-weight: 600;
  line-height: 1.25;
  color: var(--text-1);
}

.stat__value strong.is-online {
  color: var(--success);
}

.stat__foot {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 8px;
  font-size: 12px;
}

.stat__trend {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: var(--success);
  font-weight: 500;
}

.stat__trend.is-down {
  color: var(--text-3);
}

.stat__hint {
  color: var(--text-3);
}

/* ---------- 流统计面板 ---------- */
.panel {
  min-width: 0;
  padding: 16px 20px 20px;
}

.panel__head {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  min-height: 32px;
}

.panel__title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: var(--text-1);
}

.panel__select {
  width: 240px;
}

.panel__server {
  font-size: 13px;
  font-weight: 500;
  color: var(--text-1);
}

.panel__addr {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  color: var(--text-3);
}

.panel__spacer {
  flex: 1;
}

.panel__realtime {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: var(--text-3);
}

.panel__time {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  color: var(--text-3);
}

.stats-panel__body {
  margin-top: 14px;
}

.kpi-row {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 8px;
}

.kpi {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  padding: 10px 8px;
  border: 1px solid var(--border-soft);
  border-radius: var(--radius-sm);
  background: var(--surface-2);
}

.kpi--highlight {
  border-color: rgba(var(--primary-rgb), 0.4);
  background: var(--primary-softer);
}

.kpi__value {
  font-size: 20px;
  font-weight: 600;
  line-height: 1.2;
  color: var(--text-1);
  font-variant-numeric: tabular-nums;
}

.kpi__label {
  font-size: 12px;
  color: var(--text-3);
}

.stats-tabs {
  margin-top: 12px;
}

.stats-tabs :deep(.el-tabs__header) {
  margin-bottom: 8px;
}

.stats-table {
  display: flex;
  flex-direction: column;
  height: 280px;
  border: 1px solid var(--border-soft);
  border-radius: var(--radius-sm);
  overflow: hidden;
}

.table-empty {
  display: block;
  padding: 24px 0;
  font-size: 13px;
  color: var(--text-3);
}

.panel__empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding: 40px 0;
  font-size: 13px;
  color: var(--text-3);
}

.cell-mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12.5px;
  color: var(--text-2);
  white-space: nowrap;
}

.cell-muted {
  font-size: 12.5px;
  color: var(--text-3);
  white-space: nowrap;
}

.is-spinning {
  animation: home-spin 1s linear infinite;
}

@keyframes home-spin {
  to {
    transform: rotate(360deg);
  }
}

@media (max-width: 1180px) {
  .stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .kpi-row {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 720px) {
  .stats {
    grid-template-columns: minmax(0, 1fr);
  }

  .kpi-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
