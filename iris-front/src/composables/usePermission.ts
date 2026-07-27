import { computed } from 'vue'
import { useAuthStore } from '@/stores/auth'

export function usePermission() {
  const auth = useAuthStore()

  const isAdmin = computed(
    () =>
      !!auth.user?.permissions?.includes('*') ||
      !!auth.user?.roles?.some((r) => String(r).toUpperCase() === 'ADMIN'),
  )

  function hasPermission(code: string) {
    const perms = auth.user?.permissions ?? []
    return perms.includes('*') || perms.includes(code)
  }

  function canAccessRouteMeta(meta: { requiresAdmin?: boolean; permission?: string }) {
    if (meta.requiresAdmin && !isAdmin.value) return false
    if (meta.permission && !hasPermission(meta.permission)) return false
    return true
  }

  return { isAdmin, hasPermission, canAccessRouteMeta }
}