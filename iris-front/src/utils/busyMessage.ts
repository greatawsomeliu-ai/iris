import { markRaw } from 'vue'
import { ElMessage } from 'element-plus'
import { Loading } from '@element-plus/icons-vue'
import type { MessageHandler } from 'element-plus'

/** Show a non-auto-closing message with a spinning icon (for in-flight actions). */
export function openBusyMessage(message: string): MessageHandler {
  return ElMessage({
    message,
    duration: 0,
    showClose: false,
    customClass: 'iris-busy-message',
    icon: markRaw(Loading),
  })
}

/** Run an async action while showing a busy message; closes it in finally. */
export async function runWithBusyMessage<T>(message: string, task: () => Promise<T>): Promise<T> {
  const busy = openBusyMessage(message)
  try {
    return await task()
  } finally {
    busy.close()
  }
}