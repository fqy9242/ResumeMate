<template>
  <div class="dashboard-chart-shell" :style="{ minHeight: normalizedHeight }">
    <div
      ref="chartElement"
      class="dashboard-chart-canvas"
      :style="{ height: normalizedHeight }"
      role="img"
      :aria-label="ariaLabel"
    />
    <div v-if="empty && !loading" class="dashboard-chart-empty">
      <Icon name="chart" :size="24" />
      <strong>当前筛选范围暂无数据</strong>
      <span>调整时间或筛选条件后再查看</span>
    </div>
  </div>
</template>

<script setup>
import { BarChart, LineChart, PieChart, RadarChart } from 'echarts/charts'
import {
  GridComponent,
  LegendComponent,
  RadarComponent,
  TooltipComponent,
} from 'echarts/components'
import * as echarts from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import Icon from './Icon.vue'

echarts.use([
  BarChart,
  LineChart,
  PieChart,
  RadarChart,
  GridComponent,
  LegendComponent,
  RadarComponent,
  TooltipComponent,
  CanvasRenderer,
])

const props = defineProps({
  option: {
    type: Object,
    required: true,
  },
  height: {
    type: [Number, String],
    default: 300,
  },
  loading: {
    type: Boolean,
    default: false,
  },
  empty: {
    type: Boolean,
    default: false,
  },
  ariaLabel: {
    type: String,
    default: '数据统计图表',
  },
})

const chartElement = ref(null)
let chart = null
let resizeObserver = null

const normalizedHeight = computed(() => (
  Number.isFinite(Number(props.height)) ? `${Number(props.height)}px` : props.height
))

const renderChart = async () => {
  await nextTick()
  if (!chartElement.value) return
  if (!chart) {
    chart = echarts.init(chartElement.value, null, { renderer: 'canvas' })
  }
  chart.setOption(props.option || {}, { notMerge: true, lazyUpdate: true })
  if (props.loading) {
    chart.showLoading('default', {
      text: '正在统计真实业务数据...',
      color: '#0d6efd',
      textColor: '#64748b',
      maskColor: 'rgba(255, 255, 255, 0.82)',
    })
  } else {
    chart.hideLoading()
  }
}

watch(() => props.option, renderChart, { deep: true })
watch(() => props.loading, renderChart)

onMounted(() => {
  renderChart()
  resizeObserver = new ResizeObserver(() => chart?.resize())
  if (chartElement.value) resizeObserver.observe(chartElement.value)
})

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  chart?.dispose()
  chart = null
})
</script>

<style scoped>
.dashboard-chart-shell {
  position: relative;
  width: 100%;
}

.dashboard-chart-canvas {
  width: 100%;
}

.dashboard-chart-empty {
  position: absolute;
  inset: 48px 16px 22px;
  display: grid;
  place-content: center;
  justify-items: center;
  gap: 7px;
  color: #94a3b8;
  text-align: center;
  background: rgba(255, 255, 255, 0.88);
}

.dashboard-chart-empty strong {
  color: #475569;
  font-size: 14px;
}

.dashboard-chart-empty span {
  font-size: 12px;
}
</style>
