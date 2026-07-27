<script setup lang="ts">
import { nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { Minus, Plus } from '@element-plus/icons-vue'
import * as pdfjsLib from 'pdfjs-dist'
import type { PDFDocumentProxy, RenderTask } from 'pdfjs-dist'
import pdfWorker from 'pdfjs-dist/build/pdf.worker.min.mjs?url'

pdfjsLib.GlobalWorkerOptions.workerSrc = pdfWorker

const props = withDefaults(
  defineProps<{
    src: string
    height?: string
  }>(),
  { height: '70vh' },
)

const loading = ref(false)
const errorMsg = ref('')
const ready = ref(false)
const pageCount = ref(0)
const currentPage = ref(1)
const scale = ref(1)
const thumbs = ref<string[]>([])
const pageSizes = ref<Array<{ width: number; height: number }>>([])

const thumbListRef = ref<HTMLElement | null>(null)
const scrollRef = ref<HTMLElement | null>(null)
const pageCanvasRefs = ref<Array<HTMLCanvasElement | null>>([])

let pdfDoc: PDFDocumentProxy | null = null
let loadToken = 0
const pageRenderTasks = new Map<number, RenderTask>()
let scrollRaf = 0

const ZOOM_STEPS = [0.5, 0.75, 1, 1.25, 1.5, 2]

function zoomLabel() {
  return `${Math.round(scale.value * 100)}%`
}

/** 按预览区宽度适配初始缩放，避免默认出现横向滚动条 */
async function computeFitScale() {
  if (!pdfDoc || !scrollRef.value) return 1
  try {
    const page = await pdfDoc.getPage(1)
    const base = page.getViewport({ scale: 1 })
    const available = Math.max(120, scrollRef.value.clientWidth - 32)
    const raw = available / base.width
    // 只缩小适配，宽屏仍保持 100%
    const clamped = Math.min(1, Math.max(ZOOM_STEPS[0], raw))
    return Math.round(clamped * 100) / 100
  } catch {
    return 1
  }
}

function setPageCanvasRef(el: unknown, index: number) {
  pageCanvasRefs.value[index] = (el as HTMLCanvasElement | null) || null
}

async function cancelPageRenders() {
  for (const task of pageRenderTasks.values()) {
    try {
      task.cancel()
    } catch {
      /* ignore */
    }
  }
  pageRenderTasks.clear()
}

async function destroyDoc() {
  await cancelPageRenders()
  if (pdfDoc) {
    await pdfDoc.destroy()
    pdfDoc = null
  }
  thumbs.value = []
  pageSizes.value = []
  pageCanvasRefs.value = []
  pageCount.value = 0
  currentPage.value = 1
  ready.value = false
}

async function renderOnePage(pageNumber: number) {
  if (!pdfDoc) return
  const canvas = pageCanvasRefs.value[pageNumber - 1]
  if (!canvas) return

  const page = await pdfDoc.getPage(pageNumber)
  const outputScale = window.devicePixelRatio || 1
  const viewport = page.getViewport({ scale: scale.value * outputScale })
  const context = canvas.getContext('2d')
  if (!context) return

  canvas.width = Math.floor(viewport.width)
  canvas.height = Math.floor(viewport.height)
  canvas.style.width = `${Math.floor(viewport.width / outputScale)}px`
  canvas.style.height = `${Math.floor(viewport.height / outputScale)}px`

  const prev = pageRenderTasks.get(pageNumber)
  if (prev) {
    try {
      prev.cancel()
    } catch {
      /* ignore */
    }
  }

  context.fillStyle = '#ffffff'
  context.fillRect(0, 0, canvas.width, canvas.height)

  const task = page.render({
    canvasContext: context,
    viewport,
  })
  pageRenderTasks.set(pageNumber, task)
  try {
    await task.promise
  } catch (error) {
    if ((error as { name?: string })?.name !== 'RenderingCancelledException') {
      throw error
    }
  } finally {
    if (pageRenderTasks.get(pageNumber) === task) {
      pageRenderTasks.delete(pageNumber)
    }
  }
}

async function renderAllPages(token: number) {
  if (!pdfDoc) return
  const outputScale = window.devicePixelRatio || 1
  const sizes: Array<{ width: number; height: number }> = []
  for (let i = 1; i <= pageCount.value; i += 1) {
    const page = await pdfDoc.getPage(i)
    const viewport = page.getViewport({ scale: scale.value })
    sizes.push({
      width: Math.floor(viewport.width),
      height: Math.floor(viewport.height),
    })
  }
  if (token !== loadToken) return
  pageSizes.value = sizes
  await nextTick()
  for (let i = 1; i <= pageCount.value; i += 1) {
    if (token !== loadToken) return
    await renderOnePage(i)
  }
  void outputScale
}

async function buildThumbs(doc: PDFDocumentProxy, token: number) {
  const max = doc.numPages
  const list: string[] = Array.from({ length: max }, () => '')
  thumbs.value = [...list]
  for (let i = 1; i <= max; i += 1) {
    if (token !== loadToken) return
    const page = await doc.getPage(i)
    const viewport = page.getViewport({ scale: 0.22 })
    const canvas = document.createElement('canvas')
    const context = canvas.getContext('2d')
    if (!context) continue
    canvas.width = Math.floor(viewport.width)
    canvas.height = Math.floor(viewport.height)
    context.fillStyle = '#ffffff'
    context.fillRect(0, 0, canvas.width, canvas.height)
    await page.render({ canvasContext: context, viewport }).promise
    list[i - 1] = canvas.toDataURL('image/jpeg', 0.72)
    if (token !== loadToken) return
    thumbs.value = [...list]
  }
}

async function loadPdf(url: string) {
  const token = ++loadToken
  loading.value = true
  errorMsg.value = ''
  ready.value = false
  await destroyDoc()
  try {
    const doc = await pdfjsLib.getDocument({
      url,
      withCredentials: false,
    }).promise
    if (token !== loadToken) {
      await doc.destroy()
      return
    }
    pdfDoc = doc
    pageCount.value = doc.numPages
    currentPage.value = 1
    pageCanvasRefs.value = Array.from({ length: doc.numPages }, () => null)
    loading.value = false
    ready.value = true
    await nextTick()
    scale.value = await computeFitScale()
    await renderAllPages(token)
    void buildThumbs(doc, token)
  } catch (error) {
    if (token !== loadToken) return
    loading.value = false
    ready.value = false
    errorMsg.value = error instanceof Error ? error.message : 'PDF 加载失败'
  }
}

function syncCurrentPageFromScroll() {
  const root = scrollRef.value
  if (!root || pageCount.value <= 0) return
  const mid = root.scrollTop + root.clientHeight / 3
  let found = 1
  for (let i = 1; i <= pageCount.value; i += 1) {
    const el = root.querySelector(`[data-page-panel="${i}"]`) as HTMLElement | null
    if (!el) continue
    if (el.offsetTop <= mid) found = i
    else break
  }
  if (found !== currentPage.value) {
    currentPage.value = found
    const active = thumbListRef.value?.querySelector(`[data-page="${found}"]`)
    active?.scrollIntoView({ block: 'nearest' })
  }
}

function onScroll() {
  if (scrollRaf) cancelAnimationFrame(scrollRaf)
  scrollRaf = requestAnimationFrame(() => {
    scrollRaf = 0
    syncCurrentPageFromScroll()
  })
}

async function goPage(page: number, align: 'top' | 'bottom' = 'top') {
  if (!pdfDoc) return
  const next = Math.min(Math.max(1, page), pageCount.value)
  currentPage.value = next
  await nextTick()
  const root = scrollRef.value
  const el = root?.querySelector(`[data-page-panel="${next}"]`) as HTMLElement | null
  if (root && el) {
    const gap = 20
    const rootRect = root.getBoundingClientRect()
    const elRect = el.getBoundingClientRect()
    let delta = 0
    if (align === 'top') {
      // 下一页：页顶完整露在工具栏下方
      delta = elRect.top - rootRect.top - gap
    } else {
      // 上一页：页底对齐可视区域底部
      delta = elRect.bottom - rootRect.bottom + gap
    }
    const maxTop = Math.max(0, root.scrollHeight - root.clientHeight)
    root.scrollTo({
      top: Math.min(Math.max(0, root.scrollTop + delta), maxTop),
      behavior: 'smooth',
    })
  }
  const active = thumbListRef.value?.querySelector(`[data-page="${next}"]`)
  active?.scrollIntoView({ block: 'nearest' })
}

function goPrevPage() {
  void goPage(currentPage.value - 1, 'bottom')
}

function goNextPage() {
  void goPage(currentPage.value + 1, 'top')
}

async function zoomBy(delta: number) {
  const keepPage = currentPage.value
  const next =
    delta > 0
      ? (ZOOM_STEPS.find((v) => v > scale.value + 0.001) ?? ZOOM_STEPS[ZOOM_STEPS.length - 1])
      : ([...ZOOM_STEPS].reverse().find((v) => v < scale.value - 0.001) ?? ZOOM_STEPS[0])
  if (Math.abs(next - scale.value) < 0.001) return
  scale.value = next
  await renderAllPages(loadToken)
  await nextTick()
  await goPage(keepPage)
}

watch(
  () => props.src,
  (url) => {
    if (url) void loadPdf(url)
    else void destroyDoc()
  },
  { immediate: true },
)

onBeforeUnmount(() => {
  loadToken += 1
  if (scrollRaf) cancelAnimationFrame(scrollRaf)
  void destroyDoc()
})
</script>

<template>
  <div class="pdf-simple-viewer" :style="{ height }">
    <div v-if="loading" class="pdf-simple-status">正在加载 PDF…</div>
    <div v-else-if="errorMsg" class="pdf-simple-status is-error">{{ errorMsg }}</div>
    <template v-else-if="ready">
      <aside class="pdf-simple-thumbs" ref="thumbListRef">
        <button
          v-for="(thumb, index) in thumbs"
          :key="index + 1"
          type="button"
          class="pdf-thumb-item"
          :class="{ active: currentPage === index + 1 }"
          :data-page="index + 1"
          @click="goPage(index + 1)"
        >
          <img v-if="thumb" :src="thumb" :alt="`第 ${index + 1} 页`" />
          <span class="pdf-thumb-no">{{ index + 1 }}</span>
        </button>
      </aside>

      <div class="pdf-simple-main">
        <div class="pdf-simple-toolbar">
          <div class="pdf-simple-pager">
            <el-button size="small" :disabled="currentPage <= 1" @click="goPrevPage">上一页</el-button>
            <span class="pdf-page-label">{{ currentPage }} / {{ pageCount }}</span>
            <el-button
              size="small"
              :disabled="currentPage >= pageCount"
              @click="goNextPage"
            >
              下一页
            </el-button>
          </div>
          <div class="pdf-simple-zoom">
            <el-button size="small" :icon="Minus" :disabled="scale <= ZOOM_STEPS[0]" @click="zoomBy(-1)" />
            <span class="pdf-zoom-label">{{ zoomLabel() }}</span>
            <el-button
              size="small"
              :icon="Plus"
              :disabled="scale >= ZOOM_STEPS[ZOOM_STEPS.length - 1]"
              @click="zoomBy(1)"
            />
          </div>
        </div>
        <div ref="scrollRef" class="pdf-simple-canvas-wrap" @scroll="onScroll">
          <div class="pdf-page-stack">
            <div
              v-for="n in pageCount"
              :key="n"
              class="pdf-page-panel"
              :data-page-panel="n"
              :style="pageSizes[n - 1] ? { width: pageSizes[n - 1].width + 'px' } : undefined"
            >
              <canvas :ref="(el) => setPageCanvasRef(el, n - 1)" class="pdf-simple-canvas" />
            </div>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>
