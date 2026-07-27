<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { Minus, Plus, RefreshRight } from '@element-plus/icons-vue'

const props = withDefaults(
  defineProps<{
    src: string
    alt?: string
    height?: string
  }>(),
  {
    alt: '图片预览',
    height: '70vh',
  },
)

const ZOOM_STEPS = [0.5, 0.75, 1, 1.25, 1.5, 2, 2.5, 3, 4]
const scale = ref(1)
const offsetX = ref(0)
const offsetY = ref(0)
const dragging = ref(false)
const dragStart = ref({ x: 0, y: 0, ox: 0, oy: 0 })

const zoomLabel = computed(() => `${Math.round(scale.value * 100)}%`)
const imageStyle = computed(() => ({
  transform: `translate(${offsetX.value}px, ${offsetY.value}px) scale(${scale.value})`,
  cursor: scale.value > 1 ? (dragging.value ? 'grabbing' : 'grab') : 'default',
}))

function resetView() {
  scale.value = 1
  offsetX.value = 0
  offsetY.value = 0
}

function zoomBy(delta: number) {
  const idx = ZOOM_STEPS.findIndex((v) => Math.abs(v - scale.value) < 0.001)
  const base = idx < 0 ? 2 : idx
  const nextIdx = Math.min(Math.max(0, base + delta), ZOOM_STEPS.length - 1)
  scale.value = ZOOM_STEPS[nextIdx]
  if (scale.value <= 1) {
    offsetX.value = 0
    offsetY.value = 0
  }
}

function onWheel(event: WheelEvent) {
  event.preventDefault()
  zoomBy(event.deltaY < 0 ? 1 : -1)
}

function onPointerDown(event: PointerEvent) {
  if (scale.value <= 1) return
  dragging.value = true
  dragStart.value = {
    x: event.clientX,
    y: event.clientY,
    ox: offsetX.value,
    oy: offsetY.value,
  }
  ;(event.currentTarget as HTMLElement).setPointerCapture(event.pointerId)
}

function onPointerMove(event: PointerEvent) {
  if (!dragging.value) return
  offsetX.value = dragStart.value.ox + (event.clientX - dragStart.value.x)
  offsetY.value = dragStart.value.oy + (event.clientY - dragStart.value.y)
}

function onPointerUp(event: PointerEvent) {
  if (!dragging.value) return
  dragging.value = false
  try {
    ;(event.currentTarget as HTMLElement).releasePointerCapture(event.pointerId)
  } catch {
    /* ignore */
  }
}

watch(
  () => props.src,
  () => resetView(),
)
</script>

<template>
  <div class="image-simple-viewer" :style="{ height }">
    <div class="image-simple-toolbar">
      <div class="image-simple-zoom">
        <el-button size="small" :icon="Minus" :disabled="scale <= ZOOM_STEPS[0]" @click="zoomBy(-1)" />
        <span class="image-zoom-label">{{ zoomLabel }}</span>
        <el-button
          size="small"
          :icon="Plus"
          :disabled="scale >= ZOOM_STEPS[ZOOM_STEPS.length - 1]"
          @click="zoomBy(1)"
        />
        <el-button size="small" :icon="RefreshRight" @click="resetView">重置</el-button>
      </div>
      <span class="muted image-zoom-tip">滚轮缩放，放大后可拖动</span>
    </div>
    <div
      class="image-simple-stage"
      @wheel="onWheel"
      @pointerdown="onPointerDown"
      @pointermove="onPointerMove"
      @pointerup="onPointerUp"
      @pointercancel="onPointerUp"
    >
      <img class="image-simple-img" :src="src" :alt="alt" :style="imageStyle" draggable="false" />
    </div>
  </div>
</template>
