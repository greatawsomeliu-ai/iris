import { ref } from 'vue'

/** Extra crumb segment after route meta title, e.g. ticketNo */
const crumbTail = ref('')

export function setWorkspaceCrumbTail(value = '') {
  crumbTail.value = value.trim()
}

export function useWorkspaceCrumbTail() {
  return crumbTail
}