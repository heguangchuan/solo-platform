<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'

export interface DonutSegment {
  name: string
  hint?: string
  value: number
  color: string
}

const props = withDefaults(
  defineProps<{
    segments?: DonutSegment[]
    total?: number
    label?: string
    size?: number
    thickness?: number
  }>(),
  { segments: () => [], total: 0, label: '位成员', size: 188, thickness: 16 },
)

const R = 68
const C = 2 * Math.PI * R
const mounted = ref(false)

onMounted(() => {
  requestAnimationFrame(() => {
    mounted.value = true
  })
})

const sum = computed(() => props.segments.reduce((acc, s) => acc + s.value, 0) || 1)

const arcs = computed(() => {
  let acc = 0
  return props.segments
    .filter((s) => s.value > 0)
    .map((segment) => {
      const fraction = segment.value / sum.value
      const rawLength = fraction * C
      const length = Math.max(rawLength - 4, 0.8)
      const offset = -acc * C
      acc += fraction
      return {
        ...segment,
        percent: Math.round(fraction * 100),
        dash: `${length.toFixed(2)} ${(C - length).toFixed(2)}`,
        offset: offset.toFixed(2)
      }
    })
})

function arcStyle(arc: DonutSegment & { percent: number; dash: string; offset: string }) {
  return {
    stroke: arc.color,
    strokeDasharray: mounted.value ? arc.dash : `0 ${C}`,
    strokeDashoffset: arc.offset,
    transition: 'stroke-dasharray 0.9s cubic-bezier(0.22, 1, 0.36, 1), stroke-dashoffset 0.9s cubic-bezier(0.22, 1, 0.36, 1)'
  }
}
</script>

<template>
  <div class="donut" :style="{ width: `${size}px`, height: `${size}px` }">
    <svg viewBox="0 0 180 180" role="img" :aria-label="`共 ${total} ${label}`">
      <circle cx="90" cy="90" :r="R" fill="none" stroke="var(--surface-3)" :stroke-width="thickness" />
      <g transform="rotate(-90 90 90)">
        <circle
          v-for="arc in arcs"
          :key="arc.name"
          cx="90"
          cy="90"
          :r="R"
          fill="none"
          :stroke-width="thickness"
          stroke-linecap="round"
          :style="arcStyle(arc)"
        />
      </g>
    </svg>
    <div class="donut__center">
      <strong class="donut__total">{{ total.toLocaleString() }}</strong>
      <span class="donut__label">{{ label }}</span>
    </div>
  </div>
</template>

<style scoped>
.donut {
  position: relative;
  flex-shrink: 0;
}

.donut svg {
  width: 100%;
  height: 100%;
  overflow: visible;
}

.donut__center {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  pointer-events: none;
}

.donut__total {
  font-size: 28px;
  font-weight: 700;
  letter-spacing: -0.03em;
  line-height: 1.1;
  color: var(--text-1);
  font-variant-numeric: tabular-nums;
}

.donut__label {
  font-size: 12px;
  color: var(--text-3);
}
</style>
