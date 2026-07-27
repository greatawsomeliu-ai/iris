import { getJson, postJson } from './http'
import type { TicketItem, TicketLog, TicketReviewTask } from '@/types/biz'
import type { PageQuery, PageResult } from '@/types/page'

export function createTicket(data: {
  title: string
  content?: string
  ticketType?: string
  priority?: string
  fileId?: number
  fileIds?: number[]
}) {
  return postJson<TicketItem>('/review/ticket', data)
}

export function getTicket(id: number) {
  return getJson<TicketItem>(`/review/ticket/${id}`)
}

export function listMyTickets() {
  return getJson<TicketItem[]>('/review/ticket/mine')
}

export interface TicketPageQuery extends PageQuery {
  ticketNo?: string
  title?: string
  status?: string
  applicantName?: string
}

export function pageAdminTickets(query: TicketPageQuery = {}) {
  return getJson<PageResult<TicketItem>>('/review/ticket/admin/page', {
    pageNo: query.pageNo ?? 1,
    pageSize: query.pageSize ?? 10,
    ticketNo: query.ticketNo,
    title: query.title,
    status: query.status,
    applicantName: query.applicantName,
  })
}

export function submitTicket(id: number) {
  return postJson<TicketItem>(`/review/ticket/${id}/submit`)
}

export function cancelTicket(id: number) {
  return postJson<TicketItem>(`/review/ticket/${id}/cancel`)
}

export function closeTicket(id: number) {
  return postJson<TicketItem>(`/review/ticket/${id}/close`)
}

export function archiveTicket(id: number) {
  return postJson<TicketItem>(`/review/ticket/${id}/archive`)
}

export function listTicketTodo() {
  return getJson<TicketReviewTask[]>('/review/ticket/todo')
}

export type TicketReviewHistoryQuery = PageQuery & {
  reviewNo?: string
  ticketTitle?: string
}

export function pageTicketReviewHistory(query: TicketReviewHistoryQuery = {}) {
  return getJson<PageResult<TicketReviewTask>>('/review/ticket/history', {
    pageNo: query.pageNo ?? 1,
    pageSize: query.pageSize ?? 10,
    reviewNo: query.reviewNo,
    ticketTitle: query.ticketTitle,
  })
}

export function getTicketReview(reviewId: number) {
  return getJson<TicketReviewTask>(`/review/ticket/review/${reviewId}`)
}

export function approveTicketReview(reviewId: number, comment?: string) {
  return postJson<TicketReviewTask>(`/review/ticket/review/${reviewId}/approve`, { comment })
}

export function rejectTicketReview(reviewId: number, comment: string) {
  return postJson<TicketReviewTask>(`/review/ticket/review/${reviewId}/reject`, { comment })
}

export function listTicketLogs(id: number) {
  return getJson<TicketLog[]>(`/review/ticket/${id}/logs`)
}