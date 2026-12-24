<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { getStreamProxyPlayUrlsApi, getStreamPushPlayUrlsApi } from '@/api/media'
import { useToastStore } from '@/stores/toast'
import type { StreamPlayUrl } from '@/types/api'
import BaseIcon from '@/components/aura/BaseIcon.vue'
import GbPlayer from '@/features/gb/GbPlayer.vue'

export type StreamPlayKind = 'proxy' | 'push'

const props = withDefaults(
  defineProps<{
    kind: StreamPlayKind
    target: { id: string; app: string; stream: string }
    /** 独立面板模式显示标题栏 */
    showHeader?: boolean
  }>(),
  { showHeader: false },
)

const emit = defineEmits<{ close: [] }>()

const toast = useToastStore()

const loading = ref(false)
const failed = ref(false)
const info = ref<StreamPlayUrl | null>(null)
let loadSequence = 0

const title = computed(() => `${props.target.app}/${props.target.stream}`)

const toWss = (url?: string) =>
  url && window.location.protocol === 'https:' ? url.replace(/^ws:\/\//, 'wss://') : url

const urls = computed(() => {
  const u = info.value
  if (!u || failed.value) return []
  return [
    { label: 'WS-FLV', url: toWss(u.wsFlvUrl) },
    { label: 'HTTP-FLV', url: u.flvUrl },
    { label: 'HLS', url: u.hlsUrl },
    { label: 'WebRTC', url: u.rtcUrl },
  ].filter((x): x is { label: string; url: string } => !!x.url)
})

/** jessibuca 播放地址：优先 WS-FLV，退化为 HTTP-FLV */
const playUrl = computed(() => {
  const u = info.value
  if (!u || failed.value) return ''
  return toWss(u.wsFlvUrl) || u.flvUrl || ''
})

async function loadUrls() {
  const sequence = ++loadSequence
  loading.value = true
  failed.value = false
  info.value = null
  try {
    const res =
      props.kind === 'proxy'
        ? await getStreamProxyPlayUrlsApi(props.target.id)
        : await getStreamPushPlayUrlsApi(props.target.id)
    if (sequence === loadSequence) info.value = res.data
  } catch {
    if (sequence === loadSequence) failed.value = true
  } finally {
    if (sequence === loadSequence) loading.value = false
  }
}

function onPlaybackFailure() {
  failed.value = true
}

watch(() => props.target.id, loadUrls, { immediate: true })

onBeforeUnmount(() => {
  loadSequence++
})

async function copy(text: string) {
  try {
    await navigator.clipboard.writeText(text)
    toast.success('已复制到剪贴板')
  } catch {
    toast.warning('复制失败', '请手动选择文本复制。')
  }
}
</script>

<template>
  <div class="play-panel">
    <div v-if="showHeader" class="play-panel__head">
      <span class="play-panel__title">实时画面</span>
      <span class="play-panel__target" :title="title">{{ title }}</span>
      <el-button text size="small" title="关闭" aria-label="关闭播放" @click="emit('close')">
        <BaseIcon name="close" :size="14" />
      </el-button>
    </div>

    <div class="play-panel__stage">
      <GbPlayer
        v-if="playUrl"
        :src="playUrl"
        :video-buffer="0.2"
        @error="onPlaybackFailure"
        @timeout="onPlaybackFailure"
        @stream-end="onPlaybackFailure"
      />
      <div v-else class="play-panel__empty">
        <BaseIcon v-if="loading" name="refresh" :size="20" class="play-spin" />
        <span>
          {{
            loading
              ? '正在获取播放地址…'
              : failed
                ? '播放失败，请重新获取地址'
                : '未获取到可用的播放地址'
          }}
        </span>
        <button
          v-if="failed && !loading"
          type="button"
          class="play-panel__retry"
          @click="loadUrls"
        >
          重新获取地址
        </button>
      </div>
    </div>

    <div v-if="urls.length" class="play-panel__urls">
      <div v-for="item in urls" :key="item.label" class="play-url">
        <span class="play-url__label">{{ item.label }}</span>
        <code class="play-url__value" :title="item.url">{{ item.url }}</code>
        <el-button
          text
          size="small"
          class="play-url__copy"
          :title="`复制 ${item.label}`"
          :aria-label="`复制 ${item.label} 地址`"
          @click="copy(item.url)"
        >
          <BaseIcon name="copy" :size="14" />
        </el-button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.play-panel {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-width: 0;
}

.play-panel__head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.play-panel__title {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-1);
}

.play-panel__target {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  color: var(--text-3);
}

.play-panel__stage {
  aspect-ratio: 16 / 9;
  overflow: hidden;
  border-radius: var(--radius-sm);
  background: #000;
}

.play-panel__empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  height: 100%;
  font-size: 12.5px;
  color: rgba(255, 255, 255, 0.65);
}

.play-panel__retry {
  padding: 4px 12px;
  border: 1px solid rgba(255, 255, 255, 0.25);
  border-radius: var(--radius-xs);
  background: transparent;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.85);
  cursor: pointer;
}

.play-panel__retry:hover {
  background: rgba(255, 255, 255, 0.12);
}

.play-panel__urls {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.play-url {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  padding: 4px 6px 4px 10px;
  border: 1px solid var(--border-soft);
  border-radius: var(--radius-xs);
  background: var(--surface-2);
}

.play-url__label {
  flex-shrink: 0;
  width: 60px;
  font-size: 11.5px;
  color: var(--text-3);
}

.play-url__value {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  color: var(--text-1);
}

.play-url__copy {
  flex-shrink: 0;
}

.play-spin {
  animation: play-spin 1s linear infinite;
}

@keyframes play-spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
