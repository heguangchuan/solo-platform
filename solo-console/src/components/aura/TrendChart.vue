<script setup lang="ts">
import { computed, ref, useId, watch } from 'vue'

interface TrendPoint {
  label: string
  value: number
}

const props = withDefaults(
  defineProps<{
    points?: TrendPoint[]
    height?: number
    accent?: string
  }>(),
  { points: () => [], height: 268, accent: 'var(--primary)' },
)

const W = 760
const H = 260
const PAD = { top: 18, right: 18, bottom: 34, left: 48 }
const plotW = W - PAD.left - PAD.right
const plotH = H - PAD.top - PAD.bottom

const gid = `trend-${useId().replace(/[^a-zA-Z0-9_-]/g, '')}`

const hoverIndex = ref<number | null>(null)

watch(
  () => props.points,
  () => {
    hoverIndex.value = null
  }
)

function niceStep(raw: number) {
  const rough = raw / 4 || 1
  const pow = Math.pow(10, Math.floor(Math.log10(rough)))
  const n = rough / pow
  const candidates = [1, 1.5, 2, 2.5, 3, 4, 5, 6, 8, 10]
  const nice = candidates.find((c) => n <= c) || 10
  return nice * pow
}

function formatAxis(value: number) {
  if (value >= 1000) {
    const k = value / 1000
    return `${Number.isInteger(k) ? k : k.toFixed(1)}k`
  }
  return String(value)
}

const maxValue = computed(() => Math.max(...props.points.map((p) => p.value), 1))
const step = computed(() => niceStep(maxValue.value * 1.06))
const yMax = computed(() => step.value * 4)

const ticks = computed(() =>
  Array.from({ length: 5 }, (_, i) => {
    const value = i * step.value
    return {
      value,
      y: PAD.top + plotH - (value / yMax.value) * plotH,
      label: formatAxis(value)
    }
  })
)

const coords = computed(() => {
  const list = props.points
  const count = list.length
  return list.map((point, index) => ({
    x: count === 1 ? PAD.left + plotW / 2 : PAD.left + (index / (count - 1)) * plotW,
    y: PAD.top + plotH - (point.value / yMax.value) * plotH,
    label: point.label,
    value: point.value
  }))
})

const linePath = computed(() => {
  const pts = coords.value
  if (!pts.length) return ''
  if (pts.length === 1) return `M ${pts[0].x} ${pts[0].y}`
  const clampY = (y: number) => Math.min(PAD.top + plotH + 2, Math.max(PAD.top - 4, y))
  let d = `M ${pts[0].x.toFixed(1)} ${pts[0].y.toFixed(1)}`
  for (let i = 0; i < pts.length - 1; i += 1) {
    const p0 = pts[i - 1] || pts[i]
    const p1 = pts[i]
    const p2 = pts[i + 1]
    const p3 = pts[i + 2] || p2
    const c1x = p1.x + (p2.x - p0.x) / 6
    const c1y = clampY(p1.y + (p2.y - p0.y) / 6)
    const c2x = p2.x - (p3.x - p1.x) / 6
    const c2y = clampY(p2.y - (p3.y - p1.y) / 6)
    d += ` C ${c1x.toFixed(1)} ${c1y.toFixed(1)}, ${c2x.toFixed(1)} ${c2y.toFixed(1)}, ${p2.x.toFixed(1)} ${p2.y.toFixed(1)}`
  }
  return d
})

const areaPath = computed(() => {
  const pts = coords.value
  if (!pts.length) return ''
  const baseline = PAD.top + plotH
  return `${linePath.value} L ${pts[pts.length - 1].x.toFixed(1)} ${baseline} L ${pts[0].x.toFixed(1)} ${baseline} Z`
})

const animKey = computed(() => props.points.map((p) => `${p.label}:${p.value}`).join('|'))

const activePoint = computed(() => (hoverIndex.value === null ? null : coords.value[hoverIndex.value] || null))

const tooltipStyle = computed(() => {
  const point = activePoint.value
  if (!point) return {}
  const pctX = (point.x / W) * 100
  const pctY = (point.y / H) * 100
  let shift = '-50%'
  if (pctX < 16) shift = '-6%'
  else if (pctX > 84) shift = '-94%'
  return {
    left: `${pctX}%`,
    top: `${pctY}%`,
    transform: `translate(${shift}, calc(-100% - 14px))`
  }
})

function onMove(event: MouseEvent) {
  const count = coords.value.length
  if (!count) return
  const owner = (event.currentTarget as SVGElement).ownerSVGElement
  if (!owner) return
  const rect = owner.getBoundingClientRect()
  const xInView = ((event.clientX - rect.left) / rect.width) * W
  const ratio = (xInView - PAD.left) / plotW
  const index = Math.round(ratio * (count - 1))
  hoverIndex.value = Math.min(count - 1, Math.max(0, index))
}

function showXLabel(index: number) {
  const count = coords.value.length
  if (count <= 8) return true
  return index % 2 === 0 || index === count - 1
}
</script>

<template>
  <div class="trend" :style="{ height: `${height}px` }">
    <svg
      class="trend__svg"
      :viewBox="`0 0 ${W} ${H}`"
      preserveAspectRatio="xMidYMid meet"
      role="img"
      aria-label="访问量趋势图"
    >
      <defs>
        <linearGradient :id="gid" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" :stop-color="accent" stop-opacity="0.28" />
          <stop offset="0.72" :stop-color="accent" stop-opacity="0.06" />
          <stop offset="1" :stop-color="accent" stop-opacity="0" />
        </linearGradient>
      </defs>

      <!-- 横向网格与 Y 轴刻度 -->
      <g class="trend__grid">
        <template v-for="tick in ticks" :key="tick.value">
          <line
            :x1="PAD.left"
            :x2="W - PAD.right"
            :y1="tick.y"
            :y2="tick.y"
            stroke="var(--border-soft)"
            stroke-width="1"
            :stroke-dasharray="tick.value === 0 ? '0' : '4 6'"
          />
          <text :x="PAD.left - 12" :y="tick.y + 4" text-anchor="end" class="trend__axis-text">
            {{ tick.label }}
          </text>
        </template>
      </g>

      <!-- 曲线与面积 -->
      <g :key="animKey">
        <path :d="areaPath" :fill="`url(#${gid})`" class="trend__area" />
        <path
          :d="linePath"
          fill="none"
          :stroke="accent"
          stroke-width="2.6"
          stroke-linecap="round"
          stroke-linejoin="round"
          class="trend__line"
        />
        <circle
          v-for="(point, index) in coords"
          :key="`${point.label}-${index}`"
          :cx="point.x"
          :cy="point.y"
          r="3.4"
          fill="var(--surface)"
          :stroke="accent"
          stroke-width="2"
          class="trend__dot"
          :style="{ animationDelay: `${0.55 + index * 0.035}s` }"
        />
      </g>

      <!-- 悬浮指示 -->
      <g v-if="activePoint" class="trend__focus" pointer-events="none">
        <line
          :x1="activePoint.x"
          :x2="activePoint.x"
          :y1="PAD.top"
          :y2="PAD.top + plotH"
          stroke="var(--primary)"
          stroke-opacity="0.35"
          stroke-width="1.2"
          stroke-dasharray="4 5"
        />
        <circle :cx="activePoint.x" :cy="activePoint.y" r="10" fill="var(--primary)" fill-opacity="0.14" />
        <circle :cx="activePoint.x" :cy="activePoint.y" r="5.2" fill="var(--surface)" :stroke="accent" stroke-width="3" />
      </g>

      <!-- X 轴标签 -->
      <g>
        <template v-for="(point, index) in coords" :key="`x-${point.label}-${index}`">
          <text
            v-if="showXLabel(index)"
            :x="point.x"
            :y="H - 8"
            text-anchor="middle"
            class="trend__axis-text"
            :class="{ 'is-active': hoverIndex === index }"
          >
            {{ point.label }}
          </text>
        </template>
      </g>

      <!-- 交互热区 -->
      <rect
        :x="PAD.left - 10"
        :y="PAD.top - 8"
        :width="plotW + 20"
        :height="plotH + 18"
        fill="transparent"
        @pointermove="onMove"
        @pointerleave="hoverIndex = null"
      />
    </svg>

    <Transition name="fade">
      <div v-if="activePoint" class="trend__tooltip" :style="tooltipStyle">
        <span class="trend__tooltip-label">{{ activePoint.label }} · 访问量</span>
        <strong class="trend__tooltip-value">{{ activePoint.value.toLocaleString() }}</strong>
      </div>
    </Transition>
  </div>
</template>

<style scoped>
.trend {
  position: relative;
  width: 100%;
  min-height: 200px;
}

.trend__svg {
  width: 100%;
  height: 100%;
  overflow: visible;
}

.trend__axis-text {
  font-size: 11.5px;
  font-weight: 500;
  fill: var(--text-3);
  transition: fill 0.18s ease;
}

.trend__axis-text.is-active {
  fill: var(--primary);
  font-weight: 600;
}

.trend__area {
  opacity: 0;
  animation: area-in 0.9s ease 0.12s forwards;
}

.trend__line {
  stroke-dasharray: 2200;
  stroke-dashoffset: 2200;
  animation: line-draw 1.15s var(--ease) forwards;
}

.trend__dot {
  opacity: 0;
  animation: dot-in 0.35s var(--ease) forwards;
}

.trend__tooltip {
  position: absolute;
  z-index: 3;
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 108px;
  padding: 8px 11px;
  border-radius: 11px;
  background: var(--text-1);
  color: var(--surface);
  box-shadow: var(--shadow-md);
  pointer-events: none;
  white-space: nowrap;
}

.trend__tooltip::after {
  content: '';
  position: absolute;
  left: 50%;
  bottom: -4px;
  width: 8px;
  height: 8px;
  background: var(--text-1);
  transform: translateX(-50%) rotate(45deg);
  border-radius: 1px;
}

.trend__tooltip-label {
  font-size: 11px;
  opacity: 0.68;
  line-height: 1.4;
}

.trend__tooltip-value {
  font-size: 15px;
  font-weight: 700;
  letter-spacing: 0.01em;
  line-height: 1.35;
  font-variant-numeric: tabular-nums;
}

@keyframes line-draw {
  to { stroke-dashoffset: 0; }
}

@keyframes area-in {
  to { opacity: 1; }
}

@keyframes dot-in {
  from { opacity: 0; }
  to { opacity: 1; }
}
</style>
