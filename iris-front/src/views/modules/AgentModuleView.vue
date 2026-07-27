<script setup lang="ts">
import { computed, nextTick, onMounted, onBeforeUnmount, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { ChatDotRound, EditPen, ArrowDown, VideoPause } from '@element-plus/icons-vue'
import {
  listAgentSessions,
  loadAgentSessionMessages,
  streamChatWithAgent,
  type ChatSessionItem,
} from '@/api/agent'
import { deleteFile, getFileDetail, uploadFileWithProgress } from '@/api/file'
import UploadPreviewCard from '@/components/UploadPreviewCard.vue'
import type { FileUploadResult } from '@/types/biz'
import { formatChatHtml } from '@/utils/chatFormat'
import { localFileKey } from '@/utils/fileDedup'

interface ChatMessage {
  role: 'user' | 'assistant' | 'system'
  content: string
  /** Uploaded files shown inside the user bubble. */
  files?: FileUploadResult[]
  /** Streaming chunks with fade-in; cleared when generation ends. */
  streamParts?: { id: number; text: string }[]
  /** Waiting for first backend token. */
  pending?: boolean
}

interface PendingComposerFile {
  key: string
  /** name::size::lastModified for local list dedup */
  localKey: string
  file: FileUploadResult
  uploading: boolean
  percent: number
}

const MAX_PENDING_FILES = 10

function bubblePlainText(m: ChatMessage) {
  if (m.streamParts?.length) {
    return m.streamParts.map((part) => part.text).join('')
  }
  return m.content || ''
}

const SESSION_KEY = 'iris_agent_chat_session'
const WELCOME_TEXT = '我是你的专属助手，可协助文档审核与工单创建/提交，请问有什么可以帮你的？'

const messages = ref<ChatMessage[]>([])
const visibleMessages = computed(() => messages.value.filter((m) => m.role !== 'system'))
const sessions = ref<ChatSessionItem[]>([])
const SESSION_SCROLL_THRESHOLD = 5
const sessionListScrollable = computed(() => sessions.value.length >= SESSION_SCROLL_THRESHOLD)
const input = ref('')
const sending = ref(false)
const uploading = ref(false)
const removingFile = ref(false)
const loadingSessions = ref(false)
const loadingSession = ref(false)
const pendingItems = ref<PendingComposerFile[]>([])
const listRef = ref<HTMLElement | null>(null)
const showJumpBottom = ref(false)
const NEAR_BOTTOM_PX = 80
const sessionId = ref('')
const dragOver = ref(false)
const filePanelOpen = ref(false)
const sessionMenuOpen = ref(false)
const sessionActionsRef = ref<HTMLElement | null>(null)
let dragDepth = 0
let uploadSeq = 0
let streamTokenSeq = 0
let abortController: AbortController | null = null
let removeOutsideCloser: (() => void) | null = null
let localRevealTimer: number | undefined
let localRevealGen = 0
let sessionLoadSeq = 0

const hasPendingFiles = computed(() => pendingItems.value.length > 0)
const anyPendingUploading = computed(() => pendingItems.value.some((i) => i.uploading))

function stopLocalReveal(settle = true) {
  localRevealGen += 1
  if (localRevealTimer != null) {
    window.clearTimeout(localRevealTimer)
    localRevealTimer = undefined
  }
  if (!settle) return
  const msg = messages.value[0]
  if (msg?.streamParts?.length) {
    if (!msg.content) {
      msg.content = msg.streamParts.map((p) => p.text).join('')
    }
    msg.streamParts = undefined
  }
}

/** Same left-to-right float-in used by streaming replies. */
function playRevealText(fullText: string) {
  stopLocalReveal(false)
  const gen = localRevealGen
  messages.value = [{ role: 'assistant', content: '', streamParts: [] }]
  const chars = Array.from(fullText)
  let i = 0
  const pump = () => {
    if (gen !== localRevealGen) return
    const msg = messages.value[0]
    if (!msg) {
      localRevealTimer = undefined
      return
    }
    if (i >= chars.length) {
      localRevealTimer = undefined
      msg.streamParts = undefined
      return
    }
    const ch = chars[i++]!
    msg.content += ch
    if (!msg.streamParts) msg.streamParts = []
    msg.streamParts.push({ id: ++streamTokenSeq, text: ch })
    void scrollBottom()
    const left = chars.length - i
    const delay = left > 48 ? 10 : left > 24 ? 16 : 26
    localRevealTimer = window.setTimeout(pump, delay)
  }
  localRevealTimer = window.setTimeout(pump, 0)
}

function showWelcome() {
  playRevealText(WELCOME_TEXT)
}

watch(
  () => pendingItems.value.length,
  (len) => {
    if (len > 0) {
      filePanelOpen.value = false
      nextTick(() => {
        requestAnimationFrame(() => {
          filePanelOpen.value = true
        })
      })
      return
    }
    filePanelOpen.value = false
  },
)

watch(
  () =>
    messages.value
      .map((m) => `${m.role}:${bubblePlainText(m)}:${m.files?.length || 0}:${m.pending ? 1 : 0}`)
      .join('|'),
  async () => {
    await nextTick()
    updateJumpBottom()
  },
)

onMounted(async () => {
  let sid = localStorage.getItem(SESSION_KEY)
  if (!sid) {
    sid = `s-${Date.now()}`
    localStorage.setItem(SESSION_KEY, sid)
  }
  sessionId.value = sid
  await refreshSessions()
  await openSession(sid, true)
})

onBeforeUnmount(() => {
  stopLocalReveal(false)
  removeOutsideCloser?.()
  removeOutsideCloser = null
  abortController?.abort()
})

async function refreshSessions() {
  loadingSessions.value = true
  try {
    sessions.value = (await listAgentSessions()) || []
  } catch {
    sessions.value = []
  } finally {
    loadingSessions.value = false
  }
}

async function scrollBottom() {
  await nextTick()
  const el = listRef.value
  if (el) {
    el.scrollTop = el.scrollHeight
    showJumpBottom.value = false
  }
}

function updateJumpBottom() {
  const el = listRef.value
  if (!el) {
    showJumpBottom.value = false
    return
  }
  const gap = el.scrollHeight - el.scrollTop - el.clientHeight
  showJumpBottom.value = gap > NEAR_BOTTOM_PX
}

function onChatScroll() {
  updateJumpBottom()
}

async function jumpToBottom() {
  await scrollBottom()
}

async function onUpload(file: File) {
  if (!isAcceptedFile(file)) {
    ElMessage.warning('文件类型不支持')
    return false
  }
  const localKey = localFileKey(file)
  if (pendingItems.value.some((item) => item.localKey === localKey)) {
    ElMessage.warning('文件已存在')
    return false
  }
  if (pendingItems.value.length >= MAX_PENDING_FILES) {
    ElMessage.warning(`最多 ${MAX_PENDING_FILES} 个附件`)
    return false
  }
  const seq = ++uploadSeq
  const key = `p-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`
  const local = toLocalPending(file)
  pendingItems.value = [
    ...pendingItems.value,
    { key, localKey, file: local, uploading: true, percent: 0 },
  ]
  uploading.value = true
  dragOver.value = false

  try {
    const res = await uploadFileWithProgress(file, (percent) => {
      if (seq !== uploadSeq) return
      pendingItems.value = pendingItems.value.map((item) =>
        item.key === key ? { ...item, percent } : item,
      )
    })
    const stillPresent = pendingItems.value.some((item) => item.key === key)
    if (!stillPresent) {
      // Removed while uploading — only delete remote if nothing else holds this fileId.
      const heldElsewhere = pendingItems.value.some(
        (item) => item.file.fileId === res.fileId,
      )
      if (!heldElsewhere) {
        void deleteFile(res.fileId).catch(() => undefined)
      }
      revokeIfBlob(local.accessUrl)
      return false
    }
    // Backend 秒传 / 重复选择：同一 fileId 只保留一条芯片
    const dupById = pendingItems.value.find(
      (item) => item.key !== key && item.file.fileId && item.file.fileId === res.fileId,
    )
    if (dupById) {
      revokeIfBlob(local.accessUrl)
      pendingItems.value = pendingItems.value.filter((item) => item.key !== key)
      ElMessage.info('已去重')
      return false
    }
    revokeIfBlob(local.accessUrl)
    pendingItems.value = pendingItems.value.map((item) =>
      item.key === key
        ? { key, localKey, file: res, uploading: false, percent: 100 }
        : item,
    )
  } catch (e: any) {
    const stillPresent = pendingItems.value.some((item) => item.key === key)
    if (stillPresent) {
      revokeIfBlob(local.accessUrl)
      pendingItems.value = pendingItems.value.filter((item) => item.key !== key)
      ElMessage.error(e?.message || '上传失败')
    }
  } finally {
    uploading.value = pendingItems.value.some((item) => item.uploading)
  }
  return false
}

function toLocalPending(file: File): FileUploadResult {
  return {
    fileId: 0,
    fileNo: '',
    originalName: file.name,
    fileSize: file.size,
    contentType: file.type || 'application/pdf',
    objectKey: '',
    accessUrl: URL.createObjectURL(file),
  }
}

function revokeIfBlob(url?: string) {
  if (url && url.startsWith('blob:')) {
    URL.revokeObjectURL(url)
  }
}

function isAcceptedFile(file: File) {
  const name = (file.name || '').toLowerCase()
  const type = (file.type || '').toLowerCase()
  if (name.endsWith('.pdf') || type === 'application/pdf') return true
  if (name.endsWith('.txt') || type === 'text/plain') return true
  if (name.endsWith('.md') || name.endsWith('.markdown') || type.includes('markdown')) return true
  if (name.endsWith('.docx') || type.includes('wordprocessingml')) return true
  if (
    name.endsWith('.png') ||
    name.endsWith('.jpg') ||
    name.endsWith('.jpeg') ||
    name.endsWith('.webp') ||
    name.endsWith('.bmp') ||
    type === 'image/png' ||
    type === 'image/jpeg' ||
    type === 'image/webp' ||
    type === 'image/bmp'
  ) {
    return true
  }
  return false
}

function onComposerDragEnter(e: DragEvent) {
  if (sending.value || uploading.value || loadingSession.value) return
  if (!hasFiles(e)) return
  e.preventDefault()
  dragDepth += 1
  dragOver.value = true
}

function onComposerDragOver(e: DragEvent) {
  if (sending.value || uploading.value || loadingSession.value) return
  if (!hasFiles(e)) return
  e.preventDefault()
  if (e.dataTransfer) e.dataTransfer.dropEffect = 'copy'
  dragOver.value = true
}

function onComposerDragLeave(e: DragEvent) {
  if (!hasFiles(e) && dragDepth <= 0) return
  e.preventDefault()
  dragDepth = Math.max(0, dragDepth - 1)
  if (dragDepth === 0) dragOver.value = false
}

async function onComposerDrop(e: DragEvent) {
  e.preventDefault()
  dragDepth = 0
  dragOver.value = false
  if (sending.value || loadingSession.value) return
  const files = pickDroppedFiles(e)
  if (!files.length) {
    ElMessage.warning('请上传 PDF')
    return
  }
  const seen = new Set(pendingItems.value.map((i) => i.localKey))
  const unique: File[] = []
  let skippedDup = 0
  for (const f of files) {
    const k = localFileKey(f)
    if (seen.has(k)) {
      skippedDup += 1
      continue
    }
    seen.add(k)
    unique.push(f)
  }
  if (skippedDup) {
    ElMessage.warning(unique.length ? `已忽略 ${skippedDup} 个重复` : '文件已存在')
  }
  if (!unique.length) return
  const room = MAX_PENDING_FILES - pendingItems.value.length
  if (room <= 0) {
    ElMessage.warning(`最多 ${MAX_PENDING_FILES} 个附件`)
    return
  }
  const toUpload = unique.slice(0, room)
  if (unique.length > room) {
    ElMessage.warning('超出数量上限')
  }
  for (const f of toUpload) {
    await onUpload(f)
  }
}

function hasFiles(e: DragEvent) {
  const types = e.dataTransfer?.types
  if (!types) return false
  return Array.from(types).includes('Files')
}

function pickDroppedFiles(e: DragEvent): File[] {
  const list = e.dataTransfer?.files
  if (!list?.length) return []
  const out: File[] = []
  for (let i = 0; i < list.length; i += 1) {
    const f = list.item(i)
    if (f && isAcceptedFile(f)) out.push(f)
  }
  return out
}

async function removePendingFile(key: string) {
  const item = pendingItems.value.find((i) => i.key === key)
  if (!item || removingFile.value) return
  removingFile.value = true
  try {
    pendingItems.value = pendingItems.value.filter((i) => i.key !== key)
    if (!pendingItems.value.length) {
      filePanelOpen.value = false
      await new Promise((resolve) => setTimeout(resolve, 280))
    }
    revokeIfBlob(item.file.accessUrl)
    if (item.file.fileId) {
      await deleteFile(item.file.fileId)
    }
  } catch (e: any) {
    ElMessage.error(e?.message || '删除失败')
  } finally {
    removingFile.value = false
    uploading.value = pendingItems.value.some((i) => i.uploading)
  }
}

async function clearPendingFiles() {
  const leftovers = [...pendingItems.value]
  pendingItems.value = []
  uploadSeq += 1
  uploading.value = false
  filePanelOpen.value = false
  for (const item of leftovers) {
    revokeIfBlob(item.file.accessUrl)
    if (item.file.fileId) {
      void deleteFile(item.file.fileId).catch(() => undefined)
    }
  }
}

async function send() {
  const text = input.value.trim()
  if (sending.value || uploading.value || anyPendingUploading.value || loadingSession.value) return
  if (!text && !hasPendingFiles.value) return
  if (pendingItems.value.some((i) => !i.file.fileId)) {
    ElMessage.warning('上传中')
    return
  }

  let payload = (text || '').trim()
  const attachedFiles = pendingItems.value
    .filter((i) => i.file.fileId)
    .map((i) => ({ ...i.file }))
  // Dedupe by fileId in case list somehow holds the same remote file twice.
  const seenIds = new Set<number>()
  const uniqueAttached = attachedFiles.filter((f) => {
    if (!f.fileId || seenIds.has(f.fileId)) return false
    seenIds.add(f.fileId)
    return true
  })
  // Model prompt is synthesized on the server when message is empty + file present.
  // Never put internal instructions into the UI bubble.
  if (!payload && !uniqueAttached.length) return

  const userBubble = text
  stopLocalReveal()
  messages.value.push({
    role: 'user',
    content: userBubble,
    files: uniqueAttached.length ? uniqueAttached : undefined,
  })
  messages.value.push({ role: 'assistant', content: '', streamParts: [], pending: true })
  const assistantIdx = messages.value.length - 1
  input.value = ''
  filePanelOpen.value = false
  // Clear composer chips; keep remote files for the message card / agent tools.
  window.setTimeout(() => {
    pendingItems.value = []
  }, 280)
  sending.value = true
  abortController = new AbortController()
  await scrollBottom()

  const filesMeta = uniqueAttached.map((f) => ({
    fileId: f.fileId,
    originalName: f.originalName,
    contentType: f.contentType,
    fileSize: f.fileSize,
    accessUrl: f.accessUrl,
  }))
  const fileMeta = filesMeta[0]

  // When only files are uploaded, send empty message + files; displayContent stays empty.
  const modelMessage = payload
  if (!modelMessage && !filesMeta.length) return

  let revealQueue: string[] = []
  let revealTimer: number | undefined
  let networkDone = false

  const settleStreamMessage = () => {
    const msg = messages.value[assistantIdx]
    if (!msg) return
    if (revealQueue.length) {
      msg.content += revealQueue.join('')
      revealQueue = []
    }
    if (!msg.content && msg.streamParts?.length) {
      msg.content = msg.streamParts.map((part) => part.text).join('')
    }
    msg.streamParts = undefined
    msg.pending = false
  }

  const stopRevealPump = () => {
    if (revealTimer != null) {
      window.clearTimeout(revealTimer)
      revealTimer = undefined
    }
  }

  const pumpReveal = () => {
    const msg = messages.value[assistantIdx]
    if (!msg) {
      revealTimer = undefined
      return
    }
    if (!revealQueue.length) {
      revealTimer = undefined
      if (networkDone) settleStreamMessage()
      return
    }
    msg.pending = false
    const ch = revealQueue.shift()!
    msg.content += ch
    if (!msg.streamParts) msg.streamParts = []
    msg.streamParts.push({ id: ++streamTokenSeq, text: ch })
    void scrollBottom()
    // Catch up if network is ahead; stay smooth when caught up.
    const delay = revealQueue.length > 48 ? 10 : revealQueue.length > 24 ? 16 : 26
    revealTimer = window.setTimeout(pumpReveal, delay)
  }

  const enqueueReveal = (chunk: string) => {
    if (!chunk) return
    for (const ch of Array.from(chunk)) {
      revealQueue.push(ch)
    }
    if (revealTimer == null) pumpReveal()
  }

  const finishReveal = async () => {
    networkDone = true
    if (revealTimer == null && !revealQueue.length) {
      settleStreamMessage()
      return
    }
    // Wait until queued characters have floated in.
    await new Promise<void>((resolve) => {
      const wait = () => {
        if (!revealQueue.length && revealTimer == null) {
          settleStreamMessage()
          resolve()
          return
        }
        window.setTimeout(wait, 40)
      }
      wait()
    })
  }

  try {
    await streamChatWithAgent(
      modelMessage,
      sessionId.value,
      {
        onMeta: (sid) => {
          sessionId.value = sid
          localStorage.setItem(SESSION_KEY, sid)
        },
        onDelta: (chunk) => {
          enqueueReveal(chunk)
        },
        onDone: async (done) => {
          if (done.sessionId) {
            sessionId.value = done.sessionId
            localStorage.setItem(SESSION_KEY, done.sessionId)
          }
          await finishReveal()
          if (!messages.value[assistantIdx]?.content) {
            messages.value[assistantIdx].content = '（无回复）'
          }
          await refreshSessions()
        },
        onError: async (msg) => {
          await finishReveal()
          if (!messages.value[assistantIdx]?.content) {
            messages.value[assistantIdx].content = `调用失败：${msg}`
          }
        },
      },
      abortController.signal,
      fileMeta,
      userBubble,
      filesMeta.length ? filesMeta : undefined,
    )
    await finishReveal()
  } catch (e: any) {
    stopRevealPump()
    settleStreamMessage()
    if (e?.name === 'AbortError') {
      if (!messages.value[assistantIdx]?.content) {
        messages.value[assistantIdx].content = '（已停止生成）'
      }
      setTimeout(() => refreshSessions(), 800)
    } else {
      messages.value[assistantIdx].content = `调用失败：${e?.message || '未知错误'}`
    }
  } finally {
    stopRevealPump()
    settleStreamMessage()
    if (messages.value[assistantIdx]) {
      messages.value[assistantIdx].pending = false
    }
    sending.value = false
    abortController = null
    await scrollBottom()
    await refreshSessions()
  }
}

function stopGenerating() {
  abortController?.abort()
}

async function openSession(sid: string, loadHistory = true) {
  if (sending.value) stopGenerating()
  stopLocalReveal(false)
  if (pendingItems.value.length) {
    await clearPendingFiles()
  }
  sessionId.value = sid
  localStorage.setItem(SESSION_KEY, sid)
  if (!loadHistory) {
    loadingSession.value = false
    showWelcome()
    return
  }

  const loadId = ++sessionLoadSeq
  loadingSession.value = true
  messages.value = []
  try {
    const history = await loadAgentSessionMessages(sid)
    if (loadId !== sessionLoadSeq) return
    if (history?.length) {
      const mapped: ChatMessage[] = []
      for (const m of history) {
        if (m.role !== 'user' && m.role !== 'assistant') continue
        const rawFiles =
          m.files?.length ? m.files : m.file?.fileId ? [m.file] : []
        const files: FileUploadResult[] = []
        for (const hf of rawFiles) {
          if (!hf?.fileId) continue
          let file: FileUploadResult = {
            fileId: hf.fileId,
            fileNo: '',
            originalName: hf.originalName || '文件',
            fileSize: hf.fileSize || 0,
            contentType: hf.contentType,
            objectKey: '',
            accessUrl: hf.accessUrl || '',
          }
          if (!file.accessUrl) {
            try {
              const detail = await getFileDetail(file.fileId)
              file = { ...file, ...detail }
            } catch {
              // keep metadata without preview url
            }
          }
          files.push(file)
        }
        mapped.push({
          role: m.role,
          content: m.content || '',
          files: files.length ? files : undefined,
        })
      }
      // Welcome is frontend-only (never stored in Redis). Always keep it at the top.
      const hasWelcome = mapped.some(
        (m) => m.role === 'assistant' && (m.content || '').includes('专属审核助手'),
      )
      messages.value = hasWelcome
        ? mapped
        : [{ role: 'assistant', content: WELCOME_TEXT }, ...mapped]
      if (!messages.value.length) {
        showWelcome()
      }
    } else {
      showWelcome()
    }
  } catch {
    if (loadId !== sessionLoadSeq) return
    showWelcome()
  } finally {
    if (loadId === sessionLoadSeq) {
      loadingSession.value = false
    }
  }
  if (loadId === sessionLoadSeq) {
    await scrollBottom()
  }
}

async function clearSession() {
  closeSessionMenu()
  if (sending.value) stopGenerating()
  if (pendingItems.value.length) {
    await clearPendingFiles()
  }
  // Keep the previous session in history; only switch to a fresh local sessionId.
  const sid = `s-${Date.now()}`
  sessionId.value = sid
  localStorage.setItem(SESSION_KEY, sid)
  showWelcome()
  await refreshSessions()
}

function onComposerKeydown(e: KeyboardEvent) {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    void send()
  }
}


function closeSessionMenu() {
  sessionMenuOpen.value = false
  removeOutsideCloser?.()
  removeOutsideCloser = null
}

function toggleSessionMenu() {
  if (sessionMenuOpen.value) {
    closeSessionMenu()
    return
  }
  sessionMenuOpen.value = true
  void refreshSessions()
  nextTick(() => {
    removeOutsideCloser?.()
    const onPointerDown = (e: PointerEvent) => {
      const root = sessionActionsRef.value
      if (root && e.target instanceof Node && root.contains(e.target)) return
      closeSessionMenu()
    }
    // Defer so the opening click does not immediately close the menu.
    window.setTimeout(() => {
      if (!sessionMenuOpen.value) return
      document.addEventListener('pointerdown', onPointerDown)
      removeOutsideCloser = () => document.removeEventListener('pointerdown', onPointerDown)
    }, 0)
  })
}

async function pickSession(sid: string) {
  closeSessionMenu()
  await openSession(sid)
}

function formatTime(ts: number) {
  if (!ts) return ''
  const d = new Date(ts)
  return `${d.getMonth() + 1}/${d.getDate()} ${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
}
</script>

<template>
  <div class="agent-page" :class="{ 'menu-open': sessionMenuOpen }">
    <section class="agent-chat" :class="{ 'menu-open': sessionMenuOpen }">
      <div ref="sessionActionsRef" class="session-actions">
        <el-tooltip
          content="历史会话"
          effect="light"
          placement="bottom"
          :show-after="200"
          :disabled="sessionMenuOpen"
        >
          <button
            type="button"
            class="session-action-btn"
            :class="{ 'is-active': sessionMenuOpen }"
            aria-label="历史会话"
            :aria-expanded="sessionMenuOpen"
            @click.stop="toggleSessionMenu"
          >
            <el-icon :size="18"><ChatDotRound /></el-icon>
          </button>
        </el-tooltip>
        <el-tooltip content="新建对话" effect="light" placement="bottom" :show-after="200">
          <button
            type="button"
            class="session-action-btn"
            aria-label="新建对话"
            @click="clearSession"
          >
            <el-icon :size="18"><EditPen /></el-icon>
          </button>
        </el-tooltip>
        <Transition name="session-drop">
          <div
            v-if="sessionMenuOpen"
            class="session-dropdown"
            @click.stop
          >
            <div class="session-dropdown-head">
              <span>历史会话</span>
            </div>
            <div
              v-loading="loadingSessions"
              class="session-dropdown-list"
              :class="{ 'is-scrollable': sessionListScrollable }"
            >
              <button
                v-for="s in sessions"
                :key="s.sessionId"
                type="button"
                class="session-item"
                :class="{ active: s.sessionId === sessionId }"
                @click="pickSession(s.sessionId)"
              >
                <div class="session-preview">{{ s.preview || '新会话' }}</div>
                <div class="session-time">{{ formatTime(s.lastActiveAt) }}</div>
              </button>
            </div>
            <div class="session-hint">会话最多保存 30 天</div>
          </div>
        </Transition>
      </div>

      <div
        ref="listRef"
        v-loading="loadingSession"
        class="chat-list"
        element-loading-text="加载会话中…"
        element-loading-background="rgba(255, 255, 255, 0.72)"
        @scroll.passive="onChatScroll"
      >
        <div v-if="!loadingSession" class="chat-list-inner">
          <div
            v-for="(m, idx) in visibleMessages"
            :key="idx"
            class="chat-row"
            :class="m.role"
          >
            <div class="bubble" :class="{ 'has-file': !!m.files?.length }">
              <div v-if="m.files?.length" class="bubble-files">
                <UploadPreviewCard
                  v-for="f in m.files"
                  :key="f.fileId"
                  class="bubble-file"
                  variant="composer"
                  :file="f"
                  :show-clear="false"
                />
              </div>
              <div
                v-if="bubblePlainText(m)"
                class="bubble-text"
                v-html="formatChatHtml(bubblePlainText(m))"
              />
              <div
                v-else-if="m.role === 'assistant' && (m.pending || (sending && idx === visibleMessages.length - 1))"
                class="typing-dots"
                aria-label="正在回复"
              >
                <span /><span /><span />
              </div>
            </div>
          </div>
        </div>
      </div>

      <div class="composer-dock">
        <Transition name="jump-bottom">
          <button
            v-show="showJumpBottom"
            type="button"
            class="jump-bottom-btn"
            title="回到底部"
            aria-label="回到底部"
            @click="jumpToBottom"
          >
            <el-icon :size="18"><ArrowDown /></el-icon>
          </button>
        </Transition>
        <div
          class="composer-shell"
          :class="{ 'has-file': filePanelOpen, 'is-dragover': dragOver }"
          @dragenter="onComposerDragEnter"
          @dragover="onComposerDragOver"
          @dragleave="onComposerDragLeave"
          @drop="onComposerDrop"
        >
          <div v-if="dragOver" class="composer-drop-hint">松开以上传文档（PDF / TXT / MD / 图片 / DOCX）</div>

          <div class="composer-attachments" :class="{ 'is-open': filePanelOpen }">
            <div class="composer-attachments-inner">
              <div class="composer-attachments-row">
                <UploadPreviewCard
                  v-for="item in pendingItems"
                  :key="item.key"
                  variant="composer"
                  :file="item.file"
                  :loading="item.uploading"
                  :upload-percent="item.percent"
                  :show-clear="!removingFile && !item.uploading"
                  @clear="removePendingFile(item.key)"
                />
              </div>
            </div>
          </div>

          <div class="composer-main">
            <div class="toolbar-left">
              <el-upload
                :show-file-list="false"
                :before-upload="onUpload"
                accept=".pdf,.txt,.md,.png,.jpg,.jpeg,.webp,.bmp,.docx"
                multiple
                class="composer-upload"
              >
                <el-button
                  class="composer-plus-btn"
                  circle
                  :disabled="sending || uploading || loadingSession || pendingItems.length >= MAX_PENDING_FILES"
                  title="上传文件"
                >
                  <svg
                    class="composer-plus-icon"
                    viewBox="0 0 24 24"
                    width="18"
                    height="18"
                    aria-hidden="true"
                  >
                    <path
                      d="M12 5v14M5 12h14"
                      fill="none"
                      stroke="currentColor"
                      stroke-width="2"
                      stroke-linecap="round"
                    />
                  </svg>
                </el-button>
              </el-upload>
            </div>

            <el-input
              v-model="input"
              type="textarea"
              :autosize="{ minRows: 1, maxRows: 4 }"
              resize="none"
              class="composer-input"
              placeholder="输入消息，或把 PDF 拖到这里…"
              :disabled="sending || loadingSession"
              @keydown="onComposerKeydown"
            />

            <div class="toolbar-right">
              <el-button
                v-if="sending"
                circle
                type="danger"
                plain
                title="停止生成"
                @click="stopGenerating"
              >
                <el-icon><VideoPause /></el-icon>
              </el-button>
              <el-button
                v-else
                class="composer-send-btn"
                circle
                type="primary"
                :disabled="(!input.trim() && !hasPendingFiles) || uploading || anyPendingUploading || loadingSession"
                title="发送"
                @click="send"
              >
                <svg
                  class="composer-send-icon"
                  viewBox="0 0 24 24"
                  width="18"
                  height="18"
                  aria-hidden="true"
                >
                  <path
                    d="M12 19V7M12 7l-5 5M12 7l5 5"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                  />
                </svg>
              </el-button>
            </div>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.agent-page {
  --agent-pad-x: clamp(16px, 4vw, 48px);
  --agent-col-width: min(72rem, calc(100% - 2 * var(--agent-pad-x)));
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  overflow: hidden;
  background: transparent;
}
.agent-page.menu-open {
  overflow: visible;
}
.agent-chat {
  position: relative;
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  border-radius: 0;
  background: transparent;
  overflow: hidden;
}
.agent-chat.menu-open {
  overflow: visible;
}
.session-actions {
  position: absolute;
  top: 12px;
  right: max(var(--agent-pad-x), calc((100% - var(--agent-col-width)) / 2));
  z-index: 40;
  display: flex;
  align-items: center;
  gap: 8px;
}
.session-action-btn {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  border: 1px solid color-mix(in srgb, var(--iris-line, #1a2332) 14%, transparent);
  background: color-mix(in srgb, var(--iris-surface, #fff) 82%, transparent);
  color: var(--el-text-color-regular);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  box-shadow: none;
  backdrop-filter: blur(8px);
  transition: border-color 0.18s ease, background 0.18s ease;
}
.session-action-btn:hover,
.session-action-btn:focus-visible,
.session-action-btn.is-active {
  border-color: var(--el-color-primary);
  outline: none;
}
.session-dropdown {
  position: absolute;
  top: calc(100% + 8px);
  left: 0;
  right: auto;
  z-index: 50;
  width: 280px;
  display: flex;
  flex-direction: column;
  padding: 10px;
  border-radius: 12px;
  border: 1px solid var(--el-border-color-lighter);
  background: var(--el-bg-color);
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.08);
  transform-origin: top left;
}
.session-drop-enter-active,
.session-drop-leave-active {
  transition:
    opacity 0.18s ease,
    transform 0.2s cubic-bezier(0.22, 1, 0.36, 1);
}
.session-drop-enter-from,
.session-drop-leave-to {
  opacity: 0;
  transform: translateY(-6px) scale(0.96);
}
.session-dropdown-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
  font-weight: 600;
  font-size: 13px;
}
.session-dropdown-list {
  flex: 1;
  min-height: 0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.session-dropdown-list.is-scrollable {
  max-height: 280px;
  overflow-y: auto;
}
.session-item {
  text-align: left;
  border: 1px solid transparent;
  background: var(--el-fill-color-lighter);
  border-radius: 8px;
  padding: 8px 10px;
  cursor: pointer;
}
.session-item.active {
  border-color: var(--el-color-primary);
  background: var(--el-color-primary-light-9);
}
.session-preview {
  font-size: 13px;
  line-height: 1.4;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.session-time {
  margin-top: 4px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.session-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.5;
}
.session-hint {
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid var(--el-border-color-lighter);
}

.chat-list {
  position: relative;
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 56px 0 8px;
}
.chat-list-inner {
  width: var(--agent-col-width);
  margin: 0 auto;
  padding: 0 4px 12px;
  box-sizing: border-box;
}
.chat-row {
  display: flex;
  margin: 14px 0;
}
.chat-row.user {
  justify-content: flex-end;
}
.chat-row.assistant,
.chat-row.system {
  justify-content: flex-start;
}
.bubble {
  max-width: min(92ch, 94%);
  padding: 10px 14px;
  border-radius: 18px;
  white-space: pre-wrap;
  word-break: break-word;
  line-height: 1.5;
  font-size: 14px;
  box-sizing: border-box;
}
.bubble.has-file {
  display: flex;
  flex-direction: column;
  align-items: stretch;
  gap: 8px;
  width: min(36rem, 100%);
  max-width: 100%;
  min-width: 0;
}
.bubble-files {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.bubble-file {
  flex: 1 1 160px;
  min-width: 0;
  max-width: 100%;
}
.user .bubble {
  width: fit-content;
  max-width: min(92ch, 86%);
  background: #f2f3f5;
  color: var(--iris-ink, #1a2332);
  border: none;
  box-shadow: none;
}
.user .bubble.has-file {
  width: min(36rem, 86%);
}
.user .bubble.has-file :deep(.composer-chip) {
  width: 100%;
  max-width: none;
  min-width: 0;
  padding-right: 12px;
  border-color: color-mix(in srgb, var(--iris-line, #1a2332) 35%, transparent);
  background: #fff;
}
.user .bubble.has-file :deep(.composer-chip:hover) {
  border-color: var(--el-color-primary);
  background: #fff;
}
.assistant .bubble {
  width: 100%;
  max-width: 100%;
  background: transparent;
  border: none;
  box-shadow: none;
  padding: 2px 2px;
  border-radius: 0;
}
.system .bubble {
  width: fit-content;
  max-width: min(92ch, 94%);
  background: color-mix(in srgb, var(--el-color-info-light-9) 80%, transparent);
  color: var(--el-text-color-regular);
  border: none;
  font-size: 13px;
}
.bubble-text {
  white-space: normal;
  word-break: break-word;
  line-height: 1.65;
}
.bubble-text :deep(strong) {
  font-weight: 700;
  color: inherit;
}
.typing-dots {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  min-height: 1.2em;
  padding: 2px 2px;
}
.typing-dots span {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--el-text-color-secondary);
  opacity: 0.45;
  animation: typing-dot 1.2s ease-in-out infinite;
}
.typing-dots span:nth-child(2) {
  animation-delay: 0.2s;
}
.typing-dots span:nth-child(3) {
  animation-delay: 0.4s;
}
@keyframes typing-dot {
  0%,
  80%,
  100% {
    opacity: 0.3;
    transform: translateY(0);
  }
  40% {
    opacity: 1;
    transform: translateY(-3px);
  }
}
@media (prefers-reduced-motion: reduce) {
  .typing-dots span {
    animation: none;
    opacity: 0.7;
  }
}
.stream-token {
  display: inline-block;
  animation: token-fade 0.42s ease-out both;
}
@keyframes token-fade {
  from {
    opacity: 0;
    transform: translateX(-0.18em);
  }
  to {
    opacity: 1;
    transform: translateX(0);
  }
}
@media (prefers-reduced-motion: reduce) {
  .stream-token {
    animation: none;
  }
}

.composer-dock {
  position: relative;
  flex-shrink: 0;
  width: var(--agent-col-width);
  margin: 0 auto;
  padding: 8px 4px 16px;
  box-sizing: border-box;
}
.jump-bottom-btn {
  position: absolute;
  left: 50%;
  bottom: calc(100% + 10px);
  z-index: 6;
  transform: translateX(-50%);
  width: 36px;
  height: 36px;
  border: none;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  color: #fff;
  background: var(--el-color-primary-light-5, #97b7f6);
  box-shadow:
    0 4px 14px rgba(47, 111, 237, 0.28),
    0 0 0 1px rgba(255, 255, 255, 0.55) inset;
  transition:
    transform 0.18s ease,
    background 0.18s ease,
    box-shadow 0.18s ease;
}
.jump-bottom-btn:hover {
  background: var(--el-color-primary, #2f6fed);
  transform: translateX(-50%) translateY(-1px);
}
.jump-bottom-btn:focus-visible {
  outline: none;
  box-shadow:
    0 0 0 3px var(--el-color-primary-light-8, #d9e5fc),
    0 4px 14px rgba(47, 111, 237, 0.28);
}
.jump-bottom-enter-active,
.jump-bottom-leave-active {
  transition: opacity 0.18s ease, transform 0.2s cubic-bezier(0.22, 1, 0.36, 1);
}
.jump-bottom-enter-from,
.jump-bottom-leave-to {
  opacity: 0;
  transform: translateX(-50%) translateY(6px) scale(0.92);
}
.composer-shell {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: center;
  min-height: 52px;
  padding: 6px 12px;
  border: 1px solid color-mix(in srgb, var(--iris-ink, #1a2332) 18%, transparent);
  border-radius: 26px;
  background: color-mix(in srgb, var(--iris-surface, #fff) 94%, transparent);
  box-shadow:
    0 1px 2px rgba(26, 35, 50, 0.05),
    0 0 0 1px color-mix(in srgb, var(--iris-ink, #1a2332) 4%, transparent);
  backdrop-filter: blur(8px);
  overflow: hidden;
  contain: layout;
  transition:
    padding 0.34s cubic-bezier(0.22, 1, 0.36, 1),
    background 0.25s ease,
    border-color 0.2s ease,
    box-shadow 0.2s ease;
}
.composer-shell.has-file {
  padding: 10px 14px;
}
.composer-shell.is-dragover {
  border-color: var(--el-color-primary);
  background: var(--el-color-primary-light-9);
  box-shadow: 0 0 0 1px color-mix(in srgb, var(--el-color-primary) 28%, transparent);
}
.composer-shell:focus-within {
  border-color: var(--el-color-primary);
  box-shadow:
    0 1px 2px rgba(26, 35, 50, 0.05),
    0 0 0 1px color-mix(in srgb, var(--iris-ink, #1a2332) 4%, transparent);
}
.composer-drop-hint {
  position: absolute;
  inset: 0;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: inherit;
  pointer-events: none;
  font-size: 14px;
  font-weight: 500;
  color: var(--el-color-primary);
  background: color-mix(in srgb, var(--el-color-primary-light-9) 88%, transparent);
}
.composer-attachments {
  display: grid;
  grid-template-rows: 0fr;
  margin-bottom: 0;
  transition:
    grid-template-rows 0.34s cubic-bezier(0.22, 1, 0.36, 1),
    margin-bottom 0.34s cubic-bezier(0.22, 1, 0.36, 1);
}
.composer-attachments.is-open {
  grid-template-rows: 1fr;
  margin-bottom: 8px;
}
.composer-attachments-inner {
  overflow: hidden;
  min-height: 0;
  opacity: 0;
  transform: translateY(8px);
  transition:
    opacity 0.26s ease,
    transform 0.34s cubic-bezier(0.22, 1, 0.36, 1);
}
.composer-attachments.is-open .composer-attachments-inner {
  opacity: 1;
  transform: translateY(0);
}
.composer-attachments-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: flex-start;
}
.composer-main {
  display: grid;
  grid-template-columns: 36px minmax(0, 1fr) 36px;
  grid-template-areas: 'plus input send';
  align-items: center;
  column-gap: 8px;
  row-gap: 8px;
  width: 100%;
  min-width: 0;
  min-height: 40px;
}
.composer-shell.has-file .composer-main {
  grid-template-areas:
    'input input input'
    'plus . send';
}
.toolbar-left {
  grid-area: plus;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
}
.composer-input {
  grid-area: input;
  min-width: 0;
}
.toolbar-right {
  grid-area: send;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  justify-self: end;
}
.composer-input :deep(.el-textarea__inner) {
  border: none;
  box-shadow: none !important;
  background: transparent;
  padding: 8px 4px;
  font-size: 14px;
  line-height: 1.5;
  resize: none;
  overflow-y: auto !important;
  scrollbar-width: none;
  -ms-overflow-style: none;
}
.composer-input :deep(.el-textarea__inner)::-webkit-scrollbar {
  width: 0;
  height: 0;
  display: none;
}
.composer-upload :deep(.el-upload) {
  display: inline-flex;
}
.composer-plus-btn,
.composer-send-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0;
}
.composer-plus-btn :deep(span),
.composer-send-btn :deep(span) {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  line-height: 0;
}
.composer-plus-icon,
.composer-send-icon {
  display: block;
  flex-shrink: 0;
}

@media (max-width: 768px) {
  .agent-page {
    --agent-pad-x: 10px;
    --agent-col-width: calc(100% - 2 * var(--agent-pad-x));
  }
  .session-actions {
    top: 8px;
  }
  .chat-list {
    padding-top: 52px;
  }
  .bubble {
    font-size: 13px;
  }
  .bubble.has-file {
    width: 100%;
  }
  .composer-dock {
    padding-bottom: 10px;
  }
  .composer-shell {
    border-radius: 20px;
  }
  .session-dropdown {
    width: min(280px, calc(100vw - 48px));
  }
}
</style>
