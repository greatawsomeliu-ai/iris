import { getJson, postJson, putJson, request } from './http'
import type { PageQuery, PageResult } from '@/types/page'

export interface PermissionItem {
  id: number
  permissionCode: string
  permissionName: string
  status: number
}

export interface RoleItem {
  id: number
  roleCode: string
  roleName: string
  status: number
  permissionIds?: number[]
  permissionCodes?: string[]
}

export interface UserItem {
  id: number
  username: string
  nickname: string
  avatarFileId?: number | null
  phone?: string | null
  email?: string | null
  status: number
  createTime?: string
  updateTime?: string
  roleIds?: number[]
  roleCodes?: string[]
  roleNames?: string[]
  permissions?: string[]
}

export interface PermissionPageQuery extends PageQuery {
  permissionCode?: string
  permissionName?: string
  status?: number | ''
}

export interface RolePageQuery extends PageQuery {
  roleCode?: string
  roleName?: string
  status?: number | ''
}

export interface UserPageQuery extends PageQuery {
  username?: string
  nickname?: string
  status?: number | ''
}

export interface PermissionSavePayload {
  permissionCode?: string
  permissionName: string
  status?: number
}

export interface RoleSavePayload {
  roleCode?: string
  roleName: string
  status?: number
  permissionIds?: number[]
}

export interface UserSavePayload {
  username?: string
  password?: string
  nickname: string
  phone?: string
  email?: string
  avatarFileId?: number | null
  updateAvatar?: boolean
  status?: number
  roleIds?: number[]
}

export function listEnabledPermissions() {
  return getJson<PermissionItem[]>('/system/permissions/enabled')
}

/** @deprecated 使用 listEnabledPermissions */
export function listPermissions() {
  return listEnabledPermissions()
}

export function pagePermissions(query: PermissionPageQuery) {
  return getJson<PageResult<PermissionItem>>('/system/permissions/page', {
    pageNo: query.pageNo ?? 1,
    pageSize: query.pageSize ?? 10,
    permissionCode: query.permissionCode || undefined,
    permissionName: query.permissionName || undefined,
    status: query.status === '' || query.status == null ? undefined : query.status,
  })
}

export function getPermission(id: number) {
  return getJson<PermissionItem>(`/system/permissions/${id}`)
}

export function createPermission(data: PermissionSavePayload) {
  return postJson<number>('/system/permissions', data)
}

export function updatePermission(id: number, data: PermissionSavePayload) {
  return putJson<void>(`/system/permissions/${id}`, data)
}

export function deletePermission(id: number) {
  return request<void>(`/system/permissions/${id}`, { method: 'DELETE' })
}

export function pageRoles(query: RolePageQuery) {
  return getJson<PageResult<RoleItem>>('/system/roles/page', {
    pageNo: query.pageNo ?? 1,
    pageSize: query.pageSize ?? 10,
    roleCode: query.roleCode || undefined,
    roleName: query.roleName || undefined,
    status: query.status === '' || query.status == null ? undefined : query.status,
  })
}

export function getRole(id: number) {
  return getJson<RoleItem>(`/system/roles/${id}`)
}

export function createRole(data: RoleSavePayload) {
  return postJson<number>('/system/roles', data)
}

export function updateRole(id: number, data: RoleSavePayload) {
  return putJson<void>(`/system/roles/${id}`, data)
}

export function deleteRole(id: number) {
  return request<void>(`/system/roles/${id}`, { method: 'DELETE' })
}

export function listEnabledRoles() {
  return getJson<RoleItem[]>('/system/users/roles')
}

export function pageUsers(query: UserPageQuery) {
  return getJson<PageResult<UserItem>>('/system/users/page', {
    pageNo: query.pageNo ?? 1,
    pageSize: query.pageSize ?? 10,
    username: query.username || undefined,
    nickname: query.nickname || undefined,
    status: query.status === '' || query.status == null ? undefined : query.status,
  })
}

export function getUser(id: number) {
  return getJson<UserItem>(`/system/users/${id}`)
}

export function createUser(data: UserSavePayload) {
  return postJson<number>('/system/users', data)
}

export function updateUser(id: number, data: UserSavePayload) {
  return putJson<void>(`/system/users/${id}`, data)
}

export function replaceUserRoles(id: number, roleIds: number[]) {
  return putJson<void>(`/system/users/${id}/roles`, { roleIds })
}

export function deleteUser(id: number) {
  return request<void>(`/system/users/${id}`, { method: 'DELETE' })
}
